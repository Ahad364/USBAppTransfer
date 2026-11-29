package com.usbapptransfer.core.usb;

import android.hardware.usb.UsbDevice;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class UsbDeviceInspection {

    public static final int GOOGLE_VENDOR_ID = 0x18D1;
    public static final int AOA_PID_ACCESSORY = 0x2D00;
    public static final int AOA_PID_ACCESSORY_ADB = 0x2D01;
    public static final int AOA_PID_AUDIO = 0x2D02;
    public static final int AOA_PID_AUDIO_ADB = 0x2D03;
    public static final int AOA_PID_ACCESSORY_AUDIO = 0x2D04;
    public static final int AOA_PID_ACCESSORY_AUDIO_ADB = 0x2D05;

    private final UsbDevice rawDevice;
    private final String systemPath;
    private final String displayName;
    private final String manufacturerName;
    private final int vendorId;
    private final int productId;
    private final int deviceClass;
    private final int deviceSubclass;
    private final int deviceProtocol;
    private final boolean permissionGranted;
    private final List<UsbInterfaceInfo> interfaces;

    private UsbDeviceInspection(UsbDevice rawDevice, String systemPath, String displayName, String manufacturerName, int vendorId, int productId, int deviceClass, int deviceSubclass, int deviceProtocol, boolean permissionGranted, List<UsbInterfaceInfo> interfaces) {
        this.rawDevice = rawDevice;
        this.systemPath = systemPath;
        this.displayName = displayName;
        this.manufacturerName = manufacturerName;
        this.vendorId = vendorId;
        this.productId = productId;
        this.deviceClass = deviceClass;
        this.deviceSubclass = deviceSubclass;
        this.deviceProtocol = deviceProtocol;
        this.permissionGranted = permissionGranted;
        this.interfaces = Collections.unmodifiableList(interfaces);
    }

    public static UsbDeviceInspection from(UsbDevice device, boolean permissionGranted) {
        String product = device.getProductName();
        String mfg = device.getManufacturerName();
        String label = (product != null && !product.trim().isEmpty()) ? product.trim() : device.getDeviceName();

        List<UsbInterfaceInfo> interfaceInfos = new ArrayList<>();
        int count = device.getInterfaceCount();
        for (int i = 0; i < count; i++) {
            interfaceInfos.add(UsbInterfaceInfo.from(device.getInterface(i)));
        }

        return new UsbDeviceInspection(device, device.getDeviceName(), label, mfg != null ? mfg.trim() : "Unknown Manufacturer", device.getVendorId(), device.getProductId(), device.getDeviceClass(), device.getDeviceSubclass(), device.getDeviceProtocol(), permissionGranted, interfaceInfos);
    }

    public static boolean isAoaModeVidPid(int vendorId, int productId) {
        return vendorId == GOOGLE_VENDOR_ID && productId >= AOA_PID_ACCESSORY && productId <= AOA_PID_ACCESSORY_AUDIO_ADB;
    }

    public boolean isCurrentlyInAoaMode() {
        return isAoaModeVidPid(vendorId, productId);
    }

    public boolean hasAnyBulkPair() {
        for (UsbInterfaceInfo info : interfaces) {
            if (info.hasBulkInAndOutPair()) return true;
        }
        return false;
    }

    public UsbDevice getRawDevice() { return rawDevice; }
    public String getSystemPath() { return systemPath; }
    public String getDisplayName() { return displayName; }
    public String getManufacturerName() { return manufacturerName; }
    public int getVendorId() { return vendorId; }
    public int getProductId() { return productId; }
    public int getDeviceClass() { return deviceClass; }
    public int getDeviceSubclass() { return deviceSubclass; }
    public int getDeviceProtocol() { return deviceProtocol; }
    public boolean isPermissionGranted() { return permissionGranted; }
    public List<UsbInterfaceInfo> getInterfaces() { return interfaces; }

    public String getFormattedIds() {
        return String.format(Locale.US, "VID 0x%04X • PID 0x%04X • %s", vendorId, productId, systemPath);
    }

    public String getFormattedClassInfo() {
        return String.format(Locale.US, "Device Class: %s (0x%02X/0x%02X/0x%02X) • Interfaces: %d", UsbInterfaceInfo.formatUsbClass(deviceClass), deviceClass, deviceSubclass, deviceProtocol, interfaces.size());
    }

    public String getInterfacesBreakdown() {
        if (interfaces.isEmpty()) {
            return "No USB interfaces exposed by this device.";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < interfaces.size(); i++) {
            if (i > 0) sb.append("\n\n");
            sb.append(interfaces.get(i).toDisplaySummary());
        }
        return sb.toString();
    }
}
