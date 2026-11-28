package com.usbapptransfer.core.device;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.hardware.usb.UsbAccessory;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class DeviceCapabilitySummary {

    private final boolean usbHostSupported;
    private final boolean usbAccessorySupported;
    private final boolean usbManagerAvailable;
    private final int attachedUsbDevicesCount;
    private final int attachedAccessoriesCount;
    private final List<String> attachedUsbDescriptions;
    private final long availableStorageBytes;
    private final long totalStorageBytes;
    private final String deviceModelLabel;
    private final String androidVersionLabel;
    private final boolean zeroNetworkPermissions;

    private DeviceCapabilitySummary(
            boolean usbHostSupported,
            boolean usbAccessorySupported,
            boolean usbManagerAvailable,
            int attachedUsbDevicesCount,
            int attachedAccessoriesCount,
            List<String> attachedUsbDescriptions,
            long availableStorageBytes,
            long totalStorageBytes,
            String deviceModelLabel,
            String androidVersionLabel,
            boolean zeroNetworkPermissions) {
        this.usbHostSupported = usbHostSupported;
        this.usbAccessorySupported = usbAccessorySupported;
        this.usbManagerAvailable = usbManagerAvailable;
        this.attachedUsbDevicesCount = attachedUsbDevicesCount;
        this.attachedAccessoriesCount = attachedAccessoriesCount;
        this.attachedUsbDescriptions = attachedUsbDescriptions;
        this.availableStorageBytes = availableStorageBytes;
        this.totalStorageBytes = totalStorageBytes;
        this.deviceModelLabel = deviceModelLabel;
        this.androidVersionLabel = androidVersionLabel;
        this.zeroNetworkPermissions = zeroNetworkPermissions;
    }

    public static DeviceCapabilitySummary inspect(Context context) {
        PackageManager pm = context.getPackageManager();
        boolean hostSupported = pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST);
        boolean accessorySupported = pm.hasSystemFeature(PackageManager.FEATURE_USB_ACCESSORY);

        UsbManager usbManager = (UsbManager) context.getSystemService(Context.USB_SERVICE);
        boolean managerAvailable = usbManager != null;

        int deviceCount = 0;
        int accessoryCount = 0;
        List<String> descriptions = new ArrayList<>();

        if (usbManager != null) {
            Map<String, UsbDevice> deviceMap = usbManager.getDeviceList();
            if (deviceMap != null) {
                deviceCount = deviceMap.size();
                for (UsbDevice device : deviceMap.values()) {
                    String name = device.getProductName();
                    if (name == null || name.trim().isEmpty()) {
                        name = device.getDeviceName();
                    }
                    descriptions.add(String.format(
                            Locale.US,
                            "%s (VID: 0x%04X, PID: 0x%04X, Interfaces: %d)",
                            name,
                            device.getVendorId(),
                            device.getProductId(),
                            device.getInterfaceCount()));
                }
            }

            UsbAccessory[] accessories = usbManager.getAccessoryList();
            if (accessories != null) {
                accessoryCount = accessories.length;
                for (UsbAccessory accessory : accessories) {
                    String model = accessory.getModel() != null ? accessory.getModel() : "Accessory";
                    String mfg = accessory.getManufacturer() != null ? accessory.getManufacturer() : "Unknown";
                    descriptions.add(String.format(Locale.US, "%s - %s", mfg, model));
                }
            }
        }

        long availableBytes = 0L;
        long totalBytes = 0L;
        try {
            File dataDir = Environment.getDataDirectory();
            StatFs statFs = new StatFs(dataDir.getPath());
            availableBytes = statFs.getAvailableBytes();
            totalBytes = statFs.getTotalBytes();
        } catch (IllegalArgumentException ignored) {
        }

        String manufacturer = Build.MANUFACTURER != null ? Build.MANUFACTURER.trim() : "";
        String model = Build.MODEL != null ? Build.MODEL.trim() : "Android Device";
        String fullModel = manufacturer.isEmpty() || model.toLowerCase(Locale.US).startsWith(manufacturer.toLowerCase(Locale.US))
                ? model
                : manufacturer + " " + model;

        String androidVer = "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")";
        boolean noNetworkPerms = hasZeroWirelessOrNetworkPermissions(pm, context.getPackageName());

        return new DeviceCapabilitySummary(
                hostSupported,
                accessorySupported,
                managerAvailable,
                deviceCount,
                accessoryCount,
                descriptions,
                availableBytes,
                totalBytes,
                fullModel,
                androidVer,
                noNetworkPerms);
    }

    private static boolean hasZeroWirelessOrNetworkPermissions(PackageManager pm, String packageName) {
        try {
            PackageInfo info = pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS);
            String[] requested = info.requestedPermissions;
            if (requested == null) {
                return true;
            }
            for (String permission : requested) {
                if ("android.permission.INTERNET".equals(permission)
                        || "android.permission.ACCESS_WIFI_STATE".equals(permission)
                        || "android.permission.CHANGE_WIFI_STATE".equals(permission)
                        || "android.permission.ACCESS_NETWORK_STATE".equals(permission)
                        || "android.permission.BLUETOOTH".equals(permission)
                        || "android.permission.BLUETOOTH_ADMIN".equals(permission)
                        || "android.permission.BLUETOOTH_CONNECT".equals(permission)
                        || "android.permission.BLUETOOTH_SCAN".equals(permission)) {
                    return false;
                }
            }
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    public static String formatBytes(long bytes) {
        if (bytes < 0L) {
            return "0 B";
        }
        if (bytes < 1024L) {
            return bytes + " B";
        }
        double value = bytes;
        String[] units = {"B", "KB", "MB", "GB", "TB"};
        int unitIndex = 0;
        while (value >= 1024.0 && unitIndex < units.length - 1) {
            value /= 1024.0;
            unitIndex++;
        }
        return String.format(Locale.US, "%.2f %s", value, units[unitIndex]);
    }

    public boolean isUsbHostSupported() { return usbHostSupported; }
    public boolean isUsbAccessorySupported() { return usbAccessorySupported; }
    public boolean isUsbManagerAvailable() { return usbManagerAvailable; }
    public int getAttachedUsbDevicesCount() { return attachedUsbDevicesCount; }
    public int getAttachedAccessoriesCount() { return attachedAccessoriesCount; }
    public List<String> getAttachedUsbDescriptions() { return attachedUsbDescriptions; }
    public long getAvailableStorageBytes() { return availableStorageBytes; }
    public long getTotalStorageBytes() { return totalStorageBytes; }
    public String getDeviceModelLabel() { return deviceModelLabel; }
    public String getAndroidVersionLabel() { return androidVersionLabel; }
    public boolean hasZeroNetworkPermissions() { return zeroNetworkPermissions; }
}
