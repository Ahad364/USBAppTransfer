package com.usbapptransfer.core.diagnostics;

import android.content.Context;
import android.os.Build;

import com.usbapptransfer.BuildConfig;
import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.core.files.StorageCheckHelper;
import com.usbapptransfer.core.usb.UsbDeviceInspection;
import com.usbapptransfer.core.usb.UsbRoleReport;

import java.io.File;
import java.util.Arrays;
import java.util.List;

public final class DeviceDiagnosticsReport {

    private DeviceDiagnosticsReport() {}

    public static String buildHardwareSpecsBlock(Context context) {
        DeviceCapabilitySummary cap = DeviceCapabilitySummary.inspect(context);
        File base = context.getExternalFilesDir(null);
        if (base == null) base = context.getFilesDir();
        File receivedDir = new File(base, "Received");
        long receivedBytes = computeDirectoryBytes(receivedDir);
        long freeBytes = StorageCheckHelper.queryAvailableBytes(receivedDir);

        String abis = Build.SUPPORTED_ABIS != null ? Arrays.toString(Build.SUPPORTED_ABIS) : "[]";
        return "Model: " + cap.getDeviceModelLabel()
                + "\nOS: " + cap.getAndroidVersionLabel()
                + "\nSecurity Patch: " + Build.VERSION.SECURITY_PATCH
                + "\nSupported ABIs: " + abis
                + "\nBoard / Hardware: " + Build.BOARD + " / " + Build.HARDWARE
                + "\nInternal Free: " + DeviceCapabilitySummary.formatBytes(freeBytes) + " / " + DeviceCapabilitySummary.formatBytes(cap.getTotalStorageBytes())
                + "\nReceived Folder Usage: " + DeviceCapabilitySummary.formatBytes(receivedBytes)
                + "\nOffline Policy: " + (cap.hasZeroNetworkPermissions() ? "Verified (0 network perms)" : "Violation");
    }

    public static String buildFullClipboardReport(
            Context context,
            UsbRoleReport roleReport,
            List<UsbDeviceInspection> devices,
            String errorSummary) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== USB App Transfer Diagnostics ===\n");
        sb.append("App Version: ").append(BuildConfig.VERSION_NAME).append("\n\n");
        sb.append("[Device & Storage]\n").append(buildHardwareSpecsBlock(context)).append("\n\n");
        sb.append("[USB Subsystem]\n");
        sb.append("USB Host Feature: ").append(roleReport.isUsbHostFeatureSupported()).append("\n");
        sb.append("USB Accessory Feature: ").append(roleReport.isUsbAccessoryFeatureSupported()).append("\n");
        sb.append(roleReport.getRoleTitle()).append("\n").append(roleReport.getRoleDetail()).append("\n\n");
        sb.append("[Attached Host Devices: ").append(devices.size()).append("]\n");
        for (UsbDeviceInspection d : devices) {
            sb.append(d.getDisplayName()).append(" | ").append(d.getFormattedIds())
                    .append(" | Perm=").append(d.isPermissionGranted()).append("\n")
                    .append(d.getInterfacesBreakdown()).append("\n\n");
        }
        sb.append("[Recent Error Log]\n");
        sb.append((errorSummary == null || errorSummary.isEmpty()) ? "None" : errorSummary).append("\n");
        return sb.toString();
    }

    private static long computeDirectoryBytes(File dir) {
        if (dir == null || !dir.exists()) return 0L;
        File[] files = dir.listFiles();
        if (files == null) return 0L;
        long total = 0L;
        for (File f : files) {
            total += f.isDirectory() ? computeDirectoryBytes(f) : f.length();
        }
        return total;
    }
}
