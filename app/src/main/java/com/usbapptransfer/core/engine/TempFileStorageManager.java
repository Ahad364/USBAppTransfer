package com.usbapptransfer.core.engine;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.UUID;

public final class TempFileStorageManager {

    private final File stagingDir;
    private final File destinationDir;

    public TempFileStorageManager(File stagingDir, File destinationDir) {
        this.stagingDir = stagingDir;
        this.destinationDir = destinationDir;
    }

    public boolean ensureDirectories() {
        boolean sOk = stagingDir.exists() || stagingDir.mkdirs();
        boolean dOk = destinationDir.exists() || destinationDir.mkdirs();
        return sOk && dOk;
    }

    public long getAvailableDestinationBytes() {
        ensureDirectories();
        return destinationDir.getUsableSpace();
    }

    public File createTempPartFile(String originalFileName) throws IOException {
        if (!ensureDirectories()) throw new IOException("Unable to create staging/destination directories.");
        String safeBase = sanitizeFileName(originalFileName);
        String uniqueName = safeBase + "." + UUID.randomUUID().toString().substring(0, 8) + ".part";
        File partFile = new File(stagingDir, uniqueName);
        if (!partFile.createNewFile()) throw new IOException("Failed to create temp part file: " + partFile.getName());
        return partFile;
    }

    public File promoteVerifiedFile(File partFile, String targetFileName) throws IOException {
        if (!ensureDirectories()) throw new IOException("Destination directory unavailable.");
        String safeName = sanitizeFileName(targetFileName);
        File target = resolveCollisionFreeTarget(destinationDir, safeName);
        if (partFile.renameTo(target)) return target;
        try (FileInputStream fis = new FileInputStream(partFile); FileOutputStream fos = new FileOutputStream(target)) {
            byte[] buf = new byte[16 * 1024];
            int r;
            while ((r = fis.read(buf)) != -1) fos.write(buf, 0, r);
            fos.flush();
        } catch (IOException e) {
            deleteQuietly(target);
            throw e;
        }
        deleteQuietly(partFile);
        return target;
    }

    public void cleanupStaleTempFiles() {
        File[] files = stagingDir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isFile() && f.getName().endsWith(".part")) deleteQuietly(f);
        }
    }

    public static void deleteQuietly(File file) {
        if (file != null && file.exists()) {
            file.delete();
        }
    }

    public static String sanitizeFileName(String rawName) {
        if (rawName == null || rawName.trim().isEmpty()) return "received_file";
        String clean = rawName.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        while (clean.startsWith(".")) clean = clean.substring(1);
        return clean.isEmpty() ? "received_file" : clean;
    }

    private static File resolveCollisionFreeTarget(File dir, String fileName) {
        File candidate = new File(dir, fileName);
        if (!candidate.exists()) return candidate;
        int dot = fileName.lastIndexOf('.');
        String base = (dot > 0) ? fileName.substring(0, dot) : fileName;
        String ext = (dot > 0) ? fileName.substring(dot) : "";
        int counter = 1;
        while (candidate.exists()) {
            candidate = new File(dir, base + " (" + counter + ")" + ext);
            counter++;
        }
        return candidate;
    }

    public File getDestinationDir() { return destinationDir; }
}
