package com.usbapptransfer.core.files;

import com.usbapptransfer.core.protocol.Sha256Helper;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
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

    public static Map<String, File> indexDirectorySha256(File dir) {
        Map<String, File> map = new HashMap<>();
        if (dir == null || !dir.exists()) return map;
        File[] files = dir.listFiles();
        if (files == null) return map;
        for (File f : files) {
            if (!f.isFile()) continue;
            try (FileInputStream fis = new FileInputStream(f)) {
                String hex = Sha256Helper.toHex(Sha256Helper.computeStreamSha256(fis));
                map.put(hex, f);
            } catch (IOException ignored) {
            }
        }
        return map;
    }

    public static File findSha256Match(String sha256Hex, Map<String, File> shaIndex) {
        if (sha256Hex == null || shaIndex == null) return null;
        return shaIndex.get(sha256Hex.toLowerCase(Locale.US));
    }

    public static boolean isDuplicateNameAndSize(String fileName, long sizeBytes, Set<String> knownSignatures) {
        if (knownSignatures == null || knownSignatures.isEmpty()) return false;
        return knownSignatures.contains(signature(fileName, sizeBytes));
    }
}
