package com.usbapptransfer.core.history;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

public final class TransferHistoryStore {

    private static final int MAX_HISTORY_RECORDS = 200;
    private final File historyFile;

    public TransferHistoryStore(File historyFile) {
        this.historyFile = historyFile;
    }

    public synchronized void addEntry(TransferHistoryEntry entry) {
        List<TransferHistoryEntry> existing = loadAll();
        existing.add(0, entry);
        if (existing.size() > MAX_HISTORY_RECORDS) {
            existing = new ArrayList<>(existing.subList(0, MAX_HISTORY_RECORDS));
        }
        saveAll(existing);
    }

    public synchronized List<TransferHistoryEntry> loadAll() {
        List<TransferHistoryEntry> list = new ArrayList<>();
        if (!historyFile.exists()) return list;
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(historyFile), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                TransferHistoryEntry entry = decodeLine(line);
                if (entry != null) list.add(entry);
            }
        } catch (IOException ignored) {
        }
        return list;
    }

    public synchronized void clear() {
        if (historyFile.exists()) {
            historyFile.delete();
        }
    }

    private void saveAll(List<TransferHistoryEntry> entries) {
        File parent = historyFile.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        try (BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(historyFile), StandardCharsets.UTF_8))) {
            for (TransferHistoryEntry e : entries) {
                bw.write(encodeLine(e));
                bw.newLine();
            }
        } catch (IOException ignored) {
        }
    }

    public static String encodeLine(TransferHistoryEntry e) {
        return b64(e.getId()) + "|" + e.getTimestampMs() + "|" + b64(e.getDirection()) + "|" + b64(e.getPeerLabel())
                + "|" + e.getItemCount() + "|" + e.getTotalBytes() + "|" + b64(e.getStatus())
                + "|" + b64(e.getSummaryMessage()) + "|" + b64(e.getFileNamesSummary()) + "|" + b64(e.getSha256Hex());
    }

    public static TransferHistoryEntry decodeLine(String line) {
        if (line == null || line.trim().isEmpty()) return null;
        String[] parts = line.split("\\|", -1);
        if (parts.length < 10) return null;
        try {
            return new TransferHistoryEntry(
                    unb64(parts[0]),
                    Long.parseLong(parts[1]),
                    unb64(parts[2]),
                    unb64(parts[3]),
                    Integer.parseInt(parts[4]),
                    Long.parseLong(parts[5]),
                    unb64(parts[6]),
                    unb64(parts[7]),
                    unb64(parts[8]),
                    unb64(parts[9]));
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
