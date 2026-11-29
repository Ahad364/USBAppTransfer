package com.usbapptransfer.ui.received;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.MimeTypeMap;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.core.protocol.Sha256Helper;
import com.usbapptransfer.databinding.ActivityReceivedFilesBinding;
import com.usbapptransfer.ui.apps.ApkInstallActivity;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ReceivedFilesActivity extends AppCompatActivity implements ReceivedFilesAdapter.FileActionListener {

    private ActivityReceivedFilesBinding binding;
    private ReceivedFilesAdapter adapter;
    private File receivedDir;
    private final ExecutorService hashExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        binding = ActivityReceivedFilesBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootReceived, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        File base = getExternalFilesDir(null);
        if (base == null) base = getFilesDir();
        receivedDir = new File(base, "Received");
        if (!receivedDir.exists()) receivedDir.mkdirs();
        binding.tvReceivedDirHeader.setText(receivedDir.getAbsolutePath());

        adapter = new ReceivedFilesAdapter(this);
        binding.recyclerReceived.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerReceived.setAdapter(adapter);

        binding.btnBackReceived.setOnClickListener(v -> finish());
        binding.btnRefreshReceived.setOnClickListener(v -> reloadFiles());
        binding.btnLaunchApkInstaller.setOnClickListener(v -> startActivity(new Intent(this, ApkInstallActivity.class)));
        reloadFiles();
    }

    @Override
    protected void onDestroy() {
        hashExecutor.shutdownNow();
        super.onDestroy();
    }

    private void reloadFiles() {
        File[] raw = receivedDir.listFiles();
        List<File> list = new ArrayList<>();
        if (raw != null) {
            for (File f : raw) if (f.isFile()) list.add(f);
            list.sort(Comparator.comparingLong(File::lastModified).reversed());
        }
        adapter.submitFiles(list);
        binding.tvReceivedEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        binding.recyclerReceived.setVisibility(list.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onOpenFile(File file) {
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
        String ext = MimeTypeMap.getFileExtensionFromUrl(file.getName());
        String mime = ext != null ? MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.toLowerCase(Locale.US)) : null;
        if (mime == null) mime = "*/*";
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, mime);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(intent, "Open " + file.getName()));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No installed viewer for " + file.getName(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onInspectFile(File file) {
        hashExecutor.execute(() -> {
            String sha = "Error";
            try (FileInputStream fis = new FileInputStream(file)) {
                sha = Sha256Helper.toHex(Sha256Helper.computeStreamSha256(fis));
            } catch (IOException ignored) {}
            final String finalSha = sha;
            mainHandler.post(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    new MaterialAlertDialogBuilder(this)
                            .setTitle(file.getName())
                            .setMessage("Size: " + DeviceCapabilitySummary.formatBytes(file.length())
                                    + "\nPath: " + file.getAbsolutePath()
                                    + "\nSHA-256:\n" + finalSha)
                            .setPositiveButton("OK", null)
                            .show();
                }
            });
        });
    }

    @Override
    public void onDeleteFile(File file) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete File?")
                .setMessage("Delete " + file.getName() + " from Received folder?")
                .setPositiveButton("Delete", (d, w) -> {
                    if (file.delete()) reloadFiles();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
