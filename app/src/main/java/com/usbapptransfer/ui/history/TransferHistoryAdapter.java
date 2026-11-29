package com.usbapptransfer.ui.history;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.usbapptransfer.R;
import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.core.history.TransferHistoryEntry;
import com.usbapptransfer.databinding.ItemHistoryEntryBinding;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TransferHistoryAdapter extends RecyclerView.Adapter<TransferHistoryAdapter.HistoryVH> {

    public interface ItemClickListener {
        void onHistoryClicked(TransferHistoryEntry entry);
    }

    private final List<TransferHistoryEntry> items = new ArrayList<>();
    private final ItemClickListener clickListener;

    public TransferHistoryAdapter(@NonNull ItemClickListener clickListener) {
        this.clickListener = clickListener;
    }

    public void submitList(List<TransferHistoryEntry> entries) {
        items.clear();
        items.addAll(entries);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public HistoryVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new HistoryVH(ItemHistoryEntryBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull HistoryVH holder, int position) {
        holder.bind(items.get(position), clickListener);
    }

    @Override public int getItemCount() { return items.size(); }

    static final class HistoryVH extends RecyclerView.ViewHolder {
        private final ItemHistoryEntryBinding binding;
        HistoryVH(ItemHistoryEntryBinding binding) { super(binding.getRoot()); this.binding = binding; }

        void bind(TransferHistoryEntry e, ItemClickListener listener) {
            binding.tvHistoryDirection.setText(e.getDirection());
            binding.tvHistoryStatus.setText(e.getStatus());
            int statusColor = "COMPLETED".equals(e.getStatus()) ? R.color.status_emerald : R.color.status_amber;
            binding.tvHistoryStatus.setTextColor(ContextCompat.getColor(itemView.getContext(), statusColor));
            String dateStr = new SimpleDateFormat("dd MMM yyyy HH:mm", Locale.US).format(new Date(e.getTimestampMs()));
            binding.tvHistoryPeer.setText(e.getPeerLabel() + " • " + dateStr);
            binding.tvHistoryMeta.setText(e.getItemCount() + " item(s) • " + DeviceCapabilitySummary.formatBytes(e.getTotalBytes()));
            binding.tvHistoryFiles.setText(e.getFileNamesSummary().isEmpty() ? e.getSummaryMessage() : e.getFileNamesSummary());
            if (e.getSha256Hex().isEmpty()) {
                binding.tvHistorySha.setVisibility(View.GONE);
            } else {
                binding.tvHistorySha.setVisibility(View.VISIBLE);
                binding.tvHistorySha.setText("SHA-256: " + e.getSha256Hex());
            }
            binding.getRoot().setOnClickListener(v -> listener.onHistoryClicked(e));
        }
    }
}
