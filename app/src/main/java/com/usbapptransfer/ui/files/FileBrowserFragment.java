package com.usbapptransfer.ui.files;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.usbapptransfer.R;
import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.core.files.BrowsableFileItem;
import com.usbapptransfer.core.files.DuplicateDetector;
import com.usbapptransfer.core.files.FileBrowserRepository;
import com.usbapptransfer.core.files.FileCategory;
import com.usbapptransfer.core.files.StorageCheckHelper;
import com.usbapptransfer.core.protocol.ProtocolConstants;
import com.usbapptransfer.core.queue.TransferQueueItem;
import com.usbapptransfer.core.queue.TransferQueueManager;
import com.usbapptransfer.databinding.FragmentFileBrowserBinding;
import com.usbapptransfer.ui.main.MainActivity;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FileBrowserFragment extends Fragment {

    private FragmentFileBrowserBinding binding;
    private FileBrowserAdapter adapter;
    private final List<BrowsableFileItem> allItems = new ArrayList<>();
    private FileCategory activeCategory = FileCategory.ALL;
    private String searchQuery = "";
    private final ExecutorService loaderExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Set<String> duplicateSigs = new HashSet<>();

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), res -> reloadLocalFiles());

    private final ActivityResultLauncher<String[]> safPickFilesLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                if (uris == null || uris.isEmpty()) return;
                Context ctx = requireContext();
                List<BrowsableFileItem> picked = new ArrayList<>();
                for (Uri u : uris) picked.add(FileBrowserRepository.fromPickedDocumentUri(ctx, u));
                mergeIntoList(picked);
            });

    private final ActivityResultLauncher<Uri> safPickFolderLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), treeUri -> {
                if (treeUri == null) return;
                try {
                    requireContext().getContentResolver().takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (SecurityException ignored) {}
                binding.progressLoadingFiles.setVisibility(View.VISIBLE);
                Context appCtx = requireContext().getApplicationContext();
                loaderExecutor.execute(() -> {
                    List<BrowsableFileItem> folderFiles = FileBrowserRepository.loadSafTreeChildren(appCtx, treeUri);
                    mainHandler.post(() -> {
                        if (binding != null) {
                            binding.progressLoadingFiles.setVisibility(View.GONE);
                            mergeIntoList(folderFiles);
                        }
                    });
                });
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentFileBrowserBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        adapter = new FileBrowserAdapter(this::updateSelectionFooter);
        binding.recyclerFiles.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerFiles.setAdapter(adapter);

        binding.btnGrantMediaPermission.setOnClickListener(v -> permissionLauncher.launch(FileBrowserRepository.getRequiredMediaPermissions()));
        binding.btnSafPickFiles.setOnClickListener(v -> safPickFilesLauncher.launch(new String[]{"*/*"}));
        binding.btnSafPickFolder.setOnClickListener(v -> safPickFolderLauncher.launch(null));
        binding.btnSelectAll.setOnClickListener(v -> adapter.selectAllVisible());
        binding.btnClearSelection.setOnClickListener(v -> adapter.clearSelection());
        binding.btnQueueSelected.setOnClickListener(v -> queueSelectedAndNavigate());

        binding.chipGroupCategories.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipPhotos) activeCategory = FileCategory.PHOTOS;
            else if (id == R.id.chipVideos) activeCategory = FileCategory.VIDEOS;
            else if (id == R.id.chipAudio) activeCategory = FileCategory.AUDIO;
            else if (id == R.id.chipDocs) activeCategory = FileCategory.DOCUMENTS;
            else if (id == R.id.chipPdf) activeCategory = FileCategory.PDF;
            else if (id == R.id.chipZip) activeCategory = FileCategory.ZIP;
            else if (id == R.id.chipApk) activeCategory = FileCategory.APK;
            else activeCategory = FileCategory.ALL;
            applyFilter();
        });

        binding.etSearchFiles.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { searchQuery = s != null ? s.toString().trim().toLowerCase(Locale.US) : ""; applyFilter(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        reloadLocalFiles();
    }

    @Override public void onDestroyView() { super.onDestroyView(); binding = null; }
    @Override public void onDestroy() { loaderExecutor.shutdownNow(); super.onDestroy(); }

    private void reloadLocalFiles() {
        if (binding == null) return;
        boolean hasPerm = FileBrowserRepository.hasAnyMediaPermission(requireContext());
        binding.cardPermissionBanner.setVisibility(hasPerm ? View.GONE : View.VISIBLE);
        binding.progressLoadingFiles.setVisibility(View.VISIBLE);
        Context appCtx = requireContext().getApplicationContext();
        loaderExecutor.execute(() -> {
            List<BrowsableFileItem> loaded = FileBrowserRepository.loadMediaStoreFiles(appCtx);
            File recDir = resolveReceivedDir(appCtx);
            Set<String> sigs = DuplicateDetector.indexDirectory(recDir);
            for (TransferQueueItem q : TransferQueueManager.getInstance().getItemsSnapshot()) {
                sigs.add(DuplicateDetector.signature(q.getFileName(), q.getSizeBytes()));
            }
            mainHandler.post(() -> {
                if (binding == null) return;
                binding.progressLoadingFiles.setVisibility(View.GONE);
                duplicateSigs = sigs;
                mergeIntoList(loaded);
            });
        });
    }

    private void mergeIntoList(List<BrowsableFileItem> incoming) {
        Set<String> seen = new HashSet<>();
        for (BrowsableFileItem existing : allItems) seen.add(existing.getUriString());
        for (BrowsableFileItem item : incoming) {
            if (!seen.contains(item.getUriString())) {
                allItems.add(item);
                seen.add(item.getUriString());
            }
        }
        applyFilter();
    }

    private void applyFilter() {
        if (binding == null) return;
        List<BrowsableFileItem> filtered = new ArrayList<>();
        for (BrowsableFileItem item : allItems) {
            boolean catMatch = activeCategory == FileCategory.ALL || item.getCategory() == activeCategory;
            boolean queryMatch = searchQuery.isEmpty() || item.getDisplayName().toLowerCase(Locale.US).contains(searchQuery);
            if (catMatch && queryMatch) filtered.add(item);
        }
        adapter.submitData(filtered, duplicateSigs);
        binding.tvEmptyFilesState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        binding.recyclerFiles.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void updateSelectionFooter(int count, long selectedBytes) {
        if (binding == null) return;
        binding.tvSelectionSummary.setText(String.format(Locale.US, "%d selected (%s)", count, DeviceCapabilitySummary.formatBytes(selectedBytes)));
        binding.btnQueueSelected.setText(getString(R.string.files_btn_queue_selected, count));
        binding.btnQueueSelected.setEnabled(count > 0);

        long freeBytes = StorageCheckHelper.queryAvailableBytes(resolveReceivedDir(requireContext()));
        StorageCheckHelper.StorageEvaluation eval = StorageCheckHelper.evaluateBatchStorage(freeBytes, selectedBytes);
        if (count > 0 && eval.level != StorageCheckHelper.Level.OK) {
            binding.cardStorageWarning.setVisibility(View.VISIBLE);
            binding.tvStorageWarning.setText(eval.message);
        } else {
            binding.cardStorageWarning.setVisibility(View.GONE);
        }
    }

    private void queueSelectedAndNavigate() {
        List<BrowsableFileItem> chosen = adapter.getSelectedItems(allItems);
        if (chosen.isEmpty()) return;
        Context appCtx = requireContext().getApplicationContext();
        List<TransferQueueItem> toQueue = new ArrayList<>();
        for (BrowsableFileItem item : chosen) {
            Uri uri = Uri.parse(item.getUriString());
            byte type = item.getCategory() == FileCategory.APK ? ProtocolConstants.ITEM_TYPE_APK_BASE : ProtocolConstants.ITEM_TYPE_FILE;
            boolean dup = DuplicateDetector.isDuplicateNameAndSize(item.getDisplayName(), item.getSizeBytes(), duplicateSigs);
            toQueue.add(new TransferQueueItem(item.getUriString(), type, item.getDisplayName(), "", item.getSizeBytes(), dup, () -> {
                InputStream is = appCtx.getContentResolver().openInputStream(uri);
                if (is == null) throw new IOException("Cannot open " + item.getDisplayName());
                return is;
            }));
        }
        int added = TransferQueueManager.getInstance().addAllAvoidExactDuplicates(toQueue);
        adapter.clearSelection();
        Toast.makeText(requireContext(), added + " item(s) added to bulk queue", Toast.LENGTH_SHORT).show();
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).navigateToTransferTab();
        }
    }

    private static File resolveReceivedDir(Context ctx) {
        File base = ctx.getExternalFilesDir(null);
        if (base == null) base = ctx.getFilesDir();
        return new File(base, "Received");
    }
}
