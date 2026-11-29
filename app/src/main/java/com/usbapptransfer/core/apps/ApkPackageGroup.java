package com.usbapptransfer.core.apps;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ApkPackageGroup {

    private final String groupKey;
    private final String displayTitle;
    private final String packageName;
    private final String versionLabel;
    private final int minSdkRequired;
    private final boolean hasBaseApk;
    private final boolean compatibleWithDevice;
    private final String compatibilityMessage;
    private final List<File> apkFiles;
    private final long totalBytes;

    public ApkPackageGroup(
            String groupKey,
            String displayTitle,
            String packageName,
            String versionLabel,
            int minSdkRequired,
            boolean hasBaseApk,
            boolean compatibleWithDevice,
            String compatibilityMessage,
            List<File> apkFiles,
            long totalBytes) {
        this.groupKey = groupKey;
        this.displayTitle = displayTitle;
        this.packageName = packageName;
        this.versionLabel = versionLabel;
        this.minSdkRequired = minSdkRequired;
        this.hasBaseApk = hasBaseApk;
        this.compatibleWithDevice = compatibleWithDevice;
        this.compatibilityMessage = compatibilityMessage;
        this.apkFiles = Collections.unmodifiableList(new ArrayList<>(apkFiles));
        this.totalBytes = totalBytes;
    }

    public String getGroupKey() { return groupKey; }
    public String getDisplayTitle() { return displayTitle; }
    public String getPackageName() { return packageName; }
    public String getVersionLabel() { return versionLabel; }
    public int getMinSdkRequired() { return minSdkRequired; }
    public boolean hasBaseApk() { return hasBaseApk; }
    public boolean isCompatibleWithDevice() { return compatibleWithDevice; }
    public String getCompatibilityMessage() { return compatibilityMessage; }
    public List<File> getApkFiles() { return apkFiles; }
    public long getTotalBytes() { return totalBytes; }

    public boolean isSplitSet() {
        return apkFiles.size() > 1;
    }
}
