package com.usbapptransfer.core.history;

public final class TransferHistoryEntry {

    public static final String DIR_SENT = "SENT";
    public static final String DIR_RECEIVED = "RECEIVED";

    private final String id;
    private final long timestampMs;
    private final String direction;
    private final String peerLabel;
    private final int itemCount;
    private final long totalBytes;
    private final String status;
    private final String summaryMessage;
    private final String fileNamesSummary;
    private final String sha256Hex;

    public TransferHistoryEntry(String id, long timestampMs, String direction, String peerLabel, int itemCount, long totalBytes, String status, String summaryMessage, String fileNamesSummary, String sha256Hex) {
        this.id = id != null ? id : "";
        this.timestampMs = timestampMs;
        this.direction = direction != null ? direction : DIR_SENT;
        this.peerLabel = peerLabel != null ? peerLabel : "USB Peer";
        this.itemCount = itemCount;
        this.totalBytes = totalBytes;
        this.status = status != null ? status : "UNKNOWN";
        this.summaryMessage = summaryMessage != null ? summaryMessage : "";
        this.fileNamesSummary = fileNamesSummary != null ? fileNamesSummary : "";
        this.sha256Hex = sha256Hex != null ? sha256Hex : "";
    }

    public String getId() { return id; }
    public long getTimestampMs() { return timestampMs; }
    public String getDirection() { return direction; }
    public String getPeerLabel() { return peerLabel; }
    public int getItemCount() { return itemCount; }
    public long getTotalBytes() { return totalBytes; }
    public String getStatus() { return status; }
    public String getSummaryMessage() { return summaryMessage; }
    public String getFileNamesSummary() { return fileNamesSummary; }
    public String getSha256Hex() { return sha256Hex; }
}
