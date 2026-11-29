package com.usbapptransfer.core.usb;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.hardware.usb.UsbAccessory;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.os.Parcelable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class UsbConnectionManager {

    public static final String ACTION_USB_PERMISSION = "com.usbapptransfer.USB_PERMISSION";

    private static final int AOA_REQ_GET_PROTOCOL = 51;
    private static final int USB_CONTROL_TIMEOUT_MS = 1000;

    public interface UsbEventListener {
        void onUsbTopologyChanged(@NonNull String eventDescription);
        void onUsbPermissionResult(@NonNull String targetLabel, boolean granted);
    }

    private final Context appContext;
    @Nullable
    private final UsbManager usbManager;
    @Nullable
    private UsbEventListener listener;
    private boolean receiversRegistered = false;

    private final BroadcastReceiver systemUsbReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (action == null || listener == null) return;
            if (UsbManager.ACTION_USB_DEVICE_ATTACHED.equals(action)) {
                UsbDevice device = getParcelableExtraCompat(intent, UsbManager.EXTRA_DEVICE, UsbDevice.class);
                listener.onUsbTopologyChanged("Attached (Host): " + (device != null ? device.getDeviceName() : "USB Device"));
            } else if (UsbManager.ACTION_USB_DEVICE_DETACHED.equals(action)) {
                UsbDevice device = getParcelableExtraCompat(intent, UsbManager.EXTRA_DEVICE, UsbDevice.class);
                listener.onUsbTopologyChanged("Detached (Host): " + (device != null ? device.getDeviceName() : "USB Device"));
            } else if (UsbManager.ACTION_USB_ACCESSORY_ATTACHED.equals(action)) {
                UsbAccessory accessory = getParcelableExtraCompat(intent, UsbManager.EXTRA_ACCESSORY, UsbAccessory.class);
                listener.onUsbTopologyChanged("Attached (Accessory): " + (accessory != null && accessory.getModel() != null ? accessory.getModel() : "USB Accessory"));
            } else if (UsbManager.ACTION_USB_ACCESSORY_DETACHED.equals(action)) {
                UsbAccessory accessory = getParcelableExtraCompat(intent, UsbManager.EXTRA_ACCESSORY, UsbAccessory.class);
                listener.onUsbTopologyChanged("Detached (Accessory): " + (accessory != null && accessory.getModel() != null ? accessory.getModel() : "USB Accessory"));
            }
        }
    };

    private final BroadcastReceiver permissionReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (!ACTION_USB_PERMISSION.equals(intent.getAction()) || listener == null) return;
            boolean granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false);
            UsbDevice device = getParcelableExtraCompat(intent, UsbManager.EXTRA_DEVICE, UsbDevice.class);
            UsbAccessory accessory = getParcelableExtraCompat(intent, UsbManager.EXTRA_ACCESSORY, UsbAccessory.class);
            String label = "USB Target";
            if (device != null) {
                String product = device.getProductName();
                label = (product != null && !product.trim().isEmpty()) ? product.trim() : device.getDeviceName();
            } else if (accessory != null) {
                label = accessory.getModel() != null ? accessory.getModel() : "USB Accessory";
            }
            listener.onUsbPermissionResult(label, granted);
        }
    };

    public UsbConnectionManager(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.usbManager = (UsbManager) this.appContext.getSystemService(Context.USB_SERVICE);
    }

    public void startListening(@NonNull UsbEventListener eventListener) {
        this.listener = eventListener;
        if (receiversRegistered) return;
        IntentFilter systemFilter = new IntentFilter();
        systemFilter.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED);
        systemFilter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
        systemFilter.addAction(UsbManager.ACTION_USB_ACCESSORY_ATTACHED);
        systemFilter.addAction(UsbManager.ACTION_USB_ACCESSORY_DETACHED);
        ContextCompat.registerReceiver(appContext, systemUsbReceiver, systemFilter, ContextCompat.RECEIVER_EXPORTED);

        IntentFilter permFilter = new IntentFilter(ACTION_USB_PERMISSION);
        ContextCompat.registerReceiver(appContext, permissionReceiver, permFilter, ContextCompat.RECEIVER_NOT_EXPORTED);
        receiversRegistered = true;
    }

    public void stopListening() {
        this.listener = null;
        if (!receiversRegistered) return;
        try { appContext.unregisterReceiver(systemUsbReceiver); } catch (IllegalArgumentException ignored) {}
        try { appContext.unregisterReceiver(permissionReceiver); } catch (IllegalArgumentException ignored) {}
        receiversRegistered = false;
    }

    @NonNull
    public UsbRoleReport inspectRoleReport() {
        PackageManager pm = appContext.getPackageManager();
        boolean hostSupported = pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST);
        boolean accessorySupported = pm.hasSystemFeature(PackageManager.FEATURE_USB_ACCESSORY);
        int deviceCount = 0;
        int accessoryCount = 0;
        if (usbManager != null) {
            Map<String, UsbDevice> devices = usbManager.getDeviceList();
            if (devices != null) deviceCount = devices.size();
            UsbAccessory[] accessories = usbManager.getAccessoryList();
            if (accessories != null) accessoryCount = accessories.length;
        }
        return new UsbRoleReport(usbManager != null, hostSupported, accessorySupported, deviceCount, accessoryCount);
    }

    @NonNull
    public List<UsbDeviceInspection> inspectHostDevices() {
        List<UsbDeviceInspection> results = new ArrayList<>();
        if (usbManager == null) return results;
        Map<String, UsbDevice> deviceMap = usbManager.getDeviceList();
        if (deviceMap == null) return results;
        for (UsbDevice device : deviceMap.values()) {
            results.add(UsbDeviceInspection.from(device, usbManager.hasPermission(device)));
        }
        return results;
    }

    @NonNull
    public List<UsbAccessoryInspection> inspectAccessories() {
        List<UsbAccessoryInspection> results = new ArrayList<>();
        if (usbManager == null) return results;
        UsbAccessory[] accessories = usbManager.getAccessoryList();
        if (accessories == null) return results;
        for (UsbAccessory accessory : accessories) {
            results.add(UsbAccessoryInspection.from(accessory, usbManager.hasPermission(accessory)));
        }
        return results;
    }

    public boolean requestDevicePermission(@NonNull UsbDevice device) {
        if (usbManager == null) return false;
        usbManager.requestPermission(device, createPermissionPendingIntent());
        return true;
    }

    public boolean requestAccessoryPermission(@NonNull UsbAccessory accessory) {
        if (usbManager == null) return false;
        usbManager.requestPermission(accessory, createPermissionPendingIntent());
        return true;
    }

    private PendingIntent createPermissionPendingIntent() {
        Intent intent = new Intent(ACTION_USB_PERMISSION);
        intent.setPackage(appContext.getPackageName());
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            flags |= PendingIntent.FLAG_MUTABLE;
        }
        return PendingIntent.getBroadcast(appContext, 0, intent, flags);
    }

    @NonNull
    public UsbFeasibilityResult testDeviceFeasibility(@NonNull UsbDevice device) {
        if (usbManager == null) {
            return new UsbFeasibilityResult(UsbFeasibilityResult.Status.OPEN_FAILED, -1, "UsbManager Unavailable", "The Android USB system service is not available on this device.");
        }
        if (!usbManager.hasPermission(device)) {
            return new UsbFeasibilityResult(UsbFeasibilityResult.Status.PERMISSION_REQUIRED, -1, "USB Permission Required", "Tap 'Request Permission' first so Android grants UsbDeviceConnection access.");
        }

        UsbDeviceInspection inspection = UsbDeviceInspection.from(device, true);
        UsbDeviceConnection connection = null;
        try {
            connection = usbManager.openDevice(device);
            if (connection == null) {
                return new UsbFeasibilityResult(UsbFeasibilityResult.Status.OPEN_FAILED, -1, "Failed to Open UsbDeviceConnection", "usbManager.openDevice() returned null. The peer may have disconnected, changed USB mode, or OS policy blocked access.");
            }
            if (inspection.isCurrentlyInAoaMode() && inspection.hasAnyBulkPair()) {
                return new UsbFeasibilityResult(UsbFeasibilityResult.Status.AOA_ACTIVE_READY, 1, "Feasible: Active AOA Bulk Channel Detected", "Connected peer is already in Android Open Accessory mode (VID 0x18D1) with Bulk IN & OUT endpoints and an open UsbDeviceConnection.");
            }

            byte[] protoBuffer = new byte[2];
            int requestTypeInVendor = UsbConstants.USB_DIR_IN | UsbConstants.USB_TYPE_VENDOR;
            int read = connection.controlTransfer(requestTypeInVendor, AOA_REQ_GET_PROTOCOL, 0, 0, protoBuffer, protoBuffer.length, USB_CONTROL_TIMEOUT_MS);
            int aoaVersion = UsbFeasibilityResult.parseAoaProtocolVersion(protoBuffer, read);
            if (read >= 2 && aoaVersion >= 1) {
                return new UsbFeasibilityResult(UsbFeasibilityResult.Status.AOA_PROTOCOL_SUPPORTED, aoaVersion, String.format(Locale.US, "Feasible: Peer Supports AOA v%d", aoaVersion), String.format(Locale.US, "Opened UsbDeviceConnection successfully and peer responded to AOA GET_PROTOCOL (bRequest 51) with version %d. Phase 3 can initiate AOA accessory switching if the peer runs the companion app.", aoaVersion));
            }
            if (inspection.hasAnyBulkPair()) {
                return new UsbFeasibilityResult(UsbFeasibilityResult.Status.BULK_ENDPOINTS_WITHOUT_AOA, -1, "Partial: Bulk Endpoints Present, AOA Rejected (" + read + ")", "UsbDeviceConnection opened and Bulk IN/OUT endpoints exist (e.g., MTP/ADB/Mass Storage), but AOA GET_PROTOCOL returned " + read + ". Direct app-to-app AOA channel is NOT confirmed on this USB configuration.");
            }
            return new UsbFeasibilityResult(UsbFeasibilityResult.Status.UNSUPPORTED_OR_BLOCKED, -1, "Unsupported / No Compatible Transfer Channel", "UsbDeviceConnection opened, but AOA GET_PROTOCOL returned " + read + " and no Bulk IN/OUT endpoint pair was exposed. The peer may be in Charging-Only mode or is not an AOA-capable Android device.");
        } finally {
            if (connection != null) connection.close();
        }
    }

    @NonNull
    public UsbFeasibilityResult testAccessoryFeasibility(@NonNull UsbAccessory accessory) {
        if (usbManager == null) {
            return new UsbFeasibilityResult(UsbFeasibilityResult.Status.OPEN_FAILED, -1, "UsbManager Unavailable", "The Android USB system service is not available on this device.");
        }
        if (!usbManager.hasPermission(accessory)) {
            return new UsbFeasibilityResult(UsbFeasibilityResult.Status.PERMISSION_REQUIRED, -1, "Accessory Permission Required", "Grant USB Accessory permission first before opening ParcelFileDescriptor.");
        }
        ParcelFileDescriptor pfd = null;
        try {
            pfd = usbManager.openAccessory(accessory);
            if (pfd != null && pfd.getFileDescriptor() != null && pfd.getFileDescriptor().valid()) {
                return new UsbFeasibilityResult(UsbFeasibilityResult.Status.AOA_ACTIVE_READY, 1, "Feasible: UsbAccessory FileDescriptor Open", "Successfully opened and validated ParcelFileDescriptor via UsbManager.openAccessory(). Bidirectional wired streaming is supported.");
            }
            return new UsbFeasibilityResult(UsbFeasibilityResult.Status.OPEN_FAILED, -1, "Failed to Open UsbAccessory", "usbManager.openAccessory() returned null or an invalid file descriptor.");
        } finally {
            if (pfd != null) {
                try { pfd.close(); } catch (IOException ignored) {}
            }
        }
    }

    @SuppressWarnings("deprecation")
    @Nullable
    private static <T extends Parcelable> T getParcelableExtraCompat(@NonNull Intent intent, @NonNull String key, @NonNull Class<T> clazz) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return intent.getParcelableExtra(key, clazz);
        }
        Parcelable extra = intent.getParcelableExtra(key);
        return clazz.isInstance(extra) ? clazz.cast(extra) : null;
    }
}
