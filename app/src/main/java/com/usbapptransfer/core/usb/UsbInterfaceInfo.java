package com.usbapptransfer.core.usb;

import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbInterface;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class UsbInterfaceInfo {

    private final int id;
    private final int alternateSetting;
    private final int interfaceClass;
    private final int interfaceSubclass;
    private final int interfaceProtocol;
    private final String name;
    private final List<UsbEndpointInfo> endpoints;

    public UsbInterfaceInfo(int id, int alternateSetting, int interfaceClass, int interfaceSubclass, int interfaceProtocol, String name, List<UsbEndpointInfo> endpoints) {
        this.id = id;
        this.alternateSetting = alternateSetting;
        this.interfaceClass = interfaceClass;
        this.interfaceSubclass = interfaceSubclass;
        this.interfaceProtocol = interfaceProtocol;
        this.name = name;
        this.endpoints = Collections.unmodifiableList(new ArrayList<>(endpoints));
    }

    public static UsbInterfaceInfo from(UsbInterface usbInterface) {
        List<UsbEndpointInfo> endpointInfos = new ArrayList<>();
        int count = usbInterface.getEndpointCount();
        for (int i = 0; i < count; i++) {
            endpointInfos.add(UsbEndpointInfo.from(usbInterface.getEndpoint(i)));
        }
        return new UsbInterfaceInfo(usbInterface.getId(), usbInterface.getAlternateSetting(), usbInterface.getInterfaceClass(), usbInterface.getInterfaceSubclass(), usbInterface.getInterfaceProtocol(), usbInterface.getName(), endpointInfos);
    }

    public int getId() { return id; }
    public int getAlternateSetting() { return alternateSetting; }
    public int getInterfaceClass() { return interfaceClass; }
    public int getInterfaceSubclass() { return interfaceSubclass; }
    public int getInterfaceProtocol() { return interfaceProtocol; }
    public String getName() { return name; }
    public List<UsbEndpointInfo> getEndpoints() { return endpoints; }

    public boolean hasBulkInAndOutPair() {
        boolean hasIn = false;
        boolean hasOut = false;
        for (UsbEndpointInfo ep : endpoints) {
            if (ep.isBulkIn()) hasIn = true;
            else if (ep.isBulkOut()) hasOut = true;
        }
        return hasIn && hasOut;
    }

    public static String formatUsbClass(int usbClass) {
        switch (usbClass) {
            case UsbConstants.USB_CLASS_PER_INTERFACE: return "Per-Interface";
            case UsbConstants.USB_CLASS_AUDIO: return "Audio";
            case UsbConstants.USB_CLASS_COMM: return "Communications (CDC)";
            case UsbConstants.USB_CLASS_HID: return "HID";
            case UsbConstants.USB_CLASS_PHYSICA: return "Physical";
            case UsbConstants.USB_CLASS_STILL_IMAGE: return "Still Image (MTP/PTP)";
            case UsbConstants.USB_CLASS_PRINTER: return "Printer";
            case UsbConstants.USB_CLASS_MASS_STORAGE: return "Mass Storage";
            case UsbConstants.USB_CLASS_HUB: return "USB Hub";
            case UsbConstants.USB_CLASS_CDC_DATA: return "CDC Data";
            case UsbConstants.USB_CLASS_CSCID: return "Smart Card";
            case UsbConstants.USB_CLASS_CONTENT_SEC: return "Content Security";
            case UsbConstants.USB_CLASS_VIDEO: return "Video";
            case UsbConstants.USB_CLASS_WIRELESS_CONTROLLER: return "Wireless Controller";
            case UsbConstants.USB_CLASS_MISC: return "Misc (RNDIS/Composite)";
            case UsbConstants.USB_CLASS_APP_SPEC: return "Application Specific";
            case UsbConstants.USB_CLASS_VENDOR_SPEC: return "Vendor Specific";
            default: return "Class 0x" + Integer.toHexString(usbClass).toUpperCase(Locale.US);
        }
    }

    public String toDisplaySummary() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, "IF #%d (Alt %d): %s [0x%02X/0x%02X/0x%02X]", id, alternateSetting, formatUsbClass(interfaceClass), interfaceClass, interfaceSubclass, interfaceProtocol));
        if (name != null && !name.trim().isEmpty()) {
            sb.append(" — ").append(name.trim());
        }
        if (endpoints.isEmpty()) {
            sb.append("\n   • No non-zero endpoints");
        } else {
            for (UsbEndpointInfo ep : endpoints) {
                sb.append("\n   • ").append(ep.toDisplayLine());
            }
        }
        return sb.toString();
    }
}
