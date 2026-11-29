package com.usbapptransfer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.usbapptransfer.core.history.TransferHistoryEntry;
import com.usbapptransfer.core.history.TransferHistoryStore;
import com.usbapptransfer.core.protocol.ProtocolConstants;
import com.usbapptransfer.core.queue.TransferQueueItem;
import com.usbapptransfer.core.queue.TransferQueueManager;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.Arrays;
import java.util.List;

public class TransferHistoryCodecTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void historyStore_roundTripsUnicodeEntries() throws Exception {
        File storeFile = new File(tempFolder.newFolder("hist"), "history.dat");
        TransferHistoryStore store = new TransferHistoryStore(storeFile);
        store.addEntry(new TransferHistoryEntry("id-1", 1700000000000L, TransferHistoryEntry.DIR_RECEIVED, "Pixel|Phone", 2, 4096L, "COMPLETED", "All ok", "ছবি.jpg, app.apk", "deadbeef"));
        List<TransferHistoryEntry> loaded = store.loadAll();
        assertEquals(1, loaded.size());
        assertEquals("Pixel|Phone", loaded.get(0).getPeerLabel());
        assertEquals("ছবি.jpg, app.apk", loaded.get(0).getFileNamesSummary());
        assertEquals("deadbeef", loaded.get(0).getSha256Hex());
        assertNull(TransferHistoryStore.decodeLine("corrupt|line"));
        assertNotNull(TransferHistoryStore.decodeLine(TransferHistoryStore.encodeLine(loaded.get(0))));
    }

    @Test
    public void queueManager_deduplicatesByKeyAndTracksTotalBytes() {
        TransferQueueManager qm = TransferQueueManager.getInstance();
        qm.clear();
        TransferQueueItem a = new TransferQueueItem("uri://1", ProtocolConstants.ITEM_TYPE_FILE, "a.pdf", "", 1000L, false, () -> new ByteArrayInputStream(new byte[0]));
        TransferQueueItem aDupKey = new TransferQueueItem("uri://1", ProtocolConstants.ITEM_TYPE_FILE, "a.pdf", "", 1000L, false, () -> new ByteArrayInputStream(new byte[0]));
        TransferQueueItem b = new TransferQueueItem("uri://2", ProtocolConstants.ITEM_TYPE_APK_BASE, "b.apk", "", 2500L, false, () -> new ByteArrayInputStream(new byte[0]));
        int added = qm.addAllAvoidExactDuplicates(Arrays.asList(a, aDupKey, b));
        assertEquals(2, added);
        assertEquals(3500L, qm.getTotalBytes());
        qm.clear();
    }
}
