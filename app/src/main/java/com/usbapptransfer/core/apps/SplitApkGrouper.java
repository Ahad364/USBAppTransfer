package com.usbapptransfer.core.apps;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SplitApkGrouper {

    private SplitApkGrouper() {}

    public static String extractGroupPrefix(String fileName) {
        if (fileName == null) return "";
        int idx = fileName.indexOf("__");
        if (idx > 0 && fileName.toLowerCase(Locale.US).endsWith(".apk")) {
            return fileName.substring(0, idx);
        }
        return "";
    }

    public static boolean isBaseApkName(String fileName) {
        if (fileName == null) return false;
        String lower = fileName.toLowerCase(Locale.US);
        if (!lower.endsWith(".apk")) return false;
        return !lower.contains("__split_");
    }

    public static List<ApkPackageGroup> groupRawFilesPure(List<File> allApkFiles, int deviceSdkInt) {
        Map<String, List<File>> buckets = new LinkedHashMap<>();
        for (File f : allApkFiles) {
            if (f == null || !f.isFile()) continue;
            if (!f.getName().toLowerCase(Locale.US).endsWith(".apk")) continue;
            String prefix = extractGroupPrefix(f.getName());
            String key = prefix.isEmpty() ? ("single::" + f.getName()) : ("split::" + prefix);
            buckets.computeIfAbsent(key, k -> new ArrayList<>()).add(f);
        }

        List<ApkPackageGroup> groups = new ArrayList<>();
        for (Map.Entry<String, List<File>> entry : buckets.entrySet()) {
            List<File> files = entry.getValue();
            File base = null;
            long total = 0L;
            for (File f : files) {
                total += f.length();
                if (isBaseApkName(f.getName()) && base == null) {
                    base = f;
                }
            }
            boolean hasBase = base != null;
            String key = entry.getKey();
            String pkgName = key.startsWith("split::") ? key.substring("split::".length()) : (hasBase ? base.getName() : files.get(0).getName());
            String title = hasBase ? base.getName() : pkgName;
            boolean compat = hasBase && deviceSdkInt >= 21;
            String msg = hasBase
                    ? "Ready to install (" + files.size() + " APK file" + (files.size() > 1 ? "s" : "") + ")"
                    : "Incomplete Split APK set: missing __base.apk";
            groups.add(new ApkPackageGroup(key, title, pkgName, "Unknown", 0, hasBase, compat, msg, files, total));
        }
        return groups;
    }

    @SuppressWarnings("deprecation")
    public static List<ApkPackageGroup> inspectAndGroupReceivedApks(Context context, File receivedDir) {
        List<File> apks = collectApkFilesRecursive(receivedDir);
        List<ApkPackageGroup> pureGroups = groupRawFilesPure(apks, Build.VERSION.SDK_INT);
        PackageManager pm = context.getPackageManager();
        List<ApkPackageGroup> enriched = new ArrayList<>(pureGroups.size());

        for (ApkPackageGroup g : pureGroups) {
            if (!g.hasBaseApk()) {
                enriched.add(g);
                continue;
            }
            File baseFile = null;
            for (File f : g.getApkFiles()) {
                if (isBaseApkName(f.getName())) {
                    baseFile = f;
                    break;
                }
            }
            if (baseFile == null) {
                enriched.add(g);
                continue;
            }
            PackageInfo info = pm.getPackageArchiveInfo(baseFile.getAbsolutePath(), 0);
            if (info == null || info.applicationInfo == null) {
                enriched.add(new ApkPackageGroup(
                        g.getGroupKey(),
                        baseFile.getName(),
                        g.getPackageName(),
                        "Invalid APK",
                        0,
                        true,
                        false,
                        "Unable to parse APK manifest archive.",
                        g.getApkFiles(),
                        g.getTotalBytes()));
                continue;
            }
            info.applicationInfo.sourceDir = baseFile.getAbsolutePath();
            info.applicationInfo.publicSourceDir = baseFile.getAbsolutePath();
            CharSequence labelSeq = info.applicationInfo.loadLabel(pm);
            String title = labelSeq != null ? labelSeq.toString().trim() : info.packageName;
            if (title.isEmpty()) title = info.packageName;
            long incomingVCode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ? info.getLongVersionCode() : info.versionCode;
            String vLabel = (info.versionName != null ? info.versionName : "1.0") + " (" + incomingVCode + ")";
            int minSdk = info.applicationInfo.minSdkVersion;

            Long installedVCode = null;
            try {
                PackageInfo existing = pm.getPackageInfo(info.packageName, 0);
                installedVCode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ? existing.getLongVersionCode() : existing.versionCode;
            } catch (PackageManager.NameNotFoundException ignored) {
            }

            AppCompatibilityChecker.CheckOutcome check = AppCompatibilityChecker.evaluate(
                    Build.VERSION.SDK_INT,
                    Build.SUPPORTED_ABIS,
                    minSdk,
                    true,
                    g.getApkFiles(),
                    incomingVCode,
                    installedVCode);

            enriched.add(new ApkPackageGroup(
                    g.getGroupKey(),
                    title,
                    info.packageName,
                    vLabel,
                    minSdk,
                    true,
                    check.installable,
                    check.summary,
                    g.getApkFiles(),
                    g.getTotalBytes()));
        }
        return enriched;
    }

    private static List<File> collectApkFilesRecursive(File dir) {
        List<File> out = new ArrayList<>();
        if (dir == null || !dir.exists()) return out;
        File[] list = dir.listFiles();
        if (list == null) return out;
        for (File f : list) {
            if (f.isDirectory()) {
                out.addAll(collectApkFilesRecursive(f));
            } else if (f.isFile() && f.getName().toLowerCase(Locale.US).endsWith(".apk")) {
                out.add(f);
            }
        }
        return out;
    }
}
