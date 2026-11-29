package com.usbapptransfer;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import com.usbapptransfer.core.protocol.ProtocolConstants;
import com.usbapptransfer.core.protocol.ProtocolFrame;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.ProtocolException;
import java.nio.charset.StandardCharsets;

public class ProtocolFrameTest {

    @Test
    public void roundTrip_validFrame_preservesTypeAndPayload() throws IOException {
        byte[] payload = "Hello USB-C!".getBytes(StandardCharsets.UTF_8);
        ProtocolFrame out = new ProtocolFrame(ProtocolConstants.FRAME_HELLO, payload);
        byte[] wire = out.toWireBytes();
        ProtocolFrame in = ProtocolFrame.readFromStream(new ByteArrayInputStream(wire));
        assertEquals(ProtocolConstants.FRAME_HELLO, in.getType());
        assertArrayEquals(payload, in.getPayload());
    }

    @Test(expected = ProtocolException.class)
    public void readFromStream_corruptedByte_throwsCrcException() throws IOException {
        byte[] wire = new ProtocolFrame(ProtocolConstants.FRAME_FILE_CHUNK, new byte[]{1, 2, 3, 4}).toWireBytes();
        wire[9] ^= 0xFF;
        ProtocolFrame.readFromStream(new ByteArrayInputStream(wire));
    }

    @Test(expected = ProtocolException.class)
    public void readFromStream_badMagic_throwsProtocolException() throws IOException {
        byte[] wire = new ProtocolFrame(ProtocolConstants.FRAME_PING, new byte[0]).toWireBytes();
        wire[0] = 'X';
        ProtocolFrame.readFromStream(new ByteArrayInputStream(wire));
    }
}
