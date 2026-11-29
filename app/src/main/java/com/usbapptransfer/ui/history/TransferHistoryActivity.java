package com.usbapptransfer.ui.history;

import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.usbapptransfer.core.history.TransferHistoryEntry;
import com.usbapptransfer.core.history.TransferHistoryStore;
import com.usbapptransfer.databinding.ActivityTransferHistoryBinding;

import java.io.File;
import java.util.List;

public class TransferHistoryActivity extends AppCompatActivity {

    private ActivityTransferHistoryBinding binding;
    private TransferHistoryStore store;
    private TransferHistoryAdapter adapter;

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
        adapter = new TransferHistoryAdapter();
        binding.recyclerHistory.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerHistory.setAdapter(adapter);

        binding.btnBackHistory.setOnClickListener(v -> finish());
        binding.btnClearHistory.setOnClickListener(v -> confirmClearHistory());
        loadHistory();
    }

    private void loadHistory() {
        List<TransferHistoryEntry> entries = store.loadAll();
        adapter.submitList(entries);
        binding.tvHistoryEmpty.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
        binding.recyclerHistory.setVisibility(entries.isEmpty() ? View.GONE : View.VISIBLE);
        binding.btnClearHistory.setEnabled(!entries.isEmpty());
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
