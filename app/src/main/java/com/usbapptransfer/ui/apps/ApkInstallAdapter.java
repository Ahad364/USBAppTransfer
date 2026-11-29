package com.usbapptransfer.ui.apps;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.usbapptransfer.R;
import com.usbapptransfer.core.apps.ApkPackageGroup;
import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.databinding.ItemApkGroupBinding;

import java.util.ArrayList;
import java.util.List;

public class ApkInstallAdapter extends RecyclerView.Adapter<ApkInstallAdapter.ApkVH> {

    public interface InstallClickListener {
        void onInstallClicked(ApkPackageGroup group);
    }

    private final List<ApkPackageGroup> items = new ArrayList<>();
    private final InstallClickListener listener;

    public ApkInstallAdapter(@NonNull InstallClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<ApkPackageGroup> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ApkVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ApkVH(ItemApkGroupBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ApkVH holder, int position) {
        holder.bind(items.get(position), listener);
    }

    @Override
    public int getItemCount() { return items.size(); }

    static final class ApkVH extends RecyclerView.ViewHolder {
        private final ItemApkGroupBinding binding;
        ApkVH(ItemApkGroupBinding binding) { super(binding.getRoot()); this.binding = binding; }

        void bind(ApkPackageGroup group, InstallClickListener listener) {
            binding.tvApkGroupTitle.setText(group.getDisplayTitle());
            binding.tvApkGroupPackage.setText(group.getPackageName() + " • v" + group.getVersionLabel());
            String kind = group.isSplitSet() ? ("Split APK (" + group.getApkFiles().size() + " files)") : "Standalone APK";
            binding.tvApkGroupMeta.setText(kind + " • " + DeviceCapabilitySummary.formatBytes(group.getTotalBytes()));
            binding.tvApkCompatStatus.setText(group.getCompatibilityMessage());
            int colorRes = group.isCompatibleWithDevice() ? R.color.status_emerald : R.color.status_amber;
            binding.tvApkCompatStatus.setTextColor(ContextCompat.getColor(itemView.getContext(), colorRes));
            binding.btnInstallApkGroup.setEnabled(group.isCompatibleWithDevice());
            binding.btnInstallApkGroup.setOnClickListener(v -> listener.onInstallClicked(group));
        }
    }
}
