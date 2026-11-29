package com.usbapptransfer.ui.files;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.core.files.BrowsableFileItem;
import com.usbapptransfer.core.files.DuplicateDetector;
import com.usbapptransfer.databinding.ItemBrowsableFileBinding;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class FileBrowserAdapter extends RecyclerView.Adapter<FileBrowserAdapter.FileViewHolder> {

    public interface SelectionChangedListener {
        void onSelectionChanged(int selectedCount, long selectedBytes);
    }

    private final List<BrowsableFileItem> items = new ArrayList<>();
    private final Set<String> selectedUris = new HashSet<>();
    private Set<String> existingSignatures = new HashSet<>();
    private final SelectionChangedListener selectionListener;

    public FileBrowserAdapter(@NonNull SelectionChangedListener listener) {
        this.selectionListener = listener;
    }

    public void submitData(List<BrowsableFileItem> newItems, Set<String> duplicateSigs) {
        items.clear();
        items.addAll(newItems);
        existingSignatures = duplicateSigs != null ? duplicateSigs : new HashSet<>();
        notifyDataSetChanged();
        notifySelectionCounts();
    }

    public void selectAllVisible() {
        for (BrowsableFileItem item : items) selectedUris.add(item.getUriString());
        notifyDataSetChanged();
        notifySelectionCounts();
    }

    public void clearSelection() {
        selectedUris.clear();
        notifyDataSetChanged();
        notifySelectionCounts();
    }

    public List<BrowsableFileItem> getSelectedItems(List<BrowsableFileItem> allKnownItems) {
        List<BrowsableFileItem> out = new ArrayList<>();
        for (BrowsableFileItem item : allKnownItems) {
            if (selectedUris.contains(item.getUriString())) out.add(item);
        }
        return out;
    }

    private void notifySelectionCounts() {
        long bytes = 0L;
        int count = 0;
        for (BrowsableFileItem item : items) {
            if (selectedUris.contains(item.getUriString())) {
                count++;
                bytes += item.getSizeBytes();
            }
        }
        selectionListener.onSelectionChanged(count, bytes);
    }

    @NonNull
    @Override
    public FileViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new FileViewHolder(ItemBrowsableFileBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull FileViewHolder holder, int position) {
        BrowsableFileItem item = items.get(position);
        boolean checked = selectedUris.contains(item.getUriString());
        boolean isDup = DuplicateDetector.isDuplicateNameAndSize(item.getDisplayName(), item.getSizeBytes(), existingSignatures);
        holder.bind(item, checked, isDup, () -> {
            if (selectedUris.contains(item.getUriString())) selectedUris.remove(item.getUriString());
            else selectedUris.add(item.getUriString());
            notifyItemChanged(holder.getBindingAdapterPosition());
            notifySelectionCounts();
        });
    }

    @Override
    public int getItemCount() { return items.size(); }

    static final class FileViewHolder extends RecyclerView.ViewHolder {
        private final ItemBrowsableFileBinding binding;

        FileViewHolder(ItemBrowsableFileBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(BrowsableFileItem item, boolean checked, boolean duplicate, Runnable onToggle) {
            binding.tvFileName.setText(item.getDisplayName());
            binding.tvFileMeta.setText(DeviceCapabilitySummary.formatBytes(item.getSizeBytes()) + " • " + item.getSourceLabel());
            binding.tvCategoryBadge.setText(item.getCategory().getShortLabel());
            binding.tvDuplicateBadge.setVisibility(duplicate ? View.VISIBLE : View.GONE);
            binding.checkboxSelect.setOnCheckedChangeListener(null);
            binding.checkboxSelect.setChecked(checked);
            binding.getRoot().setOnClickListener(v -> onToggle.run());
            binding.checkboxSelect.setOnClickListener(v -> onToggle.run());
        }
    }
}
