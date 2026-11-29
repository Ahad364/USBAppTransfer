package com.usbapptransfer.ui.transfer;

import android.content.Context;
import android.content.Intent;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.usbapptransfer.R;
import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.core.diagnostics.ErrorReportLogger;
import com.usbapptransfer.core.engine.TempFileStorageManager;
import com.usbapptransfer.core.engine.TransferEngineListener;
import com.usbapptransfer.core.engine.TransferItemDescriptor;
import com.usbapptransfer.core.engine.TransferProgress;
import com.usbapptransfer.core.engine.TransferReceiverEngine;
import com.usbapptransfer.core.engine.TransferSenderEngine;
import com.usbapptransfer.core.engine.TransferState;
import com.usbapptransfer.core.files.BrowsableFileItem;
import com.usbapptransfer.core.files.DuplicateDetector;
import com.usbapptransfer.core.files.FileBrowserRepository;
import com.usbapptransfer.core.files.FileCategory;
import com.usbapptransfer.core.files.StorageCheckHelper;
import com.usbapptransfer.core.history.TransferHistoryEntry;
import com.usbapptransfer.core.history.TransferHistoryStore;
import com.usbapptransfer.core.protocol.ProtocolConstants;
import com.usbapptransfer.core.protocol.TransferMetadataCodec;
import com.usbapptransfer.core.queue.TransferQueueItem;
import com.usbapptransfer.core.queue.TransferQueueManager;
import com.usbapptransfer.core.transport.AccessoryUsbTransport;
import com.usbapptransfer.core.transport.AoaHostHandshake;
import com.usbapptransfer.core.transport.HostBulkUsbTransport;
import com.usbapptransfer.core.transport.WiredTransport;
import com.usbapptransfer.core.usb.UsbAccessoryInspection;
import com.usbapptransfer.core.usb.UsbConnectionManager;
import com.usbapptransfer.core.usb.UsbDeviceInspection;
import com.usbapptransfer.databinding.FragmentTransferBinding;
import com.usbapptransfer.ui.apps.ApkInstallActivity;
import com.usbapptransfer.ui.apps.InstalledAppsActivity;
import com.usbapptransfer.ui.history.TransferHistoryActivity;
import com.usbapptransfer.ui.received.ReceivedFilesActivity;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class TransferFragment extends Fragment implements UsbConnectionManager.UsbEventListener {

    private FragmentTransferBinding binding;
    private UsbConnectionManager usbConnectionManager;
    private UsbManager usbManager;
    private TempFileStorageManager storageManager;
    private TransferHistoryStore historyStore;
    private ErrorReportLogger errorLogger;
    private TransferQueueAdapter queueAdapter;
    private File receivedDir;

    private final TransferQueueManager queueManager = TransferQueueManager.getInstance();
    private final ExecutorService transferExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Nullable private TransferSenderEngine activeSenderEngine;
    @Nullable private TransferReceiverEngine activeReceiverEngine;
    @Nullable private CountDownLatch pendingApprovalLatch;
    private final AtomicBoolean pendingApprovalAnswer = new AtomicBoolean(false);
    private String lastSessionShaHex = "";
    private String lastPeerLabel = "USB Peer";
    private boolean lastWasSender = false;

    private final ActivityResultLauncher<String[]> filePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                if (uris == null || uris.isEmpty()) return;
                addPickedUrisToQueue(uris);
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
        receivedDir = new File(destBase, "Received");
        storageManager = new TempFileStorageManager(stagingDir, receivedDir);
        storageManager.ensureDirectories();
        historyStore = new TransferHistoryStore(new File(requireContext().getFilesDir(), "transfer_history.dat"));
        errorLogger = new ErrorReportLogger(new File(requireContext().getFilesDir(), "error_reports.dat"));

        binding.tvReceivedDirPath.setText(receivedDir.getAbsolutePath());

        queueAdapter = new TransferQueueAdapter(item -> {
            queueManager.removeByKey(item.getKey());
            renderQueue();
            refreshUsbLinkStatus();
        });
        binding.recyclerQueue.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerQueue.setNestedScrollingEnabled(false);
        binding.recyclerQueue.setAdapter(queueAdapter);

        binding.btnScanLink.setOnClickListener(v -> refreshUsbLinkStatus());
        binding.btnSwitchAoa.setOnClickListener(v -> triggerAoaSwitch());
        binding.btnPickFiles.setOnClickListener(v -> filePickerLauncher.launch(new String[]{"*/*"}));
        binding.btnAddAppsToQueue.setOnClickListener(v -> startActivity(new Intent(requireContext(), InstalledAppsActivity.class)));
        binding.btnClearQueue.setOnClickListener(v -> { queueManager.clear(); renderQueue(); refreshUsbLinkStatus(); });
        binding.btnStartSend.setOnClickListener(v -> startSenderSession());
        binding.btnStartReceive.setOnClickListener(v -> startReceiverSession());
        binding.btnCancelTransfer.setOnClickListener(v -> cancelActiveTransfer());
        binding.btnRetryTransfer.setOnClickListener(v -> retryLastBatch());
        binding.btnAcceptOffer.setOnClickListener(v -> resolveIncomingOffer(true));
        binding.btnRejectOffer.setOnClickListener(v -> resolveIncomingOffer(false));
        binding.btnViewHistory.setOnClickListener(v -> startActivity(new Intent(requireContext(), TransferHistoryActivity.class)));
        binding.btnOpenReceivedFiles.setOnClickListener(v -> startActivity(new Intent(requireContext(), ReceivedFilesActivity.class)));
        binding.btnOpenApkInstallerFromComplete.setOnClickListener(v -> startActivity(new Intent(requireContext(), ApkInstallActivity.class)));

        renderQueue();
        refreshUsbLinkStatus();
    }

    @Override public void onStart() { super.onStart(); usbConnectionManager.startListening(this); renderQueue(); refreshUsbLinkStatus(); }
    @Override public void onStop() { usbConnectionManager.stopListening(); super.onStop(); }
    @Override public void onDestroyView() { super.onDestroyView(); binding = null; }
    @Override public void onDestroy() { cancelActiveTransfer(); transferExecutor.shutdownNow(); super.onDestroy(); }

    @Override
    public void onUsbTopologyChanged(@NonNull String eventDescription) {
        if (eventDescription.startsWith("Detached")) {
            errorLogger.log("USB", "USB peer detached", eventDescription);
            cancelActiveTransfer();
        }
        refreshUsbLinkStatus();
    }

    @Override public void onUsbPermissionResult(@NonNull String targetLabel, boolean granted) { refreshUsbLinkStatus(); }

    private void addPickedUrisToQueue(List<Uri> uris) {
        Context appCtx = requireContext().getApplicationContext();
        Set<String> recSigs = DuplicateDetector.indexDirectory(receivedDir);
        List<TransferQueueItem> candidates = new ArrayList<>();
        for (Uri u : uris) {
            BrowsableFileItem meta = FileBrowserRepository.fromPickedDocumentUri(appCtx, u);
            byte itemType = meta.getCategory() == FileCategory.APK ? ProtocolConstants.ITEM_TYPE_APK_BASE : ProtocolConstants.ITEM_TYPE_FILE;
            boolean dup = DuplicateDetector.isDuplicateNameAndSize(meta.getDisplayName(), meta.getSizeBytes(), recSigs);
            candidates.add(new TransferQueueItem(meta.getUriString(), itemType, meta.getDisplayName(), "", meta.getSizeBytes(), dup, () -> {
                InputStream is = appCtx.getContentResolver().openInputStream(u);
                if (is == null) throw new IOException("Cannot open URI");
                return is;
            }));
        }
        queueManager.addAllAvoidExactDuplicates(candidates);
        renderQueue();
        refreshUsbLinkStatus();
    }

    private void renderQueue() {
        if (binding == null) return;
        List<TransferQueueItem> items = queueManager.getItemsSnapshot();
        queueAdapter.submitList(items);
        if (items.isEmpty()) {
            binding.tvQueuedFilesSummary.setText(R.string.transfer_no_files_selected);
            binding.recyclerQueue.setVisibility(View.GONE);
            binding.btnClearQueue.setVisibility(View.GONE);
            binding.cardTransferStorageWarning.setVisibility(View.GONE);
        } else {
            long total = queueManager.getTotalBytes();
            binding.tvQueuedFilesSummary.setText(String.format(Locale.US, "%d item(s) queued • %s", items.size(), DeviceCapabilitySummary.formatBytes(total)));
            binding.recyclerQueue.setVisibility(View.VISIBLE);
            binding.btnClearQueue.setVisibility(View.VISIBLE);
            StorageCheckHelper.StorageEvaluation eval = StorageCheckHelper.evaluateBatchStorage(StorageCheckHelper.queryAvailableBytes(receivedDir), total);
            if (eval.level != StorageCheckHelper.Level.OK) {
                binding.cardTransferStorageWarning.setVisibility(View.VISIBLE);
                binding.tvTransferStorageWarning.setText(eval.message);
            } else {
                binding.cardTransferStorageWarning.setVisibility(View.GONE);
            }
        }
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
            lastPeerLabel = dev.getDisplayName();
            status.append("Host Mode Peer: ").append(dev.getDisplayName()).append("\n").append(dev.getFormattedIds())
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
            lastPeerLabel = acc.getModel();
            status.append("Accessory Mode Link: ").append(acc.toDisplaySummary());
            canSendOrReceive = acc.isPermissionGranted();
        } else {
            status.append("No USB peer or AOA accessory detected.\nConnect phones with a USB-C data cable and verify Diagnostics.");
        }
        binding.tvUsbLinkSummary.setText(status.toString());
        binding.btnSwitchAoa.setVisibility(canSwitchAoa ? View.VISIBLE : View.GONE);
        binding.btnStartSend.setEnabled(canSendOrReceive && queueManager.size() > 0);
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
            if (!outcome.success) errorLogger.log("USB", "AOA handshake failed", outcome.message);
            mainHandler.post(() -> {
                if (binding != null) { binding.tvTransferStatus.setText(outcome.message); refreshUsbLinkStatus(); }
            });
        });
    }

    @Nullable
    private WiredTransport openActiveTransport() throws IOException {
        if (usbManager == null) throw new IOException("UsbManager unavailable.");
        for (UsbDeviceInspection dev : usbConnectionManager.inspectHostDevices()) {
            if (dev.isCurrentlyInAoaMode() && dev.hasAnyBulkPair() && dev.isPermissionGranted()) return HostBulkUsbTransport.open(usbManager, dev.getRawDevice());
        }
        for (UsbAccessoryInspection acc : usbConnectionManager.inspectAccessories()) {
            if (acc.isPermissionGranted()) return AccessoryUsbTransport.open(usbManager, acc.getRawAccessory());
        }
        throw new IOException("No permitted AOA Host Bulk device or USB Accessory connected.");
    }

    private void retryLastBatch() {
        if (lastWasSender && queueManager.size() > 0) {
            startSenderSession();
        } else {
            startReceiverSession();
        }
    }

    private void startSenderSession() {
        List<TransferQueueItem> queueSnapshot = queueManager.getItemsSnapshot();
        if (queueSnapshot.isEmpty()) return;
        lastWasSender = true;
        List<TransferItemDescriptor> descriptors = queueManager.toDescriptors();
        StringBuilder namesCsv = new StringBuilder();
        for (int i = 0; i < queueSnapshot.size(); i++) {
            if (i > 0) namesCsv.append(", ");
            namesCsv.append(queueSnapshot.get(i).getFileName());
        }
        lastSessionShaHex = "";
        binding.cardTransferComplete.setVisibility(View.GONE);
        binding.btnRetryTransfer.setVisibility(View.GONE);
        setSessionRunningUi(true);
        transferExecutor.execute(() -> {
            final TransferProgress[] lastProgress = new TransferProgress[1];
            try {
                WiredTransport transport = openActiveTransport();
                activeSenderEngine = new TransferSenderEngine(transport, Build.MODEL);
                activeSenderEngine.sendBatch(descriptors, progress -> {
                    lastProgress[0] = progress;
                    mainHandler.post(() -> renderProgress(progress));
                });
                TransferProgress fin = lastProgress[0];
                if (fin != null) {
                    if (fin.getState() == TransferState.FAILED) {
                        errorLogger.log("TRANSFER", "Sender failed", fin.getMessage());
                    }
                    historyStore.addEntry(new TransferHistoryEntry(UUID.randomUUID().toString(), System.currentTimeMillis(), TransferHistoryEntry.DIR_SENT, lastPeerLabel, descriptors.size(), fin.getBatchTotalBytes(), fin.getState().name(), fin.getMessage(), namesCsv.toString(), lastSessionShaHex));
                }
            } catch (IOException e) {
                errorLogger.log("TRANSFER", "Sender transport error", e.getMessage());
                historyStore.addEntry(new TransferHistoryEntry(UUID.randomUUID().toString(), System.currentTimeMillis(), TransferHistoryEntry.DIR_SENT, lastPeerLabel, descriptors.size(), queueManager.getTotalBytes(), TransferState.FAILED.name(), e.getMessage(), namesCsv.toString(), ""));
                mainHandler.post(() -> showErrorCompleteState(e.getMessage()));
            } finally {
                activeSenderEngine = null;
            }
        });
    }

    private void startReceiverSession() {
        lastWasSender = false;
        lastSessionShaHex = "";
        binding.cardTransferComplete.setVisibility(View.GONE);
        binding.btnRetryTransfer.setVisibility(View.GONE);
        setSessionRunningUi(true);
        transferExecutor.execute(() -> {
            final TransferProgress[] lastProgress = new TransferProgress[1];
            final StringBuilder receivedNames = new StringBuilder();
            final String[] offerPeer = {lastPeerLabel};
            final int[] offerCount = {0};
            try {
                WiredTransport transport = openActiveTransport();
                activeReceiverEngine = new TransferReceiverEngine(transport, storageManager, Build.MODEL);
                activeReceiverEngine.receiveSession(new TransferEngineListener() {
                    @Override public void onProgressUpdated(TransferProgress progress) {
                        lastProgress[0] = progress;
                        mainHandler.post(() -> renderProgress(progress));
                    }
                    @Override public boolean onConfirmIncomingBatch(String peerLabel, TransferMetadataCodec.BatchOfferMessage offer) {
                        offerPeer[0] = peerLabel;
                        offerCount[0] = offer.items.size();
                        pendingApprovalAnswer.set(false);
                        pendingApprovalLatch = new CountDownLatch(1);
                        mainHandler.post(() -> showIncomingOfferCard(peerLabel, offer));
                        try { pendingApprovalLatch.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); return false; }
                        return pendingApprovalAnswer.get();
                    }
                    @Override public void onFileVerifiedAndSaved(int itemIndex, File savedFile, String sha256Hex) {
                        lastSessionShaHex = sha256Hex;
                        if (receivedNames.length() > 0) receivedNames.append(", ");
                        receivedNames.append(savedFile.getName());
                        mainHandler.post(() -> { if (binding != null) binding.tvLastVerifiedSha.setText("SHA-256: " + sha256Hex); });
                    }
                });
                TransferProgress fin = lastProgress[0];
                if (fin != null) {
                    if (fin.getState() == TransferState.FAILED) {
                        errorLogger.log("TRANSFER", "Receiver failed", fin.getMessage());
                    }
                    historyStore.addEntry(new TransferHistoryEntry(UUID.randomUUID().toString(), System.currentTimeMillis(), TransferHistoryEntry.DIR_RECEIVED, offerPeer[0], offerCount[0], fin.getBatchTotalBytes(), fin.getState().name(), fin.getMessage(), receivedNames.toString(), lastSessionShaHex));
                }
            } catch (IOException e) {
                errorLogger.log("TRANSFER", "Receiver transport error", e.getMessage());
                mainHandler.post(() -> showErrorCompleteState(e.getMessage()));
            } finally {
                activeReceiverEngine = null;
            }
        });
    }

    private void showErrorCompleteState(String errMsg) {
        if (binding == null || !isAdded()) return;
        binding.tvTransferStatus.setText("Error: " + errMsg);
        binding.tvTransferStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_amber));
        binding.cardTransferComplete.setVisibility(View.VISIBLE);
        binding.tvCompleteSummary.setText("FAILED: " + errMsg);
        binding.btnRetryTransfer.setVisibility(View.VISIBLE);
        setSessionRunningUi(false);
    }

    private void showIncomingOfferCard(String peerLabel, TransferMetadataCodec.BatchOfferMessage offer) {
        if (binding == null) return;
        Set<String> existing = DuplicateDetector.indexDirectory(receivedDir);
        int dupCount = 0;
        for (TransferMetadataCodec.OfferItemSummary item : offer.items) {
            if (DuplicateDetector.isDuplicateNameAndSize(item.name, item.sizeBytes, existing)) dupCount++;
        }
        StorageCheckHelper.StorageEvaluation storageEval = StorageCheckHelper.evaluateBatchStorage(StorageCheckHelper.queryAvailableBytes(receivedDir), offer.totalBytes);
        String extra = dupCount > 0 ? "\nDuplicate warning: " + dupCount + " file(s) already exist locally." : "";
        if (storageEval.level != StorageCheckHelper.Level.OK) extra += "\n" + storageEval.message;
        binding.cardIncomingOffer.setVisibility(View.VISIBLE);
        binding.tvIncomingOfferDetail.setText(String.format(Locale.US, "From: %s\nItems: %d file(s)\nTotal Size: %s%s", peerLabel, offer.items.size(), DeviceCapabilitySummary.formatBytes(offer.totalBytes), extra));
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
            binding.cardTransferComplete.setVisibility(View.VISIBLE);
            binding.tvCompleteSummary.setText(p.getState().name() + ": " + p.getMessage());
            binding.btnRetryTransfer.setVisibility(st == TransferState.COMPLETED ? View.GONE : View.VISIBLE);
        } else {
            binding.tvTransferStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
        }
    }

    private void setSessionRunningUi(boolean running) {
        if (binding == null) return;
        binding.btnCancelTransfer.setEnabled(running);
        binding.btnPickFiles.setEnabled(!running);
        binding.btnAddAppsToQueue.setEnabled(!running);
        binding.btnClearQueue.setEnabled(!running);
        if (running) {
            binding.btnStartSend.setEnabled(false);
            binding.btnStartReceive.setEnabled(false);
        } else {
            refreshUsbLinkStatus();
        }
    }
}
