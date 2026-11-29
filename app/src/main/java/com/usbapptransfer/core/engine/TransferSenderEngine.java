package com.usbapptransfer.core.engine;

import com.usbapptransfer.core.protocol.ProtocolConstants;
import com.usbapptransfer.core.protocol.ProtocolFrame;
import com.usbapptransfer.core.protocol.Sha256Helper;
import com.usbapptransfer.core.protocol.TransferMetadataCodec;
import com.usbapptransfer.core.transport.FrameChannel;
import com.usbapptransfer.core.transport.WiredTransport;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public final class TransferSenderEngine {

    private final WiredTransport transport;
    private final FrameChannel channel;
    private final String localDeviceLabel;
    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    public TransferSenderEngine(WiredTransport transport, String localDeviceLabel) {
        this.transport = transport;
        this.channel = new FrameChannel(transport);
        this.localDeviceLabel = localDeviceLabel != null ? localDeviceLabel : "Sender";
    }

    public void cancel() {
        if (cancelled.compareAndSet(false, true)) {
            try {
                if (channel.isOpen()) {
                    channel.sendFrame(new ProtocolFrame(ProtocolConstants.FRAME_CANCEL, TransferMetadataCodec.encodeText("Cancelled by sender")));
                }
            } catch (IOException ignored) {}
            try { channel.close(); } catch (IOException ignored) {}
        }
    }

    public void sendBatch(List<TransferItemDescriptor> items, TransferEngineListener listener) {
        if (items == null || items.isEmpty()) {
            listener.onProgressUpdated(new TransferProgress(TransferState.FAILED, "", 0, 0, 0, 0, 0, 0, 0, "No items selected to send."));
            return;
        }
        long totalBytes = 0L;
        List<TransferMetadataCodec.OfferItemSummary> summaries = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
            TransferItemDescriptor item = items.get(i);
            totalBytes += item.getSizeBytes();
            summaries.add(new TransferMetadataCodec.OfferItemSummary(i, item.getItemType(), item.getFileName(), item.getGroupId(), item.getSizeBytes()));
        }
        long batchSentBytes = 0L;
        long startTimeNs = System.nanoTime();
        try {
            emit(listener, TransferState.HANDSHAKING, "", 0, items.size(), 0, 0, 0, totalBytes, startTimeNs, "Exchanging wired UAT1 handshake…");
            channel.sendFrame(new ProtocolFrame(ProtocolConstants.FRAME_HELLO, TransferMetadataCodec.encodeHello(new TransferMetadataCodec.HelloMessage(ProtocolConstants.PROTOCOL_VERSION, localDeviceLabel, true))));
            ProtocolFrame ackFrame = channel.readFrame();
            if (ackFrame.getType() == ProtocolConstants.FRAME_CANCEL) {
                emitCancelled(listener, items.size(), totalBytes, "Cancelled by peer during handshake.");
                return;
            }
            if (ackFrame.getType() != ProtocolConstants.FRAME_HELLO_ACK) throw new IOException("Expected HELLO_ACK, got frame type " + ackFrame.getType());
            TransferMetadataCodec.HelloMessage peerHello = TransferMetadataCodec.decodeHello(ackFrame.getPayload());
            if (!peerHello.accepted || peerHello.protocolVersion != ProtocolConstants.PROTOCOL_VERSION) {
                throw new IOException("Protocol version mismatch with peer: v" + peerHello.protocolVersion);
            }
            emit(listener, TransferState.AWAITING_ACCEPTANCE, "", 0, items.size(), 0, 0, 0, totalBytes, startTimeNs, "Waiting for " + peerHello.deviceLabel + " to accept transfer…");
            channel.sendFrame(new ProtocolFrame(ProtocolConstants.FRAME_BATCH_OFFER, TransferMetadataCodec.encodeBatchOffer(new TransferMetadataCodec.BatchOfferMessage(totalBytes, summaries))));
            ProtocolFrame offerReply = channel.readFrame();
            if (offerReply.getType() == ProtocolConstants.FRAME_BATCH_REJECT || offerReply.getType() == ProtocolConstants.FRAME_CANCEL) {
                String reason = TransferMetadataCodec.decodeText(offerReply.getPayload());
                emitCancelled(listener, items.size(), totalBytes, reason.isEmpty() ? "Transfer rejected by receiver." : reason);
                return;
            }
            if (offerReply.getType() != ProtocolConstants.FRAME_BATCH_ACCEPT) throw new IOException("Unexpected response to BATCH_OFFER: " + offerReply.getType());
            byte[] chunkBuf = new byte[ProtocolConstants.DEFAULT_CHUNK_SIZE_BYTES];
            for (int i = 0; i < items.size(); i++) {
                checkCancelled();
                TransferItemDescriptor item = items.get(i);
                emit(listener, TransferState.TRANSFERRING, item.getFileName(), i + 1, items.size(), 0, item.getSizeBytes(), batchSentBytes, totalBytes, startTimeNs, "Preparing SHA-256 & streaming " + item.getFileName());
                byte[] expectedSha = item.computeSha256();
                channel.sendFrame(new ProtocolFrame(ProtocolConstants.FRAME_FILE_HEADER, TransferMetadataCodec.encodeFileHeader(new TransferMetadataCodec.FileHeaderMessage(i, item.getItemType(), item.getFileName(), item.getGroupId(), item.getSizeBytes(), expectedSha))));
                long fileSent = 0L;
                MessageDigest liveDigest = Sha256Helper.newSha256Digest();
                try (InputStream in = item.openStream()) {
                    int read;
                    while ((read = in.read(chunkBuf)) != -1) {
                        checkCancelled();
                        liveDigest.update(chunkBuf, 0, read);
                        byte[] slice = (read == chunkBuf.length) ? chunkBuf : Arrays.copyOf(chunkBuf, read);
                        channel.sendFrame(new ProtocolFrame(ProtocolConstants.FRAME_FILE_CHUNK, slice));
                        fileSent += read;
                        batchSentBytes += read;
                        emit(listener, TransferState.TRANSFERRING, item.getFileName(), i + 1, items.size(), fileSent, item.getSizeBytes(), batchSentBytes, totalBytes, startTimeNs, "Sending " + item.getFileName());
                    }
                }
                byte[] finalSha = liveDigest.digest();
                emit(listener, TransferState.VERIFYING, item.getFileName(), i + 1, items.size(), fileSent, item.getSizeBytes(), batchSentBytes, totalBytes, startTimeNs, "Verifying SHA-256 with receiver…");
                channel.sendFrame(new ProtocolFrame(ProtocolConstants.FRAME_FILE_EOF, finalSha));
                ProtocolFrame fileAckFrame = channel.readFrame();
                if (fileAckFrame.getType() == ProtocolConstants.FRAME_CANCEL) {
                    emitCancelled(listener, items.size(), totalBytes, "Cancelled by receiver.");
                    return;
                }
                if (fileAckFrame.getType() != ProtocolConstants.FRAME_FILE_ACK) throw new IOException("Expected FILE_ACK, got frame type " + fileAckFrame.getType());
                TransferMetadataCodec.FileAckMessage fileAck = TransferMetadataCodec.decodeFileAck(fileAckFrame.getPayload());
                if (fileAck.statusCode != ProtocolConstants.ACK_OK_VERIFIED) {
                    throw new IOException("Receiver verification failed (" + fileAck.statusCode + "): " + fileAck.message);
                }
            }
            channel.sendFrame(new ProtocolFrame(ProtocolConstants.FRAME_BATCH_COMPLETE, TransferMetadataCodec.encodeText("OK")));
            emit(listener, TransferState.COMPLETED, "", items.size(), items.size(), 0, 0, batchSentBytes, totalBytes, startTimeNs, "All " + items.size() + " item(s) sent and SHA-256 verified.");
        } catch (IOException e) {
            if (cancelled.get()) emitCancelled(listener, items.size(), totalBytes, "Transfer cancelled.");
            else emit(listener, TransferState.FAILED, "", 0, items.size(), 0, 0, batchSentBytes, totalBytes, startTimeNs, "Connection/transfer error: " + e.getMessage());
        } finally {
            try { transport.close(); } catch (IOException ignored) {}
        }
    }

    private void checkCancelled() throws IOException {
        if (cancelled.get() || Thread.currentThread().isInterrupted()) throw new IOException("Transfer cancelled");
    }

    private static void emitCancelled(TransferEngineListener listener, int totalItems, long totalBytes, String msg) {
        listener.onProgressUpdated(new TransferProgress(TransferState.CANCELLED, "", 0, totalItems, 0, 0, 0, totalBytes, 0, msg));
    }

    private static void emit(TransferEngineListener listener, TransferState state, String fileName, int index, int totalItems, long fileBytes, long fileTotal, long batchBytes, long batchTotal, long startNs, String message) {
        long elapsedNs = Math.max(1L, System.nanoTime() - startNs);
        long speed = (batchBytes * 1_000_000_000L) / elapsedNs;
        listener.onProgressUpdated(new TransferProgress(state, fileName, index, totalItems, fileBytes, fileTotal, batchBytes, batchTotal, speed, message));
    }
}
