package com.usbapptransfer.core.engine;

import com.usbapptransfer.core.protocol.Sha256Helper;

import java.io.IOException;
import java.io.InputStream;

public final class TransferItemDescriptor {

    public interface StreamSupplier {
        InputStream openStream() throws IOException;
    }

    private final byte itemType;
    private final String fileName;
    private final String groupId;
    private final long sizeBytes;
    private final StreamSupplier streamSupplier;

    public TransferItemDescriptor(byte itemType, String fileName, String groupId, long sizeBytes, StreamSupplier streamSupplier) {
        this.itemType = itemType;
        this.fileName = fileName != null ? fileName : "unnamed.bin";
        this.groupId = groupId != null ? groupId : "";
        this.sizeBytes = Math.max(0L, sizeBytes);
        this.streamSupplier = streamSupplier;
    }

    public byte getItemType() { return itemType; }
    public String getFileName() { return fileName; }
    public String getGroupId() { return groupId; }
    public long getSizeBytes() { return sizeBytes; }

    public InputStream openStream() throws IOException {
        return streamSupplier.openStream();
    }

    public byte[] computeSha256() throws IOException {
        try (InputStream in = openStream()) {
            return Sha256Helper.computeStreamSha256(in);
        }
    }
}
