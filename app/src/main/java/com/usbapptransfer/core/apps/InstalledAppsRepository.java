package com.usbapptransfer.core.apps;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Build;

import androidx.annotation.Nullable;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public final class InstalledAppsRepository {

    private InstalledAppsRepository() {}

    @SuppressWarnings("deprecation")
    public static List<InstalledAppInfo> loadAccessibleApps(Context context) {
        PackageManager pm = context.getPackageManager();
        List<PackageInfo> packages = pm.getInstalledPackages(0);
        List<InstalledAppInfo> result = new ArrayList<>();
        for (PackageInfo pkg : packages) {
            InstalledAppInfo info = toModel(pm, pkg);
            if (info != null) {
                result.add(info);
            }
        }
        Collections.sort(result, Comparator.comparing(InstalledAppInfo::getAppName, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    @SuppressWarnings("deprecation")
    @Nullable
    public static InstalledAppInfo loadSingleApp(Context context, String packageName) {
        PackageManager pm = context.getPackageManager();
        try {
            PackageInfo pkg = pm.getPackageInfo(packageName, 0);
            return toModel(pm, pkg);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    @Nullable
    public static Drawable loadAppIcon(Context context, String packageName) {
        try {
            return context.getPackageManager().getApplicationIcon(packageName);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    @Nullable
    private static InstalledAppInfo toModel(PackageManager pm, PackageInfo pkg) {
        ApplicationInfo app = pkg.applicationInfo;
        if (app == null) return null;

        String basePath = (app.publicSourceDir != null && !app.publicSourceDir.isEmpty())
                ? app.publicSourceDir
                : app.sourceDir;
        if (basePath == null) return null;

        File baseFile = new File(basePath);
        if (!baseFile.exists() || !baseFile.canRead()) {
            return null;
        }

        long totalBytes = baseFile.length();
        List<String> splits = new ArrayList<>();
        String[] rawSplits = (app.splitPublicSourceDirs != null && app.splitPublicSourceDirs.length > 0)
                ? app.splitPublicSourceDirs
                : app.splitSourceDirs;

        if (rawSplits != null) {
            for (String splitPath : rawSplits) {
                if (splitPath == null) continue;
                File sf = new File(splitPath);
                if (sf.exists() && sf.canRead()) {
                    splits.add(splitPath);
                    totalBytes += sf.length();
                }
            }
        }

        CharSequence labelSeq = app.loadLabel(pm);
        String label = labelSeq != null ? labelSeq.toString().trim() : pkg.packageName;
        if (label.isEmpty()) label = pkg.packageName;

        long vCode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                ? pkg.getLongVersionCode()
                : pkg.versionCode;

        boolean isSystem = (app.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        return new InstalledAppInfo(
                label,
                pkg.packageName,
                pkg.versionName,
                vCode,
                app.minSdkVersion,
                app.targetSdkVersion,
                isSystem,
                basePath,
                splits,
                totalBytes);
    }
}
