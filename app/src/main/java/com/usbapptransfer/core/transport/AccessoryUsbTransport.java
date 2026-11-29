package com.usbapptransfer.core.transport;

import android.hardware.usb.UsbAccessory;
import android.hardware.usb.UsbManager;
import android.os.ParcelFileDescriptor;

import androidx.annotation.NonNull;

import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

public final class AccessoryUsbTransport implements WiredTransport {

    private final ParcelFileDescriptor pfd;
    private final FileInputStream inputStream;
    private final FileOutputStream outputStream;
    private final String label;
    private volatile boolean open = true;

    private AccessoryUsbTransport(ParcelFileDescriptor pfd, String label) {
        this.pfd = pfd;
        FileDescriptor fd = pfd.getFileDescriptor();
        this.inputStream = new FileInputStream(fd);
        this.outputStream = new FileOutputStream(fd);
        this.label = label;
    }

    @NonNull
    public static AccessoryUsbTransport open(@NonNull UsbManager usbManager, @NonNull UsbAccessory accessory) throws IOException {
        if (!usbManager.hasPermission(accessory)) {
            throw new IOException("USB Accessory permission not granted.");
        }
        ParcelFileDescriptor pfd = usbManager.openAccessory(accessory);
        if (pfd == null || pfd.getFileDescriptor() == null || !pfd.getFileDescriptor().valid()) {
            throw new IOException("UsbManager.openAccessory() returned null or invalid descriptor.");
        }
        String model = accessory.getModel() != null ? accessory.getModel() : "AOA Accessory";
        return new AccessoryUsbTransport(pfd, model);
    }

    @Override
    public void writeAll(byte[] data, int offset, int length) throws IOException {
        if (!open) throw new IOException("USB Accessory transport closed.");
        outputStream.write(data, offset, length);
        outputStream.flush();
    }

    @Override public InputStream getInputStream() { return inputStream; }
    @Override public boolean isOpen() { return open; }
    @Override public String getDescription() { return "USB Accessory (" + label + ")"; }

    @Override
    public void close() {
        if (!open) return;
        open = false;
        try { inputStream.close(); } catch (IOException ignored) {}
        try { outputStream.close(); } catch (IOException ignored) {}
        try { pfd.close(); } catch (IOException ignored) {}
    }
}
