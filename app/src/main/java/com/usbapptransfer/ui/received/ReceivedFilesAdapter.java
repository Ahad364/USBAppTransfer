package com.usbapptransfer.ui.received;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.core.files.FileCategory;
import com.usbapptransfer.databinding.ItemReceivedFileBinding;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ReceivedFilesAdapter extends RecyclerView.Adapter<ReceivedFilesAdapter.ReceivedVH> {

    public interface FileActionListener {
        void onOpenFile(File file);
        void onInspectFile(File file);
        void onDeleteFile(File file);
    }

    private final List<File> files = new ArrayList<>();
    private final FileActionListener listener;

    public ReceivedFilesAdapter(@NonNull FileActionListener listener) {
        this.listener = listener;
    }

    public void submitFiles(List<File> list) {
        files.clear();
        files.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ReceivedVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ReceivedVH(ItemReceivedFileBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ReceivedVH holder, int position) {
        holder.bind(files.get(position), listener);
    }

    @Override public int getItemCount() { return files.size(); }

    static final class ReceivedVH extends RecyclerView.ViewHolder {
        private final ItemReceivedFileBinding binding;
        ReceivedVH(ItemReceivedFileBinding binding) { super(binding.getRoot()); this.binding = binding; }

        void bind(File file, FileActionListener listener) {
            FileCategory cat = FileCategory.classify(file.getName(), "");
            String dateStr = new SimpleDateFormat("dd MMM yyyy HH:mm", Locale.US).format(new Date(file.lastModified()));
            binding.tvReceivedFileName.setText(file.getName());
            binding.tvReceivedFileMeta.setText(cat.getShortLabel() + " • " + DeviceCapabilitySummary.formatBytes(file.length()) + " • " + dateStr);
            binding.btnOpenReceivedFile.setOnClickListener(v -> listener.onOpenFile(file));
            binding.btnInfoReceivedFile.setOnClickListener(v -> listener.onInspectFile(file));
            binding.btnDeleteReceivedFile.setOnClickListener(v -> listener.onDeleteFile(file));
        }
    }
}
