package com.usbapptransfer.ui.usb;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.usbapptransfer.R;
import com.usbapptransfer.core.diagnostics.DeviceDiagnosticsReport;
import com.usbapptransfer.core.diagnostics.ErrorReportLogger;
import com.usbapptransfer.core.usb.UsbAccessoryInspection;
import com.usbapptransfer.core.usb.UsbConnectionManager;
import com.usbapptransfer.core.usb.UsbDeviceInspection;
import com.usbapptransfer.core.usb.UsbFeasibilityResult;
import com.usbapptransfer.core.usb.UsbRoleReport;
import com.usbapptransfer.databinding.FragmentUsbDiagnosticsBinding;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class UsbDiagnosticsFragment extends Fragment
        implements UsbConnectionManager.UsbEventListener, UsbDeviceAdapter.DeviceActionListener {

    private FragmentUsbDiagnosticsBinding binding;
    private UsbConnectionManager usbConnectionManager;
    private ErrorReportLogger errorLogger;
    private UsbDeviceAdapter deviceAdapter;
    private final List<String> eventLogLines = new ArrayList<>();
    private final ExecutorService probeExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    @Nullable
    private UsbAccessoryInspection firstAccessoryForTest;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentUsbDiagnosticsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        usbConnectionManager = new UsbConnectionManager(requireContext());
        errorLogger = new ErrorReportLogger(new File(requireContext().getFilesDir(), "error_reports.dat"));
        deviceAdapter = new UsbDeviceAdapter(this);

        binding.recyclerUsbDevices.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerUsbDevices.setNestedScrollingEnabled(false);
        binding.recyclerUsbDevices.setAdapter(deviceAdapter);

        binding.btnRefreshDiagnostics.setOnClickListener(v -> {
            appendEventLog("Manual USB bus scan triggered.");
            refreshAllDiagnostics();
        });

        binding.btnTestAccessory.setOnClickListener(v -> {
            if (firstAccessoryForTest == null) return;
            if (!firstAccessoryForTest.isPermissionGranted()) {
                appendEventLog("Requesting USB Accessory permission…");
                usbConnectionManager.requestAccessoryPermission(firstAccessoryForTest.getRawAccessory());
            } else {
                runAccessoryFeasibility(firstAccessoryForTest);
            }
        });

        binding.btnCopyDiagnosticsReport.setOnClickListener(v -> copyReportToClipboard());
        binding.btnClearErrorLogs.setOnClickListener(v -> {
            errorLogger.clear();
            refreshErrorAndSpecs();
        });

        refreshAllDiagnostics();
    }

    @Override public void onStart() { super.onStart(); usbConnectionManager.startListening(this); refreshAllDiagnostics(); }
    @Override public void onStop() { usbConnectionManager.stopListening(); super.onStop(); }
    @Override public void onDestroyView() { super.onDestroyView(); binding = null; }
    @Override public void onDestroy() { probeExecutor.shutdownNow(); super.onDestroy(); }

    private void refreshAllDiagnostics() {
        if (binding == null) return;
        UsbRoleReport roleReport = usbConnectionManager.inspectRoleReport();
        binding.tvRoleSummaryTitle.setText(roleReport.getRoleTitle());
        binding.tvRoleSummaryDetail.setText(roleReport.getRoleDetail());
        binding.tvHostFeatureStatus.setText(roleReport.isUsbHostFeatureSupported() ? R.string.status_supported : R.string.status_not_reported);
        binding.tvAccessoryFeatureStatus.setText(roleReport.isUsbAccessoryFeatureSupported() ? R.string.status_supported : R.string.status_not_reported);

        List<UsbDeviceInspection> devices = usbConnectionManager.inspectHostDevices();
        deviceAdapter.submitList(devices);
        if (devices.isEmpty()) {
            binding.tvDevicesEmptyState.setVisibility(View.VISIBLE);
            binding.recyclerUsbDevices.setVisibility(View.GONE);
        } else {
            binding.tvDevicesEmptyState.setVisibility(View.GONE);
            binding.recyclerUsbDevices.setVisibility(View.VISIBLE);
        }

        List<UsbAccessoryInspection> accessories = usbConnectionManager.inspectAccessories();
        if (accessories.isEmpty()) {
            firstAccessoryForTest = null;
            binding.tvAccessoriesList.setText(R.string.diag_no_accessories);
            binding.btnTestAccessory.setVisibility(View.GONE);
        } else {
            firstAccessoryForTest = accessories.get(0);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < accessories.size(); i++) {
                if (i > 0) sb.append("\n");
                sb.append("• ").append(accessories.get(i).toDisplaySummary());
            }
            binding.tvAccessoriesList.setText(sb.toString());
            binding.btnTestAccessory.setVisibility(View.VISIBLE);
            binding.btnTestAccessory.setText(firstAccessoryForTest.isPermissionGranted() ? R.string.diag_btn_test_accessory : R.string.diag_btn_request_permission);
        }
        refreshErrorAndSpecs();
    }

    private void refreshErrorAndSpecs() {
        if (binding == null) return;
        binding.tvDeviceHardwareSpecs.setText(DeviceDiagnosticsReport.buildHardwareSpecsBlock(requireContext()));
        String errText = errorLogger.formatRecentSummary(8);
        binding.tvErrorReportLog.setText(errText.isEmpty() ? getString(R.string.diag_no_errors) : errText);
    }

    private void copyReportToClipboard() {
        String fullReport = DeviceDiagnosticsReport.buildFullClipboardReport(
                requireContext(),
                usbConnectionManager.inspectRoleReport(),
                usbConnectionManager.inspectHostDevices(),
                errorLogger.formatRecentSummary(15));
        ClipboardManager cm = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("USBAppTransferDiagnostics", fullReport));
            Toast.makeText(requireContext(), "Diagnostics report copied to clipboard", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onUsbTopologyChanged(@NonNull String eventDescription) {
        appendEventLog(eventDescription);
        refreshAllDiagnostics();
    }

    @Override
    public void onUsbPermissionResult(@NonNull String targetLabel, boolean granted) {
        if (!granted) errorLogger.log("USB", "Permission denied", targetLabel);
        appendEventLog("Permission " + (granted ? "GRANTED" : "DENIED") + " for " + targetLabel);
        refreshAllDiagnostics();
    }

    @Override
    public void onRequestPermission(@NonNull UsbDeviceInspection device) {
        appendEventLog("Requesting USB permission for " + device.getDisplayName() + "…");
        usbConnectionManager.requestDevicePermission(device.getRawDevice());
    }

    @Override
    public void onRunFeasibilityTest(@NonNull UsbDeviceInspection device) {
        if (binding == null) return;
        binding.tvFeasibilityStatus.setText(R.string.diag_feasibility_running);
        binding.tvFeasibilityStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.deep_blue_500));
        binding.tvFeasibilityDetail.setText(device.getDisplayName());
        probeExecutor.execute(() -> {
            UsbFeasibilityResult result = usbConnectionManager.testDeviceFeasibility(device.getRawDevice());
            if (!result.isFeasible()) errorLogger.log("USB", "Feasibility warning", result.getHeadline());
            mainHandler.post(() -> showFeasibilityResult(result));
        });
    }

    private void runAccessoryFeasibility(@NonNull UsbAccessoryInspection accessory) {
        if (binding == null) return;
        binding.tvFeasibilityStatus.setText(R.string.diag_feasibility_running);
        binding.tvFeasibilityStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.deep_blue_500));
        binding.tvFeasibilityDetail.setText(accessory.getModel());
        probeExecutor.execute(() -> {
            UsbFeasibilityResult result = usbConnectionManager.testAccessoryFeasibility(accessory.getRawAccessory());
            if (!result.isFeasible()) errorLogger.log("USB", "Accessory check failed", result.getHeadline());
            mainHandler.post(() -> showFeasibilityResult(result));
        });
    }

    private void showFeasibilityResult(@NonNull UsbFeasibilityResult result) {
        if (binding == null || !isAdded()) return;
        binding.tvFeasibilityStatus.setText(result.getHeadline());
        binding.tvFeasibilityDetail.setText(result.getDetail());
        int colorRes = result.isFeasible() ? R.color.status_emerald : R.color.status_amber;
        binding.tvFeasibilityStatus.setTextColor(ContextCompat.getColor(requireContext(), colorRes));
        appendEventLog("Feasibility: " + result.getHeadline());
        refreshErrorAndSpecs();
    }

    private void appendEventLog(@NonNull String message) {
        if (binding == null) return;
        String timestamp = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        eventLogLines.add(0, "[" + timestamp + "] " + message);
        while (eventLogLines.size() > 6) eventLogLines.remove(eventLogLines.size() - 1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < eventLogLines.size(); i++) {
            if (i > 0) sb.append("\n");
            sb.append(eventLogLines.get(i));
        }
        binding.tvConnectionEventLog.setText(sb.toString());
    }
}
