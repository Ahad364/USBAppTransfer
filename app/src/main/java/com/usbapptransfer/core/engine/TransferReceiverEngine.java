package com.usbapptransfer.core.engine;

import com.usbapptransfer.core.protocol.ProtocolConstants;
import com.usbapptransfer.core.protocol.ProtocolFrame;
import com.usbapptransfer.core.protocol.Sha256Helper;
import com.usbapptransfer.core.protocol.TransferMetadataCodec;
import com.usbapptransfer.core.transport.FrameChannel;
import com.usbapptransfer.core.transport.WiredTransport;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.concurrent.atomic.AtomicBoolean;

public final class TransferReceiverEngine {

    private final WiredTransport transport;
    private final FrameChannel channel;
    private final TempFileStorageManager storageManager;
    private final String localDeviceLabel;
    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    public TransferReceiverEngine(WiredTransport transport, TempFileStorageManager storageManager, String localDeviceLabel) {
        this.transport = transport;
        this.channel = new FrameChannel(transport);
        this.storageManager = storageManager;
        this.localDeviceLabel = localDeviceLabel != null ? localDeviceLabel : "Receiver";
    }

    public void cancel() {
        if (cancelled.compareAndSet(false, true)) {
            try {
                if (channel.isOpen()) {
                    channel.sendFrame(new ProtocolFrame(ProtocolConstants.FRAME_CANCEL, TransferMetadataCodec.encodeText("Cancelled by receiver")));
                }
            } catch (IOException ignored) {}
            try { channel.close(); } catch (IOException ignored) {}
        }
    }

    public void receiveSession(TransferEngineListener listener) {
        storageManager.cleanupStaleTempFiles();
        File activePartFile = null;
        int totalItems = 0;
        long totalBatchBytes = 0L;
        long receivedBatchBytes = 0L;
        long startNs = System.nanoTime();
        try {
            emit(listener, TransferState.HANDSHAKING, "", 0, 0, 0, 0, 0, 0, startNs, "Waiting for sender UAT1 handshake…");
            ProtocolFrame helloFrame = channel.readFrame();
            if (helloFrame.getType() == ProtocolConstants.FRAME_CANCEL) { emitCancelled(listener, "Cancelled by sender."); return; }
            if (helloFrame.getType() != ProtocolConstants.FRAME_HELLO) throw new IOException("Expected HELLO, got frame type " + helloFrame.getType());
            TransferMetadataCodec.HelloMessage senderHello = TransferMetadataCodec.decodeHello(helloFrame.getPayload());
            boolean compatible = senderHello.protocolVersion == ProtocolConstants.PROTOCOL_VERSION;
            channel.sendFrame(new ProtocolFrame(ProtocolConstants.FRAME_HELLO_ACK, TransferMetadataCodec.encodeHello(new TransferMetadataCodec.HelloMessage(ProtocolConstants.PROTOCOL_VERSION, localDeviceLabel, compatible))));
            if (!compatible) throw new IOException("Unsupported sender protocol version: " + senderHello.protocolVersion);

            emit(listener, TransferState.AWAITING_ACCEPTANCE, "", 0, 0, 0, 0, 0, 0, startNs, "Waiting for transfer offer from " + senderHello.deviceLabel + "…");
            ProtocolFrame offerFrame = channel.readFrame();
            if (offerFrame.getType() == ProtocolConstants.FRAME_CANCEL) { emitCancelled(listener, "Cancelled by sender."); return; }
            if (offerFrame.getType() != ProtocolConstants.FRAME_BATCH_OFFER) throw new IOException("Expected BATCH_OFFER, got frame type " + offerFrame.getType());
            TransferMetadataCodec.BatchOfferMessage offer = TransferMetadataCodec.decodeBatchOffer(offerFrame.getPayload());
            totalItems = offer.items.size();
            totalBatchBytes = offer.totalBytes;
            if (storageManager.getAvailableDestinationBytes() < totalBatchBytes) {
                channel.sendFrame(new ProtocolFrame(ProtocolConstants.FRAME_BATCH_REJECT, TransferMetadataCodec.encodeText("Insufficient storage space on receiver.")));
                emit(listener, TransferState.FAILED, "", 0, totalItems, 0, 0, 0, totalBatchBytes, startNs, "Insufficient storage space for incoming batch.");
                return;
            }
            if (!listener.onConfirmIncomingBatch(senderHello.deviceLabel, offer)) {
                channel.sendFrame(new ProtocolFrame(ProtocolConstants.FRAME_BATCH_REJECT, TransferMetadataCodec.encodeText("Transfer rejected by user.")));
                emitCancelled(listener, "Transfer rejected.");
                return;
            }
            channel.sendFrame(new ProtocolFrame(ProtocolConstants.FRAME_BATCH_ACCEPT, new byte[0]));

            for (int i = 0; i < totalItems; i++) {
                checkCancelled();
                ProtocolFrame headerFrame = channel.readFrame();
                if (headerFrame.getType() == ProtocolConstants.FRAME_CANCEL) { emitCancelled(listener, "Cancelled by sender."); return; }
                if (headerFrame.getType() != ProtocolConstants.FRAME_FILE_HEADER) throw new IOException("Expected FILE_HEADER, got " + headerFrame.getType());
                TransferMetadataCodec.FileHeaderMessage header = TransferMetadataCodec.decodeFileHeader(headerFrame.getPayload());
                activePartFile = storageManager.createTempPartFile(header.name);
                MessageDigest digest = Sha256Helper.newSha256Digest();
                long fileReceived = 0L;
                try (FileOutputStream fos = new FileOutputStream(activePartFile)) {
                    while (true) {
                        checkCancelled();
                        ProtocolFrame next = channel.readFrame();
                        if (next.getType() == ProtocolConstants.FRAME_FILE_CHUNK) {
                            byte[] data = next.getPayload();
                            fos.write(data);
                            digest.update(data);
                            fileReceived += data.length;
                            receivedBatchBytes += data.length;
                            emit(listener, TransferState.TRANSFERRING, header.name, i + 1, totalItems, fileReceived, header.sizeBytes, receivedBatchBytes, totalBatchBytes, startNs, "Receiving " + header.name);
                        } else if (next.getType() == ProtocolConstants.FRAME_FILE_EOF) {
                            fos.flush();
                            byte[] eofSha = next.getPayload();
                            byte[] computedSha = digest.digest();
                            if (!Sha256Helper.constantTimeEquals(computedSha, header.expectedSha256) || !Sha256Helper.constantTimeEquals(computedSha, eofSha) || fileReceived != header.sizeBytes) {
                                TempFileStorageManager.deleteQuietly(activePartFile);
                                activePartFile = null;
                                channel.sendFrame(new ProtocolFrame(ProtocolConstants.FRAME_FILE_ACK, TransferMetadataCodec.encodeFileAck(new TransferMetadataCodec.FileAckMessage(i, ProtocolConstants.ACK_ERR_SHA256_MISMATCH, "SHA-256 or size mismatch"))));
                                throw new IOException("SHA-256 verification failed for " + header.name);
                            }
                            File finalFile = storageManager.promoteVerifiedFile(activePartFile, header.name);
                            activePartFile = null;
                            String shaHex = Sha256Helper.toHex(computedSha);
                            channel.sendFrame(new ProtocolFrame(ProtocolConstants.FRAME_FILE_ACK, TransferMetadataCodec.encodeFileAck(new TransferMetadataCodec.FileAckMessage(i, ProtocolConstants.ACK_OK_VERIFIED, shaHex))));
                            listener.onFileVerifiedAndSaved(i, finalFile, shaHex);
                            break;
                        } else if (next.getType() == ProtocolConstants.FRAME_CANCEL) {
                            TempFileStorageManager.deleteQuietly(activePartFile);
                            activePartFile = null;
                            emitCancelled(listener, "Cancelled by sender.");
                            return;
                        } else {
                            throw new IOException("Unexpected frame during file stream: " + next.getType());
                        }
                    }
                }
            }
            ProtocolFrame completeFrame = channel.readFrame();
            if (completeFrame.getType() != ProtocolConstants.FRAME_BATCH_COMPLETE) throw new IOException("Expected BATCH_COMPLETE, got " + completeFrame.getType());
            emit(listener, TransferState.COMPLETED, "", totalItems, totalItems, 0, 0, receivedBatchBytes, totalBatchBytes, startNs, "Received & verified " + totalItems + " file(s) safely.");
        } catch (IOException e) {
            TempFileStorageManager.deleteQuietly(activePartFile);
            if (cancelled.get()) emitCancelled(listener, "Transfer cancelled.");
            else emit(listener, TransferState.FAILED, "", 0, totalItems, 0, 0, receivedBatchBytes, totalBatchBytes, startNs, "Connection/receive error: " + e.getMessage());
        } finally {
            TempFileStorageManager.deleteQuietly(activePartFile);
            try { transport.close(); } catch (IOException ignored) {}
        }
    }

    private void checkCancelled() throws IOException {
        if (cancelled.get() || Thread.currentThread().isInterrupted()) throw new IOException("Transfer cancelled");
    }

    private static void emitCancelled(TransferEngineListener listener, String msg) {
        listener.onProgressUpdated(new TransferProgress(TransferState.CANCELLED, "", 0, 0, 0, 0, 0, 0, 0, msg));
    }

    private static void emit(TransferEngineListener listener, TransferState state, String fileName, int index, int totalItems, long fileBytes, long fileTotal, long batchBytes, long batchTotal, long startNs, String message) {
        long elapsedNs = Math.max(1L, System.nanoTime() - startNs);
        long speed = (batchBytes * 1_000_000_000L) / elapsedNs;
        listener.onProgressUpdated(new TransferProgress(state, fileName, index, totalItems, fileBytes, fileTotal, batchBytes, batchTotal, speed, message));
    }
}
