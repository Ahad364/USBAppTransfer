package com.usbapptransfer.core.queue;

import com.usbapptransfer.core.engine.TransferItemDescriptor;

public final class TransferQueueItem {

    private final String key;
    private final byte itemType;
    private final String fileName;
    private final String groupId;
    private final long sizeBytes;
    private final boolean duplicateWarning;
    private final TransferItemDescriptor.StreamSupplier streamSupplier;

    public TransferQueueItem(String key, byte itemType, String fileName, String groupId, long sizeBytes, boolean duplicateWarning, TransferItemDescriptor.StreamSupplier streamSupplier) {
        this.key = key;
        this.itemType = itemType;
        this.fileName = fileName;
        this.groupId = groupId != null ? groupId : "";
        this.sizeBytes = Math.max(0L, sizeBytes);
        this.duplicateWarning = duplicateWarning;
        this.streamSupplier = streamSupplier;
    }

    public String getKey() { return key; }
    public byte getItemType() { return itemType; }
    public String getFileName() { return fileName; }
    public String getGroupId() { return groupId; }
    public long getSizeBytes() { return sizeBytes; }
    public boolean isDuplicateWarning() { return duplicateWarning; }

    public TransferItemDescriptor toDescriptor() {
        return new TransferItemDescriptor(itemType, fileName, groupId, sizeBytes, streamSupplier);
    }
}
