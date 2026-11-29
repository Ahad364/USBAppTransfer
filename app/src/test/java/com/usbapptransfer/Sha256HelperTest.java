package com.usbapptransfer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.usbapptransfer.core.protocol.Sha256Helper;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class Sha256HelperTest {

    @Test
    public void computeStreamSha256_knownVector_matchesStandardDigest() throws IOException {
        byte[] hash = Sha256Helper.computeStreamSha256(new ByteArrayInputStream("abc".getBytes(StandardCharsets.UTF_8)));
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Sha256Helper.toHex(hash));
    }

    @Test
    public void constantTimeEquals_comparesSafely() {
        assertTrue(Sha256Helper.constantTimeEquals(new byte[]{1, 2, 3}, new byte[]{1, 2, 3}));
        assertFalse(Sha256Helper.constantTimeEquals(new byte[]{1, 2, 3}, new byte[]{1, 2, 4}));
        assertFalse(Sha256Helper.constantTimeEquals(new byte[]{1, 2}, new byte[]{1, 2, 3}));
    }
}
