package com.usbapptransfer.ui.usb;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.usbapptransfer.R;
import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.databinding.FragmentUsbOverviewBinding;

import java.util.List;

public class UsbOverviewFragment extends Fragment {

    private FragmentUsbOverviewBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentUsbOverviewBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.btnRunUsbCheck.setOnClickListener(v -> populateUsbCheck());
        populateUsbCheck();
    }

    private void populateUsbCheck() {
        DeviceCapabilitySummary summary = DeviceCapabilitySummary.inspect(requireContext());
        binding.tvUsbManagerStatus.setText(summary.isUsbManagerAvailable() ? getString(R.string.status_available) : getString(R.string.status_unavailable));
        binding.tvUsbHostFlag.setText(summary.isUsbHostSupported() ? getString(R.string.status_supported) : getString(R.string.status_not_reported));
        binding.tvUsbAccessoryFlag.setText(summary.isUsbAccessorySupported() ? getString(R.string.status_supported) : getString(R.string.status_not_reported));

        List<String> descriptions = summary.getAttachedUsbDescriptions();
        if (descriptions.isEmpty()) {
            binding.tvAttachedDevicesList.setText(R.string.usb_no_devices_attached);
        } else {
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < descriptions.size(); i++) {
                if (i > 0) {
                    builder.append("\n");
                }
                builder.append("• ").append(descriptions.get(i));
            }
            binding.tvAttachedDevicesList.setText(builder.toString());
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
