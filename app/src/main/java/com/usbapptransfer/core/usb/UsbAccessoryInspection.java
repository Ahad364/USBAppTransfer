package com.usbapptransfer.core.usb;

import android.hardware.usb.UsbAccessory;

import java.util.Locale;

public final class UsbAccessoryInspection {

    private final UsbAccessory rawAccessory;
    private final String manufacturer;
    private final String model;
    private final String description;
    private final String version;
    private final String serial;
    private final boolean permissionGranted;

    private UsbAccessoryInspection(UsbAccessory rawAccessory, String manufacturer, String model, String description, String version, String serial, boolean permissionGranted) {
        this.rawAccessory = rawAccessory;
        this.manufacturer = manufacturer;
        this.model = model;
        this.description = description;
        this.version = version;
        this.serial = serial;
        this.permissionGranted = permissionGranted;
    }

    public static UsbAccessoryInspection from(UsbAccessory accessory, boolean permissionGranted) {
        return new UsbAccessoryInspection(accessory, safe(accessory.getManufacturer(), "Unknown"), safe(accessory.getModel(), "Accessory"), safe(accessory.getDescription(), "No description"), safe(accessory.getVersion(), "N/A"), safe(accessory.getSerial(), "N/A"), permissionGranted);
    }

    private static String safe(String value, String fallback) {
        return (value != null && !value.trim().isEmpty()) ? value.trim() : fallback;
    }

    public UsbAccessory getRawAccessory() { return rawAccessory; }
    public String getManufacturer() { return manufacturer; }
    public String getModel() { return model; }
    public String getDescription() { return description; }
    public String getVersion() { return version; }
    public String getSerial() { return serial; }
    public boolean isPermissionGranted() { return permissionGranted; }

    public String toDisplaySummary() {
        return String.format(Locale.US, "%s %s (v%s) • Serial: %s • %s", manufacturer, model, version, serial, permissionGranted ? "Permission Granted" : "Permission Required");
    }
}
