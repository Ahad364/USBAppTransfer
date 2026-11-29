package com.usbapptransfer.core.apps;

import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class AppCompatibilityChecker {

    public static final class CheckOutcome {
        public final boolean installable;
        public final String summary;

        public CheckOutcome(boolean installable, String summary) {
            this.installable = installable;
            this.summary = summary;
        }
    }

    private AppCompatibilityChecker() {}

    public static CheckOutcome evaluate(
            int deviceSdkInt,
            String[] deviceAbis,
            int apkMinSdk,
            boolean hasBaseApk,
            List<File> apkFiles,
            long incomingVersionCode,
            Long installedVersionCodeOrNull) {
        if (!hasBaseApk) {
            return new CheckOutcome(false, "Incompatible: Missing base APK in split set.");
        }
        if (deviceSdkInt < apkMinSdk) {
            return new CheckOutcome(false, String.format(Locale.US, "Incompatible: Requires Android API %d (Device is API %d).", apkMinSdk, deviceSdkInt));
        }
        if (!checkSplitAbiCompatibility(deviceAbis, apkFiles)) {
            return new CheckOutcome(false, "ABI Warning: Split APK targets an architecture not supported by " + Arrays.toString(deviceAbis));
        }
        if (installedVersionCodeOrNull != null && incomingVersionCode > 0 && incomingVersionCode < installedVersionCodeOrNull) {
            return new CheckOutcome(false, String.format(Locale.US, "Downgrade Conflict: Installed v%d is newer than incoming v%d.", installedVersionCodeOrNull, incomingVersionCode));
        }
        if (installedVersionCodeOrNull != null && incomingVersionCode > installedVersionCodeOrNull) {
            return new CheckOutcome(true, String.format(Locale.US, "Compatible Upgrade (v%d -> v%d, API %d >= minSdk %d)", installedVersionCodeOrNull, incomingVersionCode, deviceSdkInt, apkMinSdk));
        }
        return new CheckOutcome(true, String.format(Locale.US, "Compatible (API %d >= minSdk %d)", deviceSdkInt, apkMinSdk));
    }

    public static boolean checkSplitAbiCompatibility(String[] deviceAbis, List<File> apkFiles) {
        if (deviceAbis == null || deviceAbis.length == 0 || apkFiles == null) return true;
        boolean foundAnyAbiSplit = false;
        boolean matchedDeviceAbi = false;

        for (File f : apkFiles) {
            String name = f.getName().toLowerCase(Locale.US);
            String splitAbi = detectAbiToken(name);
            if (splitAbi != null) {
                foundAnyAbiSplit = true;
                for (String devAbi : deviceAbis) {
                    if (splitAbi.equalsIgnoreCase(devAbi)) {
                        matchedDeviceAbi = true;
                        break;
                    }
                }
            }
        }
        return !foundAnyAbiSplit || matchedDeviceAbi;
    }

    private static String detectAbiToken(String lowerFileName) {
        if (lowerFileName.contains("arm64_v8a") || lowerFileName.contains("arm64-v8a")) return "arm64-v8a";
        if (lowerFileName.contains("armeabi_v7a") || lowerFileName.contains("armeabi-v7a")) return "armeabi-v7a";
        if (lowerFileName.contains("x86_64")) return "x86_64";
        if (lowerFileName.contains(".x86.") || lowerFileName.contains("_x86.")) return "x86";
        return null;
    }
}
