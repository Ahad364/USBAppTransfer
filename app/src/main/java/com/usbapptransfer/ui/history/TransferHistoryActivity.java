package com.usbapptransfer.ui.history;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.usbapptransfer.R;
import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.core.history.TransferHistoryEntry;
import com.usbapptransfer.core.history.TransferHistoryStore;
import com.usbapptransfer.databinding.ActivityTransferHistoryBinding;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TransferHistoryActivity extends AppCompatActivity {

    private enum HistFilter { ALL, SENT, RECEIVED, FAILED }

    private ActivityTransferHistoryBinding binding;
    private TransferHistoryStore store;
    private TransferHistoryAdapter adapter;
    private final List<TransferHistoryEntry> allEntries = new ArrayList<>();
    private HistFilter filter = HistFilter.ALL;
    private String searchQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        binding = ActivityTransferHistoryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootHistory, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        store = new TransferHistoryStore(new File(getFilesDir(), "transfer_history.dat"));
        adapter = new TransferHistoryAdapter(this::showEntryDetails);
        binding.recyclerHistory.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerHistory.setAdapter(adapter);

        binding.btnBackHistory.setOnClickListener(v -> finish());
        binding.btnClearHistory.setOnClickListener(v -> confirmClearHistory());

        binding.chipGroupHistoryFilter.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.chipHistSent) filter = HistFilter.SENT;
            else if (id == R.id.chipHistReceived) filter = HistFilter.RECEIVED;
            else if (id == R.id.chipHistFailed) filter = HistFilter.FAILED;
            else filter = HistFilter.ALL;
            applyFilter();
        });

        binding.etSearchHistory.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { searchQuery = s != null ? s.toString().trim().toLowerCase(Locale.US) : ""; applyFilter(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        loadHistory();
    }

    private void loadHistory() {
        allEntries.clear();
        allEntries.addAll(store.loadAll());
        int completedCount = 0;
        long completedBytes = 0L;
        for (TransferHistoryEntry e : allEntries) {
            if ("COMPLETED".equals(e.getStatus())) {
                completedCount++;
                completedBytes += e.getTotalBytes();
            }
        }
        binding.tvHistoryStats.setText(String.format(
                Locale.US,
                "Sessions: %d • Completed: %d • Verified Data: %s",
                allEntries.size(),
                completedCount,
                DeviceCapabilitySummary.formatBytes(completedBytes)));
        binding.btnClearHistory.setEnabled(!allEntries.isEmpty());
        applyFilter();
    }

    private void applyFilter() {
        List<TransferHistoryEntry> filtered = new ArrayList<>();
        for (TransferHistoryEntry e : allEntries) {
            boolean fOk;
            switch (filter) {
                case SENT: fOk = TransferHistoryEntry.DIR_SENT.equals(e.getDirection()); break;
                case RECEIVED: fOk = TransferHistoryEntry.DIR_RECEIVED.equals(e.getDirection()); break;
                case FAILED: fOk = !"COMPLETED".equals(e.getStatus()); break;
                case ALL:
                default: fOk = true; break;
            }
            boolean qOk = searchQuery.isEmpty()
                    || e.getPeerLabel().toLowerCase(Locale.US).contains(searchQuery)
                    || e.getFileNamesSummary().toLowerCase(Locale.US).contains(searchQuery)
                    || e.getSha256Hex().toLowerCase(Locale.US).contains(searchQuery);
            if (fOk && qOk) filtered.add(e);
        }
        adapter.submitList(filtered);
        binding.tvHistoryEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        binding.recyclerHistory.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void showEntryDetails(TransferHistoryEntry e) {
        String dateStr = new SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale.US).format(new Date(e.getTimestampMs()));
        new MaterialAlertDialogBuilder(this)
                .setTitle(e.getDirection() + " • " + e.getStatus())
                .setMessage("Peer: " + e.getPeerLabel()
                        + "\nTime: " + dateStr
                        + "\nItems: " + e.getItemCount() + " (" + DeviceCapabilitySummary.formatBytes(e.getTotalBytes()) + ")"
                        + "\nFiles: " + e.getFileNamesSummary()
                        + "\nDetails: " + e.getSummaryMessage()
                        + (e.getSha256Hex().isEmpty() ? "" : "\nSHA-256:\n" + e.getSha256Hex()))
                .setPositiveButton("OK", null)
                .show();
    }

    private void confirmClearHistory() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Clear Transfer History?")
                .setMessage("This removes local transfer logs. Received files on storage will not be deleted.")
                .setPositiveButton("Clear", (d, w) -> { store.clear(); loadHistory(); })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
