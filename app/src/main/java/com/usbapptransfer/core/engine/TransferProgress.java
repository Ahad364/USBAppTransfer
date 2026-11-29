package com.usbapptransfer.core.engine;

public final class TransferProgress {

    private final TransferState state;
    private final String currentFileName;
    private final int currentItemIndex;
    private final int totalItems;
    private final long fileBytesTransferred;
    private final long fileTotalBytes;
    private final long batchBytesTransferred;
    private final long batchTotalBytes;
    private final long speedBytesPerSec;
    private final String message;

    public TransferProgress(TransferState state, String currentFileName, int currentItemIndex, int totalItems, long fileBytesTransferred, long fileTotalBytes, long batchBytesTransferred, long batchTotalBytes, long speedBytesPerSec, String message) {
        this.state = state;
        this.currentFileName = currentFileName != null ? currentFileName : "";
        this.currentItemIndex = currentItemIndex;
        this.totalItems = totalItems;
        this.fileBytesTransferred = fileBytesTransferred;
        this.fileTotalBytes = fileTotalBytes;
        this.batchBytesTransferred = batchBytesTransferred;
        this.batchTotalBytes = batchTotalBytes;
        this.speedBytesPerSec = speedBytesPerSec;
        this.message = message != null ? message : "";
    }

    public TransferState getState() { return state; }
    public String getCurrentFileName() { return currentFileName; }
    public int getCurrentItemIndex() { return currentItemIndex; }
    public int getTotalItems() { return totalItems; }
    public long getFileBytesTransferred() { return fileBytesTransferred; }
    public long getFileTotalBytes() { return fileTotalBytes; }
    public long getBatchBytesTransferred() { return batchBytesTransferred; }
    public long getBatchTotalBytes() { return batchTotalBytes; }
    public long getSpeedBytesPerSec() { return speedBytesPerSec; }
    public String getMessage() { return message; }

    public int getOverallPercent() {
        if (batchTotalBytes <= 0L) return state == TransferState.COMPLETED ? 100 : 0;
        return (int) Math.min(100L, (batchBytesTransferred * 100L) / batchTotalBytes);
    }
}
