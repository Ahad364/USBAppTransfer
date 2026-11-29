package com.usbapptransfer.core.usb;

import java.util.Locale;

public final class UsbRoleReport {

    public enum ObservedRole {
        HOST_ACTIVE,
        ACCESSORY_ACTIVE,
        DUAL_ENUMERATED,
        IDLE_OR_UNENUMERATED,
        USB_SERVICE_UNAVAILABLE
    }

    private final boolean usbManagerAvailable;
    private final boolean usbHostFeatureSupported;
    private final boolean usbAccessoryFeatureSupported;
    private final int enumeratedHostDevicesCount;
    private final int enumeratedAccessoriesCount;
    private final ObservedRole observedRole;

    public UsbRoleReport(boolean usbManagerAvailable, boolean usbHostFeatureSupported, boolean usbAccessoryFeatureSupported, int enumeratedHostDevicesCount, int enumeratedAccessoriesCount) {
        this.usbManagerAvailable = usbManagerAvailable;
        this.usbHostFeatureSupported = usbHostFeatureSupported;
        this.usbAccessoryFeatureSupported = usbAccessoryFeatureSupported;
        this.enumeratedHostDevicesCount = enumeratedHostDevicesCount;
        this.enumeratedAccessoriesCount = enumeratedAccessoriesCount;
        this.observedRole = inferRole(usbManagerAvailable, enumeratedHostDevicesCount, enumeratedAccessoriesCount);
    }

    public static ObservedRole inferRole(boolean usbManagerAvailable, int hostDevicesCount, int accessoriesCount) {
        if (!usbManagerAvailable) return ObservedRole.USB_SERVICE_UNAVAILABLE;
        if (hostDevicesCount > 0 && accessoriesCount > 0) return ObservedRole.DUAL_ENUMERATED;
        if (hostDevicesCount > 0) return ObservedRole.HOST_ACTIVE;
        if (accessoriesCount > 0) return ObservedRole.ACCESSORY_ACTIVE;
        return ObservedRole.IDLE_OR_UNENUMERATED;
    }

    public boolean isUsbManagerAvailable() { return usbManagerAvailable; }
    public boolean isUsbHostFeatureSupported() { return usbHostFeatureSupported; }
    public boolean isUsbAccessoryFeatureSupported() { return usbAccessoryFeatureSupported; }
    public int getEnumeratedHostDevicesCount() { return enumeratedHostDevicesCount; }
    public int getEnumeratedAccessoriesCount() { return enumeratedAccessoriesCount; }
    public ObservedRole getObservedRole() { return observedRole; }

    public String getRoleTitle() {
        switch (observedRole) {
            case HOST_ACTIVE: return "Observed Role: USB Host (Active)";
            case ACCESSORY_ACTIVE: return "Observed Role: USB Accessory / Peripheral (Active)";
            case DUAL_ENUMERATED: return "Observed Role: Host + Accessory Both Enumerated";
            case USB_SERVICE_UNAVAILABLE: return "Observed Role: UsbManager Unavailable";
            case IDLE_OR_UNENUMERATED:
            default: return "Observed Role: Idle / No Enumerated USB Peer";
        }
    }

    public String getRoleDetail() {
        switch (observedRole) {
            case HOST_ACTIVE:
                return String.format(Locale.US, "This phone is acting as USB Host with %d enumerated device(s). Public APIs can inspect interfaces and probe AOA/Bulk support.", enumeratedHostDevicesCount);
            case ACCESSORY_ACTIVE:
                return String.format(Locale.US, "This phone is acting as an Android USB Accessory connected to %d external AOA Host(s).", enumeratedAccessoriesCount);
            case DUAL_ENUMERATED:
                return "Both Host devices and Accessory objects are present in UsbManager.";
            case USB_SERVICE_UNAVAILABLE:
                return "Context.USB_SERVICE returned null on this device.";
            case IDLE_OR_UNENUMERATED:
            default:
                return "No USB device or AOA accessory is currently enumerated. Note: When acting as a standard MTP/Charging peripheral to a PC or another Host phone, public Android APIs do not expose peripheral connection state.";
        }
    }
}
