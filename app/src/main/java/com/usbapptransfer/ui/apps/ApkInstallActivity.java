package com.usbapptransfer.ui.apps;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcelable;
import android.provider.Settings;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.usbapptransfer.R;
import com.usbapptransfer.core.apps.ApkInstallerHelper;
import com.usbapptransfer.core.apps.ApkPackageGroup;
import com.usbapptransfer.core.apps.SplitApkGrouper;
import com.usbapptransfer.core.diagnostics.ErrorReportLogger;
import com.usbapptransfer.databinding.ActivityApkInstallBinding;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ApkInstallActivity extends AppCompatActivity {

    private ActivityApkInstallBinding binding;
    private ApkInstallAdapter adapter;
    private File receivedDir;
    private ErrorReportLogger errorLogger;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean receiverRegistered = false;

    private final BroadcastReceiver installResultReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (!ApkInstallerHelper.ACTION_INSTALL_RESULT.equals(intent.getAction())) return;
            int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);

            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirmIntent = getParcelableExtraCompat(intent, Intent.EXTRA_INTENT, Intent.class);
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(confirmIntent);
                }
                return;
            }

            boolean ok = status == PackageInstaller.STATUS_SUCCESS;
            String detail = ApkInstallerHelper.describeStatus(status, msg);
            if (!ok) errorLogger.log("INSTALL", "PackageInstaller failed", detail);
            showInstallResult(ok ? "Installation Succeeded" : "Installation Result", detail, ok);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        binding = ActivityApkInstallBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootApkInstall, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        File base = getExternalFilesDir(null);
        if (base == null) base = getFilesDir();
        receivedDir = new File(base, "Received");
        errorLogger = new ErrorReportLogger(new File(getFilesDir(), "error_reports.dat"));

        adapter = new ApkInstallAdapter(this::startInstallSession);
        binding.recyclerApkGroups.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerApkGroups.setAdapter(adapter);

        binding.btnBackApkInstall.setOnClickListener(v -> finish());
        binding.btnRefreshApks.setOnClickListener(v -> reloadApkGroups());
        binding.btnGrantInstallPerm.setOnClickListener(v -> {
            Intent permIntent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()));
            startActivity(permIntent);
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!receiverRegistered) {
            ContextCompat.registerReceiver(this, installResultReceiver, new IntentFilter(ApkInstallerHelper.ACTION_INSTALL_RESULT), ContextCompat.RECEIVER_NOT_EXPORTED);
            receiverRegistered = true;
        }
        refreshPermissionBanner();
        reloadApkGroups();
    }

    @Override
    protected void onStop() {
        if (receiverRegistered) {
            try { unregisterReceiver(installResultReceiver); } catch (IllegalArgumentException ignored) {}
            receiverRegistered = false;
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private void refreshPermissionBanner() {
        boolean canInstall = ApkInstallerHelper.canRequestPackageInstalls(this);
        binding.cardInstallPermBanner.setVisibility(canInstall ? View.GONE : View.VISIBLE);
    }

    private void reloadApkGroups() {
        executor.execute(() -> {
            List<ApkPackageGroup> groups = SplitApkGrouper.inspectAndGroupReceivedApks(getApplicationContext(), receivedDir);
            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                adapter.submitList(groups);
                binding.tvApkEmptyState.setVisibility(groups.isEmpty() ? View.VISIBLE : View.GONE);
                binding.recyclerApkGroups.setVisibility(groups.isEmpty() ? View.GONE : View.VISIBLE);
            });
        });
    }

    private void startInstallSession(ApkPackageGroup group) {
        if (!ApkInstallerHelper.canRequestPackageInstalls(this)) {
            refreshPermissionBanner();
            showInstallResult("Permission Needed", getString(R.string.apk_install_perm_msg), false);
            return;
        }
        showInstallResult("Preparing PackageInstaller…", "Staging " + group.getApkFiles().size() + " APK file(s) for user confirmation.", true);
        executor.execute(() -> {
            try {
                ApkInstallerHelper.installApkGroup(getApplicationContext(), group);
            } catch (IOException | RuntimeException e) {
                errorLogger.log("INSTALL", "Session exception", e.getMessage());
                mainHandler.post(() -> showInstallResult("Session Failed", e.getMessage(), false));
            }
        });
    }

    private void showInstallResult(String title, String detail, boolean positive) {
        if (isFinishing() || isDestroyed()) return;
        binding.cardInstallResult.setVisibility(View.VISIBLE);
        binding.tvInstallResultTitle.setText(title);
        binding.tvInstallResultTitle.setTextColor(ContextCompat.getColor(this, positive ? R.color.status_emerald : R.color.status_amber));
        binding.tvInstallResultDetail.setText(detail != null ? detail : "");
    }

    @SuppressWarnings("deprecation")
    @Nullable
    private static <T extends Parcelable> T getParcelableExtraCompat(Intent intent, String key, Class<T> clazz) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return intent.getParcelableExtra(key, clazz);
        }
        Parcelable extra = intent.getParcelableExtra(key);
        return clazz.isInstance(extra) ? clazz.cast(extra) : null;
    }
}
