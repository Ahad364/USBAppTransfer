package com.usbapptransfer.ui.apps;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.usbapptransfer.R;
import com.usbapptransfer.core.apps.ApkExtractor;
import com.usbapptransfer.core.apps.InstalledAppInfo;
import com.usbapptransfer.core.apps.InstalledAppsRepository;
import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.core.queue.TransferQueueItem;
import com.usbapptransfer.core.queue.TransferQueueManager;
import com.usbapptransfer.databinding.ActivityInstalledAppsBinding;
import com.usbapptransfer.ui.main.MainActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class InstalledAppsActivity extends AppCompatActivity {

    private enum FilterMode { ALL, USER, SYSTEM, SPLIT }

    private ActivityInstalledAppsBinding binding;
    private InstalledAppsAdapter adapter;
    private final List<InstalledAppInfo> allApps = new ArrayList<>();
    private FilterMode filterMode = FilterMode.USER;
    private String searchQuery = "";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        binding = ActivityInstalledAppsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootInstalledApps, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        adapter = new InstalledAppsAdapter(new InstalledAppsAdapter.AppInteractionListener() {
            @Override
            public void onSelectionChanged(int selectedCount, long totalBytes) {
                binding.tvAppsSelectionSummary.setText(String.format(Locale.US, "%d app(s) selected (%s)", selectedCount, DeviceCapabilitySummary.formatBytes(totalBytes)));
                binding.btnQueueSelectedApps.setText(getString(R.string.apps_btn_queue, selectedCount));
                binding.btnQueueSelectedApps.setEnabled(selectedCount > 0);
            }

            @Override
            public void onOpenDetails(InstalledAppInfo app) {
                Intent i = new Intent(InstalledAppsActivity.this, AppDetailsActivity.class);
                i.putExtra(AppDetailsActivity.EXTRA_PACKAGE_NAME, app.getPackageName());
                startActivity(i);
            }
        });

        binding.recyclerInstalledApps.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerInstalledApps.setAdapter(adapter);
        binding.btnBackApps.setOnClickListener(v -> finish());
        binding.btnClearAppSelection.setOnClickListener(v -> adapter.clearSelection());
        binding.btnQueueSelectedApps.setOnClickListener(v -> queueSelectedAndGoToTransfer());

        binding.chipGroupAppFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipAppsAll) filterMode = FilterMode.ALL;
            else if (id == R.id.chipAppsSystem) filterMode = FilterMode.SYSTEM;
            else if (id == R.id.chipAppsSplit) filterMode = FilterMode.SPLIT;
            else filterMode = FilterMode.USER;
            applyFilter();
        });

        binding.etSearchApps.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { searchQuery = s != null ? s.toString().trim().toLowerCase(Locale.US) : ""; applyFilter(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        loadApps();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private void loadApps() {
        binding.progressLoadingApps.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            List<InstalledAppInfo> loaded = InstalledAppsRepository.loadAccessibleApps(getApplicationContext());
            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                binding.progressLoadingApps.setVisibility(View.GONE);
                allApps.clear();
                allApps.addAll(loaded);
                applyFilter();
            });
        });
    }

    private void applyFilter() {
        List<InstalledAppInfo> filtered = new ArrayList<>();
        for (InstalledAppInfo app : allApps) {
            boolean modeOk;
            switch (filterMode) {
                case USER: modeOk = !app.isSystemApp(); break;
                case SYSTEM: modeOk = app.isSystemApp(); break;
                case SPLIT: modeOk = app.hasSplits(); break;
                case ALL:
                default: modeOk = true; break;
            }
            boolean searchOk = searchQuery.isEmpty()
                    || app.getAppName().toLowerCase(Locale.US).contains(searchQuery)
                    || app.getPackageName().toLowerCase(Locale.US).contains(searchQuery);
            if (modeOk && searchOk) filtered.add(app);
        }
        adapter.submitList(filtered);
        binding.tvAppsEmptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        binding.recyclerInstalledApps.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void queueSelectedAndGoToTransfer() {
        List<InstalledAppInfo> chosen = adapter.getSelectedApps(allApps);
        if (chosen.isEmpty()) return;
        List<TransferQueueItem> toAdd = new ArrayList<>();
        for (InstalledAppInfo app : chosen) {
            toAdd.addAll(ApkExtractor.toQueueItems(app));
        }
        int added = TransferQueueManager.getInstance().addAllAvoidExactDuplicates(toAdd);
        Toast.makeText(this, "Added " + added + " APK file(s) from " + chosen.size() + " app(s) to queue", Toast.LENGTH_SHORT).show();
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra(MainActivity.EXTRA_OPEN_TAB, R.id.nav_transfer);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
        finish();
    }
}
