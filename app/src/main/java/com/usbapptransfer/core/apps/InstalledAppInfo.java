package com.usbapptransfer.core.apps;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class InstalledAppInfo {

    private final String appName;
    private final String packageName;
    private final String versionName;
    private final long versionCode;
    private final int minSdkVersion;
    private final int targetSdkVersion;
    private final boolean systemApp;
    private final String baseApkPath;
    private final List<String> splitApkPaths;
    private final long totalApkBytes;

    public InstalledAppInfo(
            String appName,
            String packageName,
            String versionName,
            long versionCode,
            int minSdkVersion,
            int targetSdkVersion,
            boolean systemApp,
            String baseApkPath,
            List<String> splitApkPaths,
            long totalApkBytes) {
        this.appName = appName != null ? appName : packageName;
        this.packageName = packageName;
        this.versionName = versionName != null ? versionName : "N/A";
        this.versionCode = versionCode;
        this.minSdkVersion = minSdkVersion;
        this.targetSdkVersion = targetSdkVersion;
        this.systemApp = systemApp;
        this.baseApkPath = baseApkPath;
        this.splitApkPaths = Collections.unmodifiableList(splitApkPaths != null ? new ArrayList<>(splitApkPaths) : new ArrayList<>());
        this.totalApkBytes = totalApkBytes;
    }

    public String getAppName() { return appName; }
    public String getPackageName() { return packageName; }
    public String getVersionName() { return versionName; }
    public long getVersionCode() { return versionCode; }
    public int getMinSdkVersion() { return minSdkVersion; }
    public int getTargetSdkVersion() { return targetSdkVersion; }
    public boolean isSystemApp() { return systemApp; }
    public String getBaseApkPath() { return baseApkPath; }
    public List<String> getSplitApkPaths() { return splitApkPaths; }
    public long getTotalApkBytes() { return totalApkBytes; }

    public boolean hasSplits() {
        return !splitApkPaths.isEmpty();
    }

    public int getTotalApkFileCount() {
        return 1 + splitApkPaths.size();
    }
}
