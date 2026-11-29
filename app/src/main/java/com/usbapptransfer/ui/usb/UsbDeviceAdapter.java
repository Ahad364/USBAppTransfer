package com.usbapptransfer.ui.usb;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.usbapptransfer.R;
import com.usbapptransfer.core.usb.UsbDeviceInspection;
import com.usbapptransfer.databinding.ItemUsbDeviceBinding;

import java.util.ArrayList;
import java.util.List;

public class UsbDeviceAdapter extends RecyclerView.Adapter<UsbDeviceAdapter.DeviceViewHolder> {

    public interface DeviceActionListener {
        void onRequestPermission(@NonNull UsbDeviceInspection device);
        void onRunFeasibilityTest(@NonNull UsbDeviceInspection device);
    }

    private final List<UsbDeviceInspection> items = new ArrayList<>();
    private final DeviceActionListener actionListener;

    public UsbDeviceAdapter(@NonNull DeviceActionListener actionListener) {
        this.actionListener = actionListener;
    }

    public void submitList(@NonNull List<UsbDeviceInspection> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public DeviceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemUsbDeviceBinding binding = ItemUsbDeviceBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new DeviceViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull DeviceViewHolder holder, int position) {
        holder.bind(items.get(position), actionListener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class DeviceViewHolder extends RecyclerView.ViewHolder {

        private final ItemUsbDeviceBinding binding;

        DeviceViewHolder(ItemUsbDeviceBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(UsbDeviceInspection item, DeviceActionListener listener) {
            binding.tvDeviceTitle.setText(item.getDisplayName() + " (" + item.getManufacturerName() + ")");
            binding.tvDeviceIds.setText(item.getFormattedIds());
            binding.tvDeviceClass.setText(item.getFormattedClassInfo());
            binding.tvInterfacesDetail.setText(item.getInterfacesBreakdown());

            if (item.isPermissionGranted()) {
                binding.tvPermissionBadge.setText(R.string.diag_permission_granted);
                binding.tvPermissionBadge.setBackgroundResource(R.drawable.bg_badge_offline);
                binding.tvPermissionBadge.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.status_emerald));
                binding.btnRequestPermission.setVisibility(View.GONE);
                binding.btnRunFeasibilityTest.setEnabled(true);
            } else {
                binding.tvPermissionBadge.setText(R.string.diag_permission_needed);
                binding.tvPermissionBadge.setBackgroundResource(R.drawable.bg_badge_warning);
                binding.tvPermissionBadge.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.status_amber));
                binding.btnRequestPermission.setVisibility(View.VISIBLE);
                binding.btnRunFeasibilityTest.setEnabled(false);
            }

            binding.btnRequestPermission.setOnClickListener(v -> listener.onRequestPermission(item));
            binding.btnRunFeasibilityTest.setOnClickListener(v -> listener.onRunFeasibilityTest(item));
        }
    }
}
