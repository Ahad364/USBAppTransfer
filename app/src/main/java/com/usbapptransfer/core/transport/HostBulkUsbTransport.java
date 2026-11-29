package com.usbapptransfer.core.transport;

import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;

import androidx.annotation.NonNull;

import com.usbapptransfer.core.protocol.ProtocolConstants;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Map;

public final class HostBulkUsbTransport implements WiredTransport {

    private static final int BULK_TIMEOUT_MS = 1000;
    private static final int MAX_IDLE_POLLS = 60;

    private final UsbManager usbManager;
    private final String deviceKey;
    private final UsbDeviceConnection connection;
    private final UsbInterface claimedInterface;
    private final UsbEndpoint inEndpoint;
    private final UsbEndpoint outEndpoint;
    private final InputStream inputStream;
    private volatile boolean open = true;

    private HostBulkUsbTransport(UsbManager usbManager, String deviceKey, UsbDeviceConnection connection, UsbInterface claimedInterface, UsbEndpoint inEndpoint, UsbEndpoint outEndpoint) {
        this.usbManager = usbManager;
        this.deviceKey = deviceKey;
        this.connection = connection;
        this.claimedInterface = claimedInterface;
        this.inEndpoint = inEndpoint;
        this.outEndpoint = outEndpoint;
        this.inputStream = new BulkInputStream();
    }

    @NonNull
    public static HostBulkUsbTransport open(@NonNull UsbManager usbManager, @NonNull UsbDevice device) throws IOException {
        if (!usbManager.hasPermission(device)) {
            throw new IOException("USB permission not granted for " + device.getDeviceName());
        }
        UsbInterface targetInterface = null;
        UsbEndpoint bulkIn = null;
        UsbEndpoint bulkOut = null;
        for (int i = 0; i < device.getInterfaceCount(); i++) {
            UsbInterface intf = device.getInterface(i);
            UsbEndpoint foundIn = null;
            UsbEndpoint foundOut = null;
            for (int e = 0; e < intf.getEndpointCount(); e++) {
                UsbEndpoint ep = intf.getEndpoint(e);
                if (ep.getType() == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                    if (ep.getDirection() == UsbConstants.USB_DIR_IN && foundIn == null) foundIn = ep;
                    else if (ep.getDirection() == UsbConstants.USB_DIR_OUT && foundOut == null) foundOut = ep;
                }
            }
            if (foundIn != null && foundOut != null) {
                targetInterface = intf;
                bulkIn = foundIn;
                bulkOut = foundOut;
                break;
            }
        }
        if (targetInterface == null || bulkIn == null || bulkOut == null) {
            throw new IOException("No Bulk IN/OUT USB interface pair available on " + device.getDeviceName());
        }
        UsbDeviceConnection conn = usbManager.openDevice(device);
        if (conn == null) throw new IOException("Unable to open UsbDeviceConnection for " + device.getDeviceName());
        if (!conn.claimInterface(targetInterface, true)) {
            conn.close();
            throw new IOException("Failed to claim USB interface #" + targetInterface.getId());
        }
        return new HostBulkUsbTransport(usbManager, device.getDeviceName(), conn, targetInterface, bulkIn, bulkOut);
    }

    private boolean isStillAttached() {
        Map<String, UsbDevice> devices = usbManager.getDeviceList();
        return devices != null && devices.containsKey(deviceKey);
    }

    @Override
    public void writeAll(byte[] data, int offset, int length) throws IOException {
        int remaining = length;
        int pos = offset;
        while (remaining > 0) {
            if (!open) throw new IOException("USB Host transport closed.");
            int chunkLen = Math.min(remaining, ProtocolConstants.USB_BULK_PACKET_LIMIT_BYTES);
            byte[] slice = (pos == 0 && chunkLen == data.length) ? data : Arrays.copyOfRange(data, pos, pos + chunkLen);
            int written = connection.bulkTransfer(outEndpoint, slice, chunkLen, BULK_TIMEOUT_MS * 3);
            if (written <= 0) {
                if (!isStillAttached()) {
                    close();
                    throw new IOException("USB peer disconnected during bulk write.");
                }
                throw new IOException("USB bulk write failed or timed out (result=" + written + ").");
            }
            pos += written;
            remaining -= written;
        }
    }

    @Override public InputStream getInputStream() { return inputStream; }
    @Override public boolean isOpen() { return open; }
    @Override public String getDescription() { return "USB Host Bulk (" + deviceKey + ")"; }

    @Override
    public void close() {
        if (!open) return;
        open = false;
        try { connection.releaseInterface(claimedInterface); } catch (Exception ignored) {}
        try { connection.close(); } catch (Exception ignored) {}
    }

    private final class BulkInputStream extends InputStream {
        private final byte[] rxBuffer = new byte[ProtocolConstants.USB_BULK_PACKET_LIMIT_BYTES];
        private int rxPos = 0;
        private int rxLen = 0;

        @Override
        public int read() throws IOException {
            byte[] single = new byte[1];
            int n = read(single, 0, 1);
            return n == -1 ? -1 : (single[0] & 0xFF);
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (len == 0) return 0;
            int idlePolls = 0;
            while (rxPos >= rxLen) {
                if (!open) return -1;
                int n = connection.bulkTransfer(inEndpoint, rxBuffer, rxBuffer.length, BULK_TIMEOUT_MS);
                if (n > 0) {
                    rxPos = 0;
                    rxLen = n;
                    break;
                }
                if (!isStillAttached()) {
                    close();
                    throw new IOException("USB peer disconnected.");
                }
                idlePolls++;
                if (idlePolls >= MAX_IDLE_POLLS) throw new IOException("Timed out waiting for USB peer response.");
            }
            int available = rxLen - rxPos;
            int toCopy = Math.min(len, available);
            System.arraycopy(rxBuffer, rxPos, b, off, toCopy);
            rxPos += toCopy;
            return toCopy;
        }
    }
}
