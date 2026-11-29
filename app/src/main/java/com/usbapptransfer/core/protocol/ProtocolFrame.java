package com.usbapptransfer.core.protocol;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.net.ProtocolException;
import java.util.Arrays;
import java.util.zip.CRC32;

public final class ProtocolFrame {

    private final byte type;
    private final byte[] payload;

    public ProtocolFrame(byte type, byte[] payload) {
        this.type = type;
        this.payload = payload != null ? payload : new byte[0];
    }

    public byte getType() { return type; }
    public byte[] getPayload() { return payload; }

    public byte[] toWireBytes() throws IOException {
        if (payload.length > ProtocolConstants.MAX_FRAME_PAYLOAD_BYTES) {
            throw new ProtocolException("Payload exceeds max frame limit: " + payload.length);
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream(13 + payload.length);
        DataOutputStream dos = new DataOutputStream(baos);
        dos.write(ProtocolConstants.MAGIC);
        dos.writeByte(type);
        dos.writeInt(payload.length);
        dos.write(payload);
        dos.writeInt(computeCrc32(type, payload));
        dos.flush();
        return baos.toByteArray();
    }

    public static ProtocolFrame readFromStream(InputStream in) throws IOException {
        DataInputStream dis = new DataInputStream(in);
        byte[] magic = new byte[4];
        int first = dis.read();
        if (first < 0) throw new EOFException("End of wired stream reached.");
        magic[0] = (byte) first;
        dis.readFully(magic, 1, 3);
        if (!Arrays.equals(magic, ProtocolConstants.MAGIC)) {
            throw new ProtocolException("Invalid UAT1 frame magic header.");
        }
        byte frameType = dis.readByte();
        int payloadLen = dis.readInt();
        if (payloadLen < 0 || payloadLen > ProtocolConstants.MAX_FRAME_PAYLOAD_BYTES) {
            throw new ProtocolException("Invalid UAT1 payload length: " + payloadLen);
        }
        byte[] data = new byte[payloadLen];
        if (payloadLen > 0) dis.readFully(data);
        int expectedCrc = dis.readInt();
        int actualCrc = computeCrc32(frameType, data);
        if (expectedCrc != actualCrc) {
            throw new ProtocolException("Frame CRC-32 mismatch (corrupt USB packet).");
        }
        return new ProtocolFrame(frameType, data);
    }

    public static int computeCrc32(byte frameType, byte[] payload) {
        CRC32 crc = new CRC32();
        crc.update(frameType);
        int len = payload.length;
        crc.update((len >>> 24) & 0xFF);
        crc.update((len >>> 16) & 0xFF);
        crc.update((len >>> 8) & 0xFF);
        crc.update(len & 0xFF);
        if (len > 0) crc.update(payload, 0, len);
        return (int) crc.getValue();
    }
}
