package com.usbapptransfer.core.usb;

import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbEndpoint;

import java.util.Locale;

public final class UsbEndpointInfo {

    private final int address;
    private final int endpointNumber;
    private final int direction;
    private final int type;
    private final int maxPacketSize;
    private final int interval;

    public UsbEndpointInfo(int address, int endpointNumber, int direction, int type, int maxPacketSize, int interval) {
        this.address = address;
        this.endpointNumber = endpointNumber;
        this.direction = direction;
        this.type = type;
        this.maxPacketSize = maxPacketSize;
        this.interval = interval;
    }

    public static UsbEndpointInfo from(UsbEndpoint endpoint) {
        return new UsbEndpointInfo(
                endpoint.getAddress(),
                endpoint.getEndpointNumber(),
                endpoint.getDirection(),
                endpoint.getType(),
                endpoint.getMaxPacketSize(),
                endpoint.getInterval());
    }

    public int getAddress() { return address; }
    public int getEndpointNumber() { return endpointNumber; }
    public int getDirection() { return direction; }
    public int getType() { return type; }
    public int getMaxPacketSize() { return maxPacketSize; }
    public int getInterval() { return interval; }

    public boolean isBulkIn() {
        return type == UsbConstants.USB_ENDPOINT_XFER_BULK && direction == UsbConstants.USB_DIR_IN;
    }

    public boolean isBulkOut() {
        return type == UsbConstants.USB_ENDPOINT_XFER_BULK && direction == UsbConstants.USB_DIR_OUT;
    }

    public static String formatDirection(int direction) {
        return direction == UsbConstants.USB_DIR_IN ? "IN" : "OUT";
    }

    public static String formatType(int type) {
        switch (type) {
            case UsbConstants.USB_ENDPOINT_XFER_CONTROL: return "CONTROL";
            case UsbConstants.USB_ENDPOINT_XFER_ISOC: return "ISOCHRONOUS";
            case UsbConstants.USB_ENDPOINT_XFER_BULK: return "BULK";
            case UsbConstants.USB_ENDPOINT_XFER_INT: return "INTERRUPT";
            default: return "UNKNOWN(" + type + ")";
        }
    }

    public String toDisplayLine() {
        return String.format(Locale.US, "EP #%d (0x%02X) • %s %s • MaxPacket %d B", endpointNumber, address, formatType(type), formatDirection(direction), maxPacketSize);
    }
}
