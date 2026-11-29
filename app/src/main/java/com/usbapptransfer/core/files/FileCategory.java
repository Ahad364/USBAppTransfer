package com.usbapptransfer.core.files;

import java.util.Locale;

public enum FileCategory {
    ALL("All"),
    PHOTOS("Photo"),
    VIDEOS("Video"),
    AUDIO("Audio"),
    DOCUMENTS("Doc"),
    PDF("PDF"),
    ZIP("ZIP"),
    APK("APK"),
    OTHER("File");

    private final String shortLabel;

    FileCategory(String shortLabel) {
        this.shortLabel = shortLabel;
    }

    public String getShortLabel() {
        return shortLabel;
    }

    public static FileCategory classify(String fileName, String mimeType) {
        String lowerName = fileName != null ? fileName.toLowerCase(Locale.US) : "";
        String lowerMime = mimeType != null ? mimeType.toLowerCase(Locale.US) : "";

        if (lowerName.endsWith(".apk") || "application/vnd.android.package-archive".equals(lowerMime)) {
            return APK;
        }
        if (lowerName.endsWith(".pdf") || "application/pdf".equals(lowerMime)) {
            return PDF;
        }
        if (lowerName.endsWith(".zip") || lowerName.endsWith(".7z") || lowerName.endsWith(".rar") || lowerName.endsWith(".tar") || lowerName.endsWith(".gz") || "application/zip".equals(lowerMime)) {
            return ZIP;
        }
        if (lowerMime.startsWith("image/") || lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") || lowerName.endsWith(".png") || lowerName.endsWith(".webp") || lowerName.endsWith(".heic") || lowerName.endsWith(".gif")) {
            return PHOTOS;
        }
        if (lowerMime.startsWith("video/") || lowerName.endsWith(".mp4") || lowerName.endsWith(".mkv") || lowerName.endsWith(".mov") || lowerName.endsWith(".webm") || lowerName.endsWith(".3gp")) {
            return VIDEOS;
        }
        if (lowerMime.startsWith("audio/") || lowerName.endsWith(".mp3") || lowerName.endsWith(".wav") || lowerName.endsWith(".m4a") || lowerName.endsWith(".ogg") || lowerName.endsWith(".flac") || lowerName.endsWith(".aac")) {
            return AUDIO;
        }
        if (lowerMime.startsWith("text/") || lowerName.endsWith(".txt") || lowerName.endsWith(".doc") || lowerName.endsWith(".docx") || lowerName.endsWith(".xls") || lowerName.endsWith(".xlsx") || lowerName.endsWith(".ppt") || lowerName.endsWith(".pptx") || lowerName.endsWith(".csv") || lowerName.endsWith(".json") || lowerName.endsWith(".xml")) {
            return DOCUMENTS;
        }
        return OTHER;
    }
}
