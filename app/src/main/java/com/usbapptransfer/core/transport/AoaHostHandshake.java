package com.usbapptransfer.core.transport;

import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;

import androidx.annotation.NonNull;

import com.usbapptransfer.core.protocol.ProtocolConstants;
import com.usbapptransfer.core.usb.UsbDeviceInspection;
import com.usbapptransfer.core.usb.UsbFeasibilityResult;

import java.nio.charset.StandardCharsets;

public final class AoaHostHandshake {

    private static final int REQ_GET_PROTOCOL = 51;
    private static final int REQ_SEND_STRING = 52;
    private static final int REQ_START_ACCESSORY = 53;
    private static final int TIMEOUT_MS = 1500;

    public static final class HandshakeOutcome {
        public final boolean success;
        public final boolean alreadyInAoaMode;
        public final String message;
        public HandshakeOutcome(boolean success, boolean alreadyInAoaMode, String message) {
            this.success = success;
            this.alreadyInAoaMode = alreadyInAoaMode;
            this.message = message;
        }
    }

    private AoaHostHandshake() {}

    @NonNull
    public static HandshakeOutcome switchPeerToAoa(@NonNull UsbManager usbManager, @NonNull UsbDevice device) {
        if (!usbManager.hasPermission(device)) {
            return new HandshakeOutcome(false, false, "USB permission required before switching peer to AOA mode.");
        }
        if (UsbDeviceInspection.isAoaModeVidPid(device.getVendorId(), device.getProductId())) {
            return new HandshakeOutcome(true, true, "Peer is already in AOA mode (VID 0x18D1).");
        }
        UsbDeviceConnection conn = usbManager.openDevice(device);
        if (conn == null) {
            return new HandshakeOutcome(false, false, "Failed to open UsbDeviceConnection for AOA handshake.");
        }
        try {
            byte[] protoBuf = new byte[2];
            int protoRead = conn.controlTransfer(UsbConstants.USB_DIR_IN | UsbConstants.USB_TYPE_VENDOR, REQ_GET_PROTOCOL, 0, 0, protoBuf, protoBuf.length, TIMEOUT_MS);
            int aoaVersion = UsbFeasibilityResult.parseAoaProtocolVersion(protoBuf, protoRead);
            if (protoRead < 2 || aoaVersion < 1) {
                return new HandshakeOutcome(false, false, "Peer rejected AOA GET_PROTOCOL (result=" + protoRead + "). Ensure peer is unlocked and allows USB data/AOA.");
            }
            int outVendor = UsbConstants.USB_DIR_OUT | UsbConstants.USB_TYPE_VENDOR;
            sendString(conn, outVendor, 0, ProtocolConstants.AOA_MANUFACTURER);
            sendString(conn, outVendor, 1, ProtocolConstants.AOA_MODEL);
            sendString(conn, outVendor, 2, ProtocolConstants.AOA_DESCRIPTION);
            sendString(conn, outVendor, 3, ProtocolConstants.AOA_VERSION);
            sendString(conn, outVendor, 4, ProtocolConstants.AOA_URI);
            sendString(conn, outVendor, 5, ProtocolConstants.AOA_SERIAL);
            int startRes = conn.controlTransfer(outVendor, REQ_START_ACCESSORY, 0, 0, null, 0, TIMEOUT_MS);
            if (startRes < 0) {
                return new HandshakeOutcome(false, false, "Peer failed on AOA START_ACCESSORY (bRequest 53, res=" + startRes + ").");
            }
            return new HandshakeOutcome(true, false, "AOA switch signal sent (v" + aoaVersion + "). Wait 1–2s for peer to re-enumerate as VID 0x18D1.");
        } finally {
            conn.close();
        }
    }

    private static void sendString(UsbDeviceConnection conn, int reqType, int index, String value) {
        byte[] bytes = (value + "\0").getBytes(StandardCharsets.UTF_8);
        conn.controlTransfer(reqType, REQ_SEND_STRING, 0, index, bytes, bytes.length, TIMEOUT_MS);
    }
}
