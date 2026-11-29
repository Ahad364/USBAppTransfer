package com.usbapptransfer.core.files;

public final class BrowsableFileItem {

    private final String uriString;
    private final String displayName;
    private final String mimeType;
    private final long sizeBytes;
    private final long lastModifiedMs;
    private final FileCategory category;
    private final String sourceLabel;

    public BrowsableFileItem(String uriString, String displayName, String mimeType, long sizeBytes, long lastModifiedMs, FileCategory category, String sourceLabel) {
        this.uriString = uriString;
        this.displayName = displayName != null ? displayName : "file";
        this.mimeType = mimeType != null ? mimeType : "application/octet-stream";
        this.sizeBytes = Math.max(0L, sizeBytes);
        this.lastModifiedMs = lastModifiedMs;
        this.category = category != null ? category : FileCategory.OTHER;
        this.sourceLabel = sourceLabel != null ? sourceLabel : "Local";
    }

    public String getUriString() { return uriString; }
    public String getDisplayName() { return displayName; }
    public String getMimeType() { return mimeType; }
    public long getSizeBytes() { return sizeBytes; }
    public long getLastModifiedMs() { return lastModifiedMs; }
    public FileCategory getCategory() { return category; }
    public String getSourceLabel() { return sourceLabel; }
}
