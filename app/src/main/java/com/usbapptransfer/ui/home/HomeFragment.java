package com.usbapptransfer.ui.home;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.usbapptransfer.R;
import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.core.prefs.ThemePrefs;
import com.usbapptransfer.databinding.FragmentHomeBinding;
import com.usbapptransfer.ui.apps.ApkInstallActivity;
import com.usbapptransfer.ui.apps.InstalledAppsActivity;
import com.usbapptransfer.ui.history.TransferHistoryActivity;
import com.usbapptransfer.ui.main.MainActivity;
import com.usbapptransfer.ui.received.ReceivedFilesActivity;

public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.btnToggleTheme.setOnClickListener(v -> toggleThemeMode());
        binding.btnRefreshStatus.setOnClickListener(v -> refreshDashboardData());
        binding.btnInspectUsb.setOnClickListener(v -> { if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).navigateToUsbTab(); });
        binding.btnOpenTransfer.setOnClickListener(v -> { if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).navigateToTransferTab(); });
        binding.btnOpenFileBrowser.setOnClickListener(v -> { if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).navigateToFilesTab(); });
        binding.btnOpenInstalledApps.setOnClickListener(v -> startActivity(new Intent(requireContext(), InstalledAppsActivity.class)));
        binding.btnOpenApkInstaller.setOnClickListener(v -> startActivity(new Intent(requireContext(), ApkInstallActivity.class)));
        binding.btnOpenHistory.setOnClickListener(v -> startActivity(new Intent(requireContext(), TransferHistoryActivity.class)));
        binding.btnOpenReceived.setOnClickListener(v -> startActivity(new Intent(requireContext(), ReceivedFilesActivity.class)));
        binding.cardSenderMode.setOnClickListener(v -> selectRole(ThemePrefs.ROLE_SENDER));
        binding.cardReceiverMode.setOnClickListener(v -> selectRole(ThemePrefs.ROLE_RECEIVER));
        refreshDashboardData();
        applyRoleSelectionUi(ThemePrefs.getSelectedRole(requireContext()));
    }

    private void toggleThemeMode() {
        int current = ThemePrefs.getSavedThemeMode(requireContext());
        ThemePrefs.saveThemeMode(requireContext(), (current == ThemePrefs.THEME_LIGHT) ? ThemePrefs.THEME_DARK : ThemePrefs.THEME_LIGHT);
    }

    private void selectRole(String role) {
        ThemePrefs.saveSelectedRole(requireContext(), role);
        applyRoleSelectionUi(role);
    }

    private void applyRoleSelectionUi(String role) {
        int selectedStroke = ContextCompat.getColor(requireContext(), R.color.accent_purple);
        int defaultStroke = ContextCompat.getColor(requireContext(), R.color.card_stroke);
        int activeStrokeWidth = getResources().getDimensionPixelSize(R.dimen.card_stroke_selected);
        int normalStrokeWidth = getResources().getDimensionPixelSize(R.dimen.card_stroke_normal);
        boolean isSender = ThemePrefs.ROLE_SENDER.equals(role);
        boolean isReceiver = ThemePrefs.ROLE_RECEIVER.equals(role);

        binding.cardSenderMode.setStrokeColor(ColorStateList.valueOf(isSender ? selectedStroke : defaultStroke));
        binding.cardSenderMode.setStrokeWidth(isSender ? activeStrokeWidth : normalStrokeWidth);
        binding.cardReceiverMode.setStrokeColor(ColorStateList.valueOf(isReceiver ? selectedStroke : defaultStroke));
        binding.cardReceiverMode.setStrokeWidth(isReceiver ? activeStrokeWidth : normalStrokeWidth);

        if (isSender) {
            binding.tvRoleStatusTitle.setText(R.string.role_sender_selected_title);
            binding.tvRoleStatusDetail.setText(R.string.role_sender_selected_detail);
            binding.btnOpenTransfer.setVisibility(View.VISIBLE);
        } else if (isReceiver) {
            binding.tvRoleStatusTitle.setText(R.string.role_receiver_selected_title);
            binding.tvRoleStatusDetail.setText(R.string.role_receiver_selected_detail);
            binding.btnOpenTransfer.setVisibility(View.VISIBLE);
        } else {
            binding.tvRoleStatusTitle.setText(R.string.role_none_selected_title);
            binding.tvRoleStatusDetail.setText(R.string.role_none_selected_detail);
            binding.btnOpenTransfer.setVisibility(View.GONE);
        }
    }

    private void refreshDashboardData() {
        DeviceCapabilitySummary summary = DeviceCapabilitySummary.inspect(requireContext());
        binding.tvDeviceModel.setText(summary.getDeviceModelLabel());
        binding.tvAndroidVersion.setText(summary.getAndroidVersionLabel());
        binding.tvUsbHostValue.setText(summary.isUsbHostSupported() ? getString(R.string.status_supported) : getString(R.string.status_not_reported));
        int totalConnected = summary.getAttachedUsbDevicesCount() + summary.getAttachedAccessoriesCount();
        binding.tvUsbAttachedCount.setText(getString(R.string.usb_connected_count_format, totalConnected));
        binding.tvStorageValue.setText(getString(R.string.storage_summary_format, DeviceCapabilitySummary.formatBytes(summary.getAvailableStorageBytes()), DeviceCapabilitySummary.formatBytes(summary.getTotalStorageBytes())));
        binding.tvOfflineSecurityStatus.setText(summary.hasZeroNetworkPermissions() ? getString(R.string.offline_verified_label) : getString(R.string.offline_check_failed));
    }

    @Override public void onDestroyView() { super.onDestroyView(); binding = null; }
}
