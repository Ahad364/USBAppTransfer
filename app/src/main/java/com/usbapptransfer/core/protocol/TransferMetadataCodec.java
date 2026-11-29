package com.usbapptransfer.core.protocol;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class TransferMetadataCodec {

    private TransferMetadataCodec() {}

    public static final class HelloMessage {
        public final int protocolVersion;
        public final String deviceLabel;
        public final boolean accepted;
        public HelloMessage(int protocolVersion, String deviceLabel, boolean accepted) {
            this.protocolVersion = protocolVersion;
            this.deviceLabel = deviceLabel != null ? deviceLabel : "Android Device";
            this.accepted = accepted;
        }
    }

    public static final class OfferItemSummary {
        public final int index;
        public final byte itemType;
        public final String name;
        public final String groupId;
        public final long sizeBytes;
        public OfferItemSummary(int index, byte itemType, String name, String groupId, long sizeBytes) {
            this.index = index;
            this.itemType = itemType;
            this.name = name != null ? name : "file";
            this.groupId = groupId != null ? groupId : "";
            this.sizeBytes = sizeBytes;
        }
    }

    public static final class BatchOfferMessage {
        public final long totalBytes;
        public final List<OfferItemSummary> items;
        public BatchOfferMessage(long totalBytes, List<OfferItemSummary> items) {
            this.totalBytes = totalBytes;
            this.items = items;
        }
    }

    public static final class FileHeaderMessage {
        public final int index;
        public final byte itemType;
        public final String name;
        public final String groupId;
        public final long sizeBytes;
        public final byte[] expectedSha256;
        public FileHeaderMessage(int index, byte itemType, String name, String groupId, long sizeBytes, byte[] expectedSha256) {
            this.index = index;
            this.itemType = itemType;
            this.name = name != null ? name : "file";
            this.groupId = groupId != null ? groupId : "";
            this.sizeBytes = sizeBytes;
            this.expectedSha256 = expectedSha256 != null ? expectedSha256 : new byte[32];
        }
    }

    public static final class FileAckMessage {
        public final int index;
        public final byte statusCode;
        public final String message;
        public FileAckMessage(int index, byte statusCode, String message) {
            this.index = index;
            this.statusCode = statusCode;
            this.message = message != null ? message : "";
        }
    }

    public static byte[] encodeHello(HelloMessage msg) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(baos);
        dos.writeInt(msg.protocolVersion);
        dos.writeBoolean(msg.accepted);
        writeUtf(dos, msg.deviceLabel);
        dos.flush();
        return baos.toByteArray();
    }

    public static HelloMessage decodeHello(byte[] bytes) throws IOException {
        DataInputStream dis = new DataInputStream(new ByteArrayInputStream(bytes));
        int version = dis.readInt();
        boolean accepted = dis.readBoolean();
        String label = readUtf(dis);
        return new HelloMessage(version, label, accepted);
    }

    public static byte[] encodeBatchOffer(BatchOfferMessage msg) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(baos);
        dos.writeLong(msg.totalBytes);
        dos.writeInt(msg.items.size());
        for (OfferItemSummary item : msg.items) {
            dos.writeInt(item.index);
            dos.writeByte(item.itemType);
            writeUtf(dos, item.name);
            writeUtf(dos, item.groupId);
            dos.writeLong(item.sizeBytes);
        }
        dos.flush();
        return baos.toByteArray();
    }

    public static BatchOfferMessage decodeBatchOffer(byte[] bytes) throws IOException {
        DataInputStream dis = new DataInputStream(new ByteArrayInputStream(bytes));
        long totalBytes = dis.readLong();
        int count = dis.readInt();
        if (count < 0 || count > 10000) throw new IOException("Invalid batch item count: " + count);
        List<OfferItemSummary> items = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            items.add(new OfferItemSummary(dis.readInt(), dis.readByte(), readUtf(dis), readUtf(dis), dis.readLong()));
        }
        return new BatchOfferMessage(totalBytes, items);
    }

    public static byte[] encodeFileHeader(FileHeaderMessage msg) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(baos);
        dos.writeInt(msg.index);
        dos.writeByte(msg.itemType);
        writeUtf(dos, msg.name);
        writeUtf(dos, msg.groupId);
        dos.writeLong(msg.sizeBytes);
        dos.writeInt(msg.expectedSha256.length);
        dos.write(msg.expectedSha256);
        dos.flush();
        return baos.toByteArray();
    }

    public static FileHeaderMessage decodeFileHeader(byte[] bytes) throws IOException {
        DataInputStream dis = new DataInputStream(new ByteArrayInputStream(bytes));
        int index = dis.readInt();
        byte type = dis.readByte();
        String name = readUtf(dis);
        String groupId = readUtf(dis);
        long size = dis.readLong();
        int shaLen = dis.readInt();
        if (shaLen < 0 || shaLen > 64) throw new IOException("Invalid SHA length: " + shaLen);
        byte[] sha = new byte[shaLen];
        dis.readFully(sha);
        return new FileHeaderMessage(index, type, name, groupId, size, sha);
    }

    public static byte[] encodeFileAck(FileAckMessage msg) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(baos);
        dos.writeInt(msg.index);
        dos.writeByte(msg.statusCode);
        writeUtf(dos, msg.message);
        dos.flush();
        return baos.toByteArray();
    }

    public static FileAckMessage decodeFileAck(byte[] bytes) throws IOException {
        DataInputStream dis = new DataInputStream(new ByteArrayInputStream(bytes));
        return new FileAckMessage(dis.readInt(), dis.readByte(), readUtf(dis));
    }

    public static byte[] encodeText(String text) {
        return (text != null ? text : "").getBytes(StandardCharsets.UTF_8);
    }

    public static String decodeText(byte[] bytes) {
        return bytes != null ? new String(bytes, StandardCharsets.UTF_8) : "";
    }

    private static void writeUtf(DataOutputStream dos, String value) throws IOException {
        byte[] utf = (value != null ? value : "").getBytes(StandardCharsets.UTF_8);
        dos.writeInt(utf.length);
        dos.write(utf);
    }

    private static String readUtf(DataInputStream dis) throws IOException {
        int len = dis.readInt();
        if (len < 0 || len > 65536) throw new IOException("Invalid UTF field length: " + len);
        byte[] utf = new byte[len];
        if (len > 0) dis.readFully(utf);
        return new String(utf, StandardCharsets.UTF_8);
    }
}
