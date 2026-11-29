package com.usbapptransfer.core.files;

import java.io.File;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class DuplicateDetector {

    private DuplicateDetector() {}

    public static String signature(String fileName, long sizeBytes) {
        String norm = fileName != null ? fileName.trim().toLowerCase(Locale.US) : "";
        return norm + "::" + sizeBytes;
    }

    public static Set<String> indexDirectory(File dir) {
        Set<String> set = new HashSet<>();
        if (dir == null || !dir.exists()) return set;
        File[] files = dir.listFiles();
        if (files == null) return set;
        for (File f : files) {
            if (f.isFile()) {
                set.add(signature(f.getName(), f.length()));
            }
        }
        return set;
    }

    public static boolean isDuplicateNameAndSize(String fileName, long sizeBytes, Set<String> knownSignatures) {
        if (knownSignatures == null || knownSignatures.isEmpty()) return false;
        return knownSignatures.contains(signature(fileName, sizeBytes));
    }
}
