package com.usbapptransfer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.usbapptransfer.core.engine.TempFileStorageManager;
import com.usbapptransfer.core.protocol.ProtocolConstants;

import org.junit.Test;

public class Phase8ReleaseSanityTest {

    @Test
    public void protocolConstants_haveValidBounds() {
        assertEquals(4, ProtocolConstants.MAGIC.length);
        assertTrue(ProtocolConstants.DEFAULT_CHUNK_SIZE_BYTES >= ProtocolConstants.USB_BULK_PACKET_LIMIT_BYTES);
        assertTrue(ProtocolConstants.MAX_FRAME_PAYLOAD_BYTES >= ProtocolConstants.DEFAULT_CHUNK_SIZE_BYTES);
    }

    @Test
    public void sanitizeFileName_blocksPathTraversalAndControlChars() {
        String safe1 = TempFileStorageManager.sanitizeFileName("../../etc/passwd");
        assertFalse(safe1.contains("/"));
        assertFalse(safe1.contains("\\"));
        assertFalse(safe1.startsWith("."));

        String safe2 = TempFileStorageManager.sanitizeFileName("..\\..\\evil.apk");
        assertFalse(safe2.contains("\\"));
        assertFalse(safe2.startsWith("."));

        assertEquals("received_file", TempFileStorageManager.sanitizeFileName("   "));
        assertEquals("received_file", TempFileStorageManager.sanitizeFileName("..."));
    }
}
