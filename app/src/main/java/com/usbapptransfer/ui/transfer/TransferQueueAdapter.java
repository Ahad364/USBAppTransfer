package com.usbapptransfer.ui.transfer;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.core.queue.TransferQueueItem;
import com.usbapptransfer.databinding.ItemQueueEntryBinding;

import java.util.ArrayList;
import java.util.List;

public class TransferQueueAdapter extends RecyclerView.Adapter<TransferQueueAdapter.QueueViewHolder> {

    public interface RemoveListener {
        void onRemoveItem(TransferQueueItem item);
    }

    private final List<TransferQueueItem> items = new ArrayList<>();
    private final RemoveListener removeListener;

    public TransferQueueAdapter(@NonNull RemoveListener removeListener) {
        this.removeListener = removeListener;
    }

    public void submitList(List<TransferQueueItem> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public QueueViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new QueueViewHolder(ItemQueueEntryBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull QueueViewHolder holder, int position) {
        TransferQueueItem item = items.get(position);
        holder.bind(item, removeListener);
    }

    @Override
    public int getItemCount() { return items.size(); }

    static final class QueueViewHolder extends RecyclerView.ViewHolder {
        private final ItemQueueEntryBinding binding;
        QueueViewHolder(ItemQueueEntryBinding binding) { super(binding.getRoot()); this.binding = binding; }

        void bind(TransferQueueItem item, RemoveListener listener) {
            binding.tvQueueFileName.setText(item.getFileName());
            binding.tvQueueFileMeta.setText(DeviceCapabilitySummary.formatBytes(item.getSizeBytes()));
            binding.tvQueueDuplicate.setVisibility(item.isDuplicateWarning() ? View.VISIBLE : View.GONE);
            binding.btnRemoveQueueItem.setOnClickListener(v -> listener.onRemoveItem(item));
        }
    }
}
