package com.usbapptransfer.ui.apps;

import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.usbapptransfer.core.apps.InstalledAppInfo;
import com.usbapptransfer.core.apps.InstalledAppsRepository;
import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.databinding.ItemInstalledAppBinding;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class InstalledAppsAdapter extends RecyclerView.Adapter<InstalledAppsAdapter.AppVH> {

    public interface AppInteractionListener {
        void onSelectionChanged(int selectedCount, long totalBytes);
        void onOpenDetails(InstalledAppInfo app);
    }

    private final List<InstalledAppInfo> items = new ArrayList<>();
    private final Set<String> selectedPackages = new HashSet<>();
    private final AppInteractionListener listener;

    public InstalledAppsAdapter(@NonNull AppInteractionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<InstalledAppInfo> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
        notifySelectionCounts();
    }

    public void clearSelection() {
        selectedPackages.clear();
        notifyDataSetChanged();
        notifySelectionCounts();
    }

    public List<InstalledAppInfo> getSelectedApps(List<InstalledAppInfo> allApps) {
        List<InstalledAppInfo> out = new ArrayList<>();
        for (InstalledAppInfo a : allApps) {
            if (selectedPackages.contains(a.getPackageName())) out.add(a);
        }
        return out;
    }

    private void notifySelectionCounts() {
        int count = 0;
        long bytes = 0L;
        for (InstalledAppInfo a : items) {
            if (selectedPackages.contains(a.getPackageName())) {
                count++;
                bytes += a.getTotalApkBytes();
            }
        }
        listener.onSelectionChanged(count, bytes);
    }

    @NonNull
    @Override
    public AppVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new AppVH(ItemInstalledAppBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull AppVH holder, int position) {
        InstalledAppInfo app = items.get(position);
        boolean checked = selectedPackages.contains(app.getPackageName());
        holder.bind(app, checked, () -> {
            if (selectedPackages.contains(app.getPackageName())) selectedPackages.remove(app.getPackageName());
            else selectedPackages.add(app.getPackageName());
            notifyItemChanged(holder.getBindingAdapterPosition());
            notifySelectionCounts();
        }, () -> listener.onOpenDetails(app));
    }

    @Override
    public int getItemCount() { return items.size(); }

    static final class AppVH extends RecyclerView.ViewHolder {
        private final ItemInstalledAppBinding binding;
        AppVH(ItemInstalledAppBinding binding) { super(binding.getRoot()); this.binding = binding; }

        void bind(InstalledAppInfo app, boolean checked, Runnable onToggle, Runnable onDetails) {
            binding.tvAppName.setText(app.getAppName());
            binding.tvAppPackage.setText(app.getPackageName());
            binding.tvAppMeta.setText("v" + app.getVersionName() + " • " + DeviceCapabilitySummary.formatBytes(app.getTotalApkBytes()));
            binding.tvAppTypeBadge.setText(app.isSystemApp() ? "System" : "User");
            if (app.hasSplits()) {
                binding.tvAppSplitBadge.setVisibility(View.VISIBLE);
                binding.tvAppSplitBadge.setText("Split (" + app.getTotalApkFileCount() + ")");
            } else {
                binding.tvAppSplitBadge.setVisibility(View.GONE);
            }
            Drawable icon = InstalledAppsRepository.loadAppIcon(itemView.getContext(), app.getPackageName());
            if (icon != null) binding.ivAppIcon.setImageDrawable(icon);

            binding.checkboxApp.setOnCheckedChangeListener(null);
            binding.checkboxApp.setChecked(checked);
            binding.getRoot().setOnClickListener(v -> onToggle.run());
            binding.checkboxApp.setOnClickListener(v -> onToggle.run());
            binding.btnAppDetails.setOnClickListener(v -> onDetails.run());
        }
    }
}
