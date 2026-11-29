package com.usbapptransfer;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.usbapptransfer.core.engine.TempFileStorageManager;
import com.usbapptransfer.core.engine.TransferEngineListener;
import com.usbapptransfer.core.engine.TransferItemDescriptor;
import com.usbapptransfer.core.engine.TransferProgress;
import com.usbapptransfer.core.engine.TransferReceiverEngine;
import com.usbapptransfer.core.engine.TransferSenderEngine;
import com.usbapptransfer.core.engine.TransferState;
import com.usbapptransfer.core.protocol.ProtocolConstants;
import com.usbapptransfer.core.protocol.TransferMetadataCodec;
import com.usbapptransfer.core.transport.WiredTransport;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public class TransferEngineIntegrationTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    private static final class PipeTransport implements WiredTransport {
        private final PipedInputStream in;
        private final PipedOutputStream out;
        private volatile boolean open = true;

        PipeTransport(PipedInputStream in, PipedOutputStream out) {
            this.in = in;
            this.out = out;
        }

        @Override
        public void writeAll(byte[] data, int offset, int length) throws IOException {
            if (!open) throw new IOException("Closed");
            out.write(data, offset, length);
            out.flush();
        }

        @Override public InputStream getInputStream() { return in; }
        @Override public boolean isOpen() { return open; }
        @Override public String getDescription() { return "TestPipe"; }

        @Override
        public void close() throws IOException {
            open = false;
            try { in.close(); } catch (IOException ignored) {}
            try { out.close(); } catch (IOException ignored) {}
        }
    }

    private PipeTransport[] createConnectedPair() throws IOException {
        PipedOutputStream aToBOut = new PipedOutputStream();
        PipedInputStream aToBIn = new PipedInputStream(aToBOut, 64 * 1024);
        PipedOutputStream bToAOut = new PipedOutputStream();
        PipedInputStream bToAIn = new PipedInputStream(bToAOut, 64 * 1024);
        return new PipeTransport[]{new PipeTransport(bToAIn, aToBOut), new PipeTransport(aToBIn, bToAOut)};
    }

    @Test
    public void endToEnd_multiFileTransfer_verifiesSha256AndSavesFiles() throws Exception {
        PipeTransport[] pair = createConnectedPair();
        File staging = tempFolder.newFolder("staging");
        File dest = tempFolder.newFolder("dest");
        TempFileStorageManager storage = new TempFileStorageManager(staging, dest);

        byte[] payload1 = new byte[100_000];
        new Random(42).nextBytes(payload1);
        byte[] payload2 = "USB App Transfer Phase 3 বাংলা টেস্ট".getBytes("UTF-8");

        List<TransferItemDescriptor> items = Arrays.asList(
                new TransferItemDescriptor(ProtocolConstants.ITEM_TYPE_FILE, "large.bin", "", payload1.length, () -> new ByteArrayInputStream(payload1)),
                new TransferItemDescriptor(ProtocolConstants.ITEM_TYPE_FILE, "note.txt", "", payload2.length, () -> new ByteArrayInputStream(payload2)));

        TransferSenderEngine sender = new TransferSenderEngine(pair[0], "PixelSender");
        TransferReceiverEngine receiver = new TransferReceiverEngine(pair[1], storage, "GalaxyReceiver");

        AtomicReference<TransferState> senderFinal = new AtomicReference<>();
        AtomicReference<TransferState> receiverFinal = new AtomicReference<>();
        List<File> savedFiles = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch done = new CountDownLatch(2);

        new Thread(() -> receiver.receiveSession(new TransferEngineListener() {
            @Override
            public void onProgressUpdated(TransferProgress progress) {
                if (progress.getState() == TransferState.COMPLETED || progress.getState() == TransferState.FAILED || progress.getState() == TransferState.CANCELLED) {
                    receiverFinal.set(progress.getState());
                    done.countDown();
                }
            }
            @Override
            public void onFileVerifiedAndSaved(int itemIndex, File savedFile, String sha256Hex) {
                savedFiles.add(savedFile);
            }
        })).start();

        new Thread(() -> sender.sendBatch(items, progress -> {
            if (progress.getState() == TransferState.COMPLETED || progress.getState() == TransferState.FAILED || progress.getState() == TransferState.CANCELLED) {
                senderFinal.set(progress.getState());
                done.countDown();
            }
        })).start();

        assertTrue(done.await(10, TimeUnit.SECONDS));
        assertEquals(TransferState.COMPLETED, senderFinal.get());
        assertEquals(TransferState.COMPLETED, receiverFinal.get());
        assertEquals(2, savedFiles.size());
        assertArrayEquals(payload1, Files.readAllBytes(new File(dest, "large.bin").toPath()));
        assertArrayEquals(payload2, Files.readAllBytes(new File(dest, "note.txt").toPath()));
        assertEquals(0, staging.listFiles().length);
    }

    @Test
    public void endToEnd_receiverRejectsOffer_cleansUpAndNotifiesSender() throws Exception {
        PipeTransport[] pair = createConnectedPair();
        TempFileStorageManager storage = new TempFileStorageManager(tempFolder.newFolder("st2"), tempFolder.newFolder("dst2"));
        TransferSenderEngine sender = new TransferSenderEngine(pair[0], "Sender");
        TransferReceiverEngine receiver = new TransferReceiverEngine(pair[1], storage, "Receiver");

        AtomicReference<TransferState> senderFinal = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(2);

        new Thread(() -> receiver.receiveSession(new TransferEngineListener() {
            @Override
            public void onProgressUpdated(TransferProgress progress) {
                if (progress.getState() == TransferState.CANCELLED || progress.getState() == TransferState.FAILED) done.countDown();
            }
            @Override
            public boolean onConfirmIncomingBatch(String peerLabel, TransferMetadataCodec.BatchOfferMessage offer) {
                return false;
            }
        })).start();

        new Thread(() -> sender.sendBatch(
                Collections.singletonList(new TransferItemDescriptor(ProtocolConstants.ITEM_TYPE_FILE, "a.txt", "", 3, () -> new ByteArrayInputStream(new byte[]{1, 2, 3}))),
                progress -> {
                    if (progress.getState() == TransferState.CANCELLED || progress.getState() == TransferState.FAILED) {
                        senderFinal.set(progress.getState());
                        done.countDown();
                    }
                })).start();

        assertTrue(done.await(10, TimeUnit.SECONDS));
        assertEquals(TransferState.CANCELLED, senderFinal.get());
    }
}
