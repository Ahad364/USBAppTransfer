package com.usbapptransfer;

import static org.junit.Assert.assertEquals;

import com.usbapptransfer.core.device.DeviceCapabilitySummary;

import org.junit.Test;

public class ByteFormatterTest {

    @Test
    public void formatBytes_negativeOrZero_returnsZeroBytes() {
        assertEquals("0 B", DeviceCapabilitySummary.formatBytes(-100L));
        assertEquals("0 B", DeviceCapabilitySummary.formatBytes(0L));
    }

    @Test
    public void formatBytes_smallBytes_formatsInBytes() {
        assertEquals("512 B", DeviceCapabilitySummary.formatBytes(512L));
    }

    @Test
    public void formatBytes_kilobytesAndMegabytes_formatsAccurately() {
        assertEquals("1.00 KB", DeviceCapabilitySummary.formatBytes(1024L));
        assertEquals("2.50 MB", DeviceCapabilitySummary.formatBytes(2L * 1024L * 1024L + 512L * 1024L));
    }

    @Test
    public void formatBytes_gigabytes_formatsAccurately() {
        assertEquals("1.00 GB", DeviceCapabilitySummary.formatBytes(1024L * 1024L * 1024L));
    }
}
