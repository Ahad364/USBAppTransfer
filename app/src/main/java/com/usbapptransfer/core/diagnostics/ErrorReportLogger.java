package com.usbapptransfer.core.diagnostics;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class ErrorReportLogger {

    public static final class ErrorEntry {
        public final long timestampMs;
        public final String category;
        public final String message;
        public final String detail;

        public ErrorEntry(long timestampMs, String category, String message, String detail) {
            this.timestampMs = timestampMs;
            this.category = category != null ? category : "GENERAL";
            this.message = message != null ? message : "";
            this.detail = detail != null ? detail : "";
        }

        public String formatLine() {
            String ts = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(new Date(timestampMs));
            return "[" + ts + "] [" + category + "] " + message + (detail.isEmpty() ? "" : " — " + detail);
        }
    }

    private static final int MAX_ENTRIES = 60;
    private final File logFile;

    public ErrorReportLogger(File logFile) {
        this.logFile = logFile;
    }

    public synchronized void log(String category, String message, String detail) {
        List<ErrorEntry> list = loadAll();
        list.add(0, new ErrorEntry(System.currentTimeMillis(), category, message, detail));
        if (list.size() > MAX_ENTRIES) {
            list = new ArrayList<>(list.subList(0, MAX_ENTRIES));
        }
        saveAll(list);
    }

    public synchronized List<ErrorEntry> loadAll() {
        List<ErrorEntry> out = new ArrayList<>();
        if (!logFile.exists()) return out;
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(logFile), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                ErrorEntry entry = decode(line);
                if (entry != null) out.add(entry);
            }
        } catch (IOException ignored) {
        }
        return out;
    }

    public synchronized String formatRecentSummary(int maxLines) {
        List<ErrorEntry> list = loadAll();
        if (list.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        int count = Math.min(maxLines, list.size());
        for (int i = 0; i < count; i++) {
            if (i > 0) sb.append("\n");
            sb.append(list.get(i).formatLine());
        }
        return sb.toString();
    }

    public synchronized void clear() {
        if (logFile.exists()) {
            logFile.delete();
        }
    }

    private void saveAll(List<ErrorEntry> list) {
        File parent = logFile.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        try (BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(logFile), StandardCharsets.UTF_8))) {
            for (ErrorEntry e : list) {
                bw.write(encode(e));
                bw.newLine();
            }
        } catch (IOException ignored) {
        }
    }

    public static String encode(ErrorEntry e) {
        return e.timestampMs + "|" + b64(e.category) + "|" + b64(e.message) + "|" + b64(e.detail);
    }

    public static ErrorEntry decode(String line) {
        if (line == null || line.trim().isEmpty()) return null;
        String[] parts = line.split("\\|", -1);
        if (parts.length < 4) return null;
        try {
            return new ErrorEntry(Long.parseLong(parts[0]), unb64(parts[1]), unb64(parts[2]), unb64(parts[3]));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String b64(String s) {
        return Base64.getEncoder().encodeToString((s != null ? s : "").getBytes(StandardCharsets.UTF_8));
    }

    private static String unb64(String s) {
        return new String(Base64.getDecoder().decode(s), StandardCharsets.UTF_8);
    }
}
