package com.usbapptransfer.ui.apps;

import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.usbapptransfer.R;
import com.usbapptransfer.core.apps.ApkExtractor;
import com.usbapptransfer.core.apps.InstalledAppInfo;
import com.usbapptransfer.core.apps.InstalledAppsRepository;
import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.core.queue.TransferQueueItem;
import com.usbapptransfer.core.queue.TransferQueueManager;
import com.usbapptransfer.databinding.ActivityAppDetailsBinding;
import com.usbapptransfer.ui.main.MainActivity;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppDetailsActivity extends AppCompatActivity {

    public static final String EXTRA_PACKAGE_NAME = "extra_package_name";

    private ActivityAppDetailsBinding binding;
    private InstalledAppInfo appInfo;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        binding = ActivityAppDetailsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootAppDetails, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        binding.btnBackAppDetails.setOnClickListener(v -> finish());

        String pkgName = getIntent().getStringExtra(EXTRA_PACKAGE_NAME);
        if (pkgName == null) {
            finish();
            return;
        }
        appInfo = InstalledAppsRepository.loadSingleApp(this, pkgName);
        if (appInfo == null) {
            Toast.makeText(this, "App APK is not readable.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        Drawable icon = InstalledAppsRepository.loadAppIcon(this, pkgName);
        if (icon != null) binding.ivDetailIcon.setImageDrawable(icon);
        binding.tvDetailAppName.setText(appInfo.getAppName());
        binding.tvDetailPackage.setText(appInfo.getPackageName());
        binding.tvDetailVersion.setText("Version: " + appInfo.getVersionName() + " (" + appInfo.getVersionCode() + ")");
        binding.tvDetailSdkInfo.setText("minSdk: " + appInfo.getMinSdkVersion() + " • targetSdk: " + appInfo.getTargetSdkVersion() + " • " + (appInfo.isSystemApp() ? "System App" : "User App"));
        binding.tvDetailTotalSize.setText("Total APK Payload: " + DeviceCapabilitySummary.formatBytes(appInfo.getTotalApkBytes()) + " (" + appInfo.getTotalApkFileCount() + " file(s))");
        binding.tvDetailBasePath.setText("Base APK:\n" + appInfo.getBaseApkPath());

        if (appInfo.hasSplits()) {
            StringBuilder sb = new StringBuilder("Split APKs (" + appInfo.getSplitApkPaths().size() + "):");
            for (String s : appInfo.getSplitApkPaths()) sb.append("\n• ").append(s);
            binding.tvDetailSplitsList.setText(sb.toString());
        } else {
            binding.tvDetailSplitsList.setText("No Split APKs (Standalone Base APK)");
        }

        binding.btnExtractLocal.setOnClickListener(v -> extractApksLocally());
        binding.btnQueueThisApp.setOnClickListener(v -> {
            List<TransferQueueItem> q = ApkExtractor.toQueueItems(appInfo);
            int added = TransferQueueManager.getInstance().addAllAvoidExactDuplicates(q);
            Toast.makeText(this, "Queued " + added + " APK file(s)", Toast.LENGTH_SHORT).show();
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra(MainActivity.EXTRA_OPEN_TAB, R.id.nav_transfer);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
            finish();
        });
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private void extractApksLocally() {
        binding.btnExtractLocal.setEnabled(false);
        File base = getExternalFilesDir(null);
        if (base == null) base = getFilesDir();
        File exportRoot = new File(base, "Received/ExtractedApps");
        executor.execute(() -> {
            try {
                List<File> exported = ApkExtractor.extractToLocalFolder(appInfo, exportRoot);
                mainHandler.post(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        binding.btnExtractLocal.setEnabled(true);
                        Toast.makeText(this, "Extracted " + exported.size() + " file(s) to " + exportRoot.getAbsolutePath(), Toast.LENGTH_LONG).show();
                    }
                });
            } catch (IOException e) {
                mainHandler.post(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        binding.btnExtractLocal.setEnabled(true);
                        Toast.makeText(this, "Extract failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }
}
