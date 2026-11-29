package com.usbapptransfer.ui.transfer;

import android.content.Context;
import android.database.Cursor;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.usbapptransfer.R;
import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.core.engine.TempFileStorageManager;
import com.usbapptransfer.core.engine.TransferEngineListener;
import com.usbapptransfer.core.engine.TransferItemDescriptor;
import com.usbapptransfer.core.engine.TransferProgress;
import com.usbapptransfer.core.engine.TransferReceiverEngine;
import com.usbapptransfer.core.engine.TransferSenderEngine;
import com.usbapptransfer.core.engine.TransferState;
import com.usbapptransfer.core.protocol.ProtocolConstants;
import com.usbapptransfer.core.protocol.TransferMetadataCodec;
import com.usbapptransfer.core.transport.AccessoryUsbTransport;
import com.usbapptransfer.core.transport.AoaHostHandshake;
import com.usbapptransfer.core.transport.HostBulkUsbTransport;
import com.usbapptransfer.core.transport.WiredTransport;
import com.usbapptransfer.core.usb.UsbAccessoryInspection;
import com.usbapptransfer.core.usb.UsbConnectionManager;
import com.usbapptransfer.core.usb.UsbDeviceInspection;
import com.usbapptransfer.databinding.FragmentTransferBinding;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class TransferFragment extends Fragment implements UsbConnectionManager.UsbEventListener {

    private FragmentTransferBinding binding;
    private UsbConnectionManager usbConnectionManager;
    private UsbManager usbManager;
    private TempFileStorageManager storageManager;

    private final List<TransferItemDescriptor> queuedItems = new ArrayList<>();
    private final ExecutorService transferExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Nullable private TransferSenderEngine activeSenderEngine;
    @Nullable private TransferReceiverEngine activeReceiverEngine;
    @Nullable private CountDownLatch pendingApprovalLatch;
    private final AtomicBoolean pendingApprovalAnswer = new AtomicBoolean(false);

    private final ActivityResultLauncher<String[]> filePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                if (uris == null || uris.isEmpty()) return;
                loadSelectedUris(uris);
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentTransferBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        usbConnectionManager = new UsbConnectionManager(requireContext());
        usbManager = (UsbManager) requireContext().getApplicationContext().getSystemService(Context.USB_SERVICE);

        File stagingDir = new File(requireContext().getCacheDir(), "usb_transfer_staging");
        File destBase = requireContext().getExternalFilesDir(null);
        if (destBase == null) destBase = requireContext().getFilesDir();
        File receivedDir = new File(destBase, "Received");
        storageManager = new TempFileStorageManager(stagingDir, receivedDir);
        storageManager.ensureDirectories();
        binding.tvReceivedDirPath.setText(receivedDir.getAbsolutePath());

        binding.btnScanLink.setOnClickListener(v -> refreshUsbLinkStatus());
        binding.btnSwitchAoa.setOnClickListener(v -> triggerAoaSwitch());
        binding.btnPickFiles.setOnClickListener(v -> filePickerLauncher.launch(new String[]{"*/*"}));
        binding.btnStartSend.setOnClickListener(v -> startSenderSession());
        binding.btnStartReceive.setOnClickListener(v -> startReceiverSession());
        binding.btnCancelTransfer.setOnClickListener(v -> cancelActiveTransfer());
        binding.btnAcceptOffer.setOnClickListener(v -> resolveIncomingOffer(true));
        binding.btnRejectOffer.setOnClickListener(v -> resolveIncomingOffer(false));

        refreshUsbLinkStatus();
        renderQueuedFiles();
    }

    @Override public void onStart() { super.onStart(); usbConnectionManager.startListening(this); refreshUsbLinkStatus(); }
    @Override public void onStop() { usbConnectionManager.stopListening(); super.onStop(); }
    @Override public void onDestroyView() { super.onDestroyView(); binding = null; }
    @Override public void onDestroy() { cancelActiveTransfer(); transferExecutor.shutdownNow(); super.onDestroy(); }

    @Override
    public void onUsbTopologyChanged(@NonNull String eventDescription) {
        if (eventDescription.startsWith("Detached")) cancelActiveTransfer();
        refreshUsbLinkStatus();
    }

    @Override
    public void onUsbPermissionResult(@NonNull String targetLabel, boolean granted) {
        refreshUsbLinkStatus();
    }

    private void refreshUsbLinkStatus() {
        if (binding == null) return;
        List<UsbDeviceInspection> hostDevices = usbConnectionManager.inspectHostDevices();
        List<UsbAccessoryInspection> accessories = usbConnectionManager.inspectAccessories();
        StringBuilder status = new StringBuilder();
        boolean canSwitchAoa = false;
        boolean canSendOrReceive = false;

        if (!hostDevices.isEmpty()) {
            UsbDeviceInspection dev = hostDevices.get(0);
            status.append("Host Mode Peer: ").append(dev.getDisplayName())
                    .append("\n").append(dev.getFormattedIds())
                    .append("\nPermission: ").append(dev.isPermissionGranted() ? "Granted" : "Required (tap Diagnostics)");
            if (dev.isCurrentlyInAoaMode() && dev.hasAnyBulkPair()) {
                status.append("\nChannel: AOA Bulk IN/OUT Ready");
                canSendOrReceive = dev.isPermissionGranted();
            } else {
                status.append("\nChannel: Standard USB — Tap 'Switch Peer to AOA Mode' to negotiate wired AOA channel.");
                canSwitchAoa = dev.isPermissionGranted();
            }
        } else if (!accessories.isEmpty()) {
            UsbAccessoryInspection acc = accessories.get(0);
            status.append("Accessory Mode Link: ").append(acc.toDisplaySummary());
            canSendOrReceive = acc.isPermissionGranted();
        } else {
            status.append("No USB peer or AOA accessory detected.\nConnect phones with a USB-C data cable and verify Diagnostics.");
        }

        binding.tvUsbLinkSummary.setText(status.toString());
        binding.btnSwitchAoa.setVisibility(canSwitchAoa ? View.VISIBLE : View.GONE);
        binding.btnStartSend.setEnabled(canSendOrReceive && !queuedItems.isEmpty());
        binding.btnStartReceive.setEnabled(canSendOrReceive);
    }

    private void triggerAoaSwitch() {
        if (usbManager == null) return;
        List<UsbDeviceInspection> devices = usbConnectionManager.inspectHostDevices();
        if (devices.isEmpty()) return;
        UsbDevice target = devices.get(0).getRawDevice();
        binding.tvTransferStatus.setText("Sending AOA handshake (bRequest 51/52/53)…");
        transferExecutor.execute(() -> {
            AoaHostHandshake.HandshakeOutcome outcome = AoaHostHandshake.switchPeerToAoa(usbManager, target);
            mainHandler.post(() -> {
                if (binding != null) {
                    binding.tvTransferStatus.setText(outcome.message);
                    refreshUsbLinkStatus();
                }
            });
        });
    }

    private void loadSelectedUris(List<Uri> uris) {
        queuedItems.clear();
        Context ctx = requireContext();
        for (Uri uri : uris) {
            String name = "file.bin";
            long size = 0L;
            try (Cursor cursor = ctx.getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    int sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE);
                    if (nameIdx >= 0) name = cursor.getString(nameIdx);
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx);
                }
            }
            final Uri capturedUri = uri;
            queuedItems.add(new TransferItemDescriptor(ProtocolConstants.ITEM_TYPE_FILE, name, "", size, () -> {
                InputStream is = ctx.getContentResolver().openInputStream(capturedUri);
                if (is == null) throw new IOException("Unable to open selected file URI");
                return is;
            }));
        }
        renderQueuedFiles();
        refreshUsbLinkStatus();
    }

    private void renderQueuedFiles() {
        if (binding == null) return;
        if (queuedItems.isEmpty()) {
            binding.tvQueuedFilesSummary.setText(R.string.transfer_no_files_selected);
            return;
        }
        long total = 0L;
        StringBuilder sb = new StringBuilder();
        for (TransferItemDescriptor item : queuedItems) {
            total += item.getSizeBytes();
            sb.append("• ").append(item.getFileName()).append(" (").append(DeviceCapabilitySummary.formatBytes(item.getSizeBytes())).append(")\n");
        }
        sb.append("Total: ").append(queuedItems.size()).append(" file(s), ").append(DeviceCapabilitySummary.formatBytes(total));
        binding.tvQueuedFilesSummary.setText(sb.toString());
    }

    @Nullable
    private WiredTransport openActiveTransport() throws IOException {
        if (usbManager == null) throw new IOException("UsbManager unavailable.");
        for (UsbDeviceInspection dev : usbConnectionManager.inspectHostDevices()) {
            if (dev.isCurrentlyInAoaMode() && dev.hasAnyBulkPair() && dev.isPermissionGranted()) {
                return HostBulkUsbTransport.open(usbManager, dev.getRawDevice());
            }
        }
        for (UsbAccessoryInspection acc : usbConnectionManager.inspectAccessories()) {
            if (acc.isPermissionGranted()) {
                return AccessoryUsbTransport.open(usbManager, acc.getRawAccessory());
            }
        }
        throw new IOException("No permitted AOA Host Bulk device or USB Accessory connected.");
    }

    private void startSenderSession() {
        if (queuedItems.isEmpty()) return;
        setSessionRunningUi(true);
        List<TransferItemDescriptor> snapshot = new ArrayList<>(queuedItems);
        transferExecutor.execute(() -> {
            try {
                WiredTransport transport = openActiveTransport();
                activeSenderEngine = new TransferSenderEngine(transport, Build.MODEL);
                activeSenderEngine.sendBatch(snapshot, progress -> mainHandler.post(() -> renderProgress(progress)));
            } catch (IOException e) {
                mainHandler.post(() -> {
                    if (binding != null) {
                        binding.tvTransferStatus.setText("Error: " + e.getMessage());
                        setSessionRunningUi(false);
                    }
                });
            } finally {
                activeSenderEngine = null;
            }
        });
    }

    private void startReceiverSession() {
        setSessionRunningUi(true);
        transferExecutor.execute(() -> {
            try {
                WiredTransport transport = openActiveTransport();
                activeReceiverEngine = new TransferReceiverEngine(transport, storageManager, Build.MODEL);
                activeReceiverEngine.receiveSession(new TransferEngineListener() {
                    @Override
                    public void onProgressUpdated(TransferProgress progress) {
                        mainHandler.post(() -> renderProgress(progress));
                    }
                    @Override
                    public boolean onConfirmIncomingBatch(String peerLabel, TransferMetadataCodec.BatchOfferMessage offer) {
                        pendingApprovalAnswer.set(false);
                        pendingApprovalLatch = new CountDownLatch(1);
                        mainHandler.post(() -> showIncomingOfferCard(peerLabel, offer));
                        try { pendingApprovalLatch.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); return false; }
                        return pendingApprovalAnswer.get();
                    }
                    @Override
                    public void onFileVerifiedAndSaved(int itemIndex, File savedFile, String sha256Hex) {
                        mainHandler.post(() -> { if (binding != null) binding.tvLastVerifiedSha.setText("SHA-256: " + sha256Hex); });
                    }
                });
            } catch (IOException e) {
                mainHandler.post(() -> {
                    if (binding != null) {
                        binding.tvTransferStatus.setText("Error: " + e.getMessage());
                        setSessionRunningUi(false);
                    }
                });
            } finally {
                activeReceiverEngine = null;
            }
        });
    }

    private void showIncomingOfferCard(String peerLabel, TransferMetadataCodec.BatchOfferMessage offer) {
        if (binding == null) return;
        binding.cardIncomingOffer.setVisibility(View.VISIBLE);
        binding.tvIncomingOfferDetail.setText(String.format(Locale.US, "From: %s\nItems: %d file(s)\nTotal Size: %s", peerLabel, offer.items.size(), DeviceCapabilitySummary.formatBytes(offer.totalBytes)));
    }

    private void resolveIncomingOffer(boolean accepted) {
        if (binding != null) binding.cardIncomingOffer.setVisibility(View.GONE);
        pendingApprovalAnswer.set(accepted);
        if (pendingApprovalLatch != null) pendingApprovalLatch.countDown();
    }

    private void cancelActiveTransfer() {
        resolveIncomingOffer(false);
        if (activeSenderEngine != null) activeSenderEngine.cancel();
        if (activeReceiverEngine != null) activeReceiverEngine.cancel();
    }

    private void renderProgress(TransferProgress p) {
        if (binding == null || !isAdded()) return;
        binding.progressTransfer.setProgress(p.getOverallPercent());
        binding.tvTransferStatus.setText(p.getMessage());
        binding.tvTransferMetrics.setText(String.format(Locale.US, "%d%% • %s / %s • %s/s", p.getOverallPercent(), DeviceCapabilitySummary.formatBytes(p.getBatchBytesTransferred()), DeviceCapabilitySummary.formatBytes(p.getBatchTotalBytes()), DeviceCapabilitySummary.formatBytes(p.getSpeedBytesPerSec())));
        TransferState st = p.getState();
        if (st == TransferState.COMPLETED || st == TransferState.CANCELLED || st == TransferState.FAILED) {
            setSessionRunningUi(false);
            int colorRes = st == TransferState.COMPLETED ? R.color.status_emerald : R.color.status_amber;
            binding.tvTransferStatus.setTextColor(ContextCompat.getColor(requireContext(), colorRes));
        } else {
            binding.tvTransferStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
        }
    }

    private void setSessionRunningUi(boolean running) {
        if (binding == null) return;
        binding.btnCancelTransfer.setEnabled(running);
        binding.btnPickFiles.setEnabled(!running);
        if (running) {
            binding.btnStartSend.setEnabled(false);
            binding.btnStartReceive.setEnabled(false);
        } else {
            refreshUsbLinkStatus();
        }
    }
}
