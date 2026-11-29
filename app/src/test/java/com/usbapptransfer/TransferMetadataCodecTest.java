package com.usbapptransfer;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.usbapptransfer.core.protocol.ProtocolConstants;
import com.usbapptransfer.core.protocol.TransferMetadataCodec;

import org.junit.Test;

import java.io.IOException;
import java.util.Arrays;

public class TransferMetadataCodecTest {

    @Test
    public void encodeDecode_batchOfferWithUnicodeName_preservesAllFields() throws IOException {
        TransferMetadataCodec.BatchOfferMessage offer = new TransferMetadataCodec.BatchOfferMessage(
                123456L,
                Arrays.asList(
                        new TransferMetadataCodec.OfferItemSummary(0, ProtocolConstants.ITEM_TYPE_FILE, "ছবি_২০২৬.jpg", "", 50000L),
                        new TransferMetadataCodec.OfferItemSummary(1, ProtocolConstants.ITEM_TYPE_APK_BASE, "base.apk", "com.demo", 73456L)));
        byte[] encoded = TransferMetadataCodec.encodeBatchOffer(offer);
        TransferMetadataCodec.BatchOfferMessage decoded = TransferMetadataCodec.decodeBatchOffer(encoded);
        assertEquals(123456L, decoded.totalBytes);
        assertEquals(2, decoded.items.size());
        assertEquals("ছবি_২০২৬.jpg", decoded.items.get(0).name);
        assertEquals("com.demo", decoded.items.get(1).groupId);
    }

    @Test
    public void encodeDecode_fileHeader_preservesSha256() throws IOException {
        byte[] sha = new byte[32];
        sha[0] = 0x5A;
        sha[31] = 0x1F;
        TransferMetadataCodec.FileHeaderMessage hdr = new TransferMetadataCodec.FileHeaderMessage(2, ProtocolConstants.ITEM_TYPE_APK_SPLIT, "split_arm64.apk", "com.demo", 4096L, sha);
        TransferMetadataCodec.FileHeaderMessage decoded = TransferMetadataCodec.decodeFileHeader(TransferMetadataCodec.encodeFileHeader(hdr));
        assertEquals(2, decoded.index);
        assertEquals("split_arm64.apk", decoded.name);
        assertEquals(4096L, decoded.sizeBytes);
        assertArrayEquals(sha, decoded.expectedSha256);
        assertTrue(decoded.groupId.equals("com.demo"));
    }
}
