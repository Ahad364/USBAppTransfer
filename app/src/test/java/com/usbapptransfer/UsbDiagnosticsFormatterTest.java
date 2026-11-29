package com.usbapptransfer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.hardware.usb.UsbConstants;

import com.usbapptransfer.core.usb.UsbDeviceInspection;
import com.usbapptransfer.core.usb.UsbEndpointInfo;
import com.usbapptransfer.core.usb.UsbFeasibilityResult;
import com.usbapptransfer.core.usb.UsbInterfaceInfo;
import com.usbapptransfer.core.usb.UsbRoleReport;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class UsbDiagnosticsFormatterTest {

    @Test
    public void parseAoaProtocolVersion_parsesLittleEndianProperly() {
        assertEquals(1, UsbFeasibilityResult.parseAoaProtocolVersion(new byte[]{0x01, 0x00}, 2));
        assertEquals(2, UsbFeasibilityResult.parseAoaProtocolVersion(new byte[]{0x02, 0x00}, 2));
        assertEquals(-1, UsbFeasibilityResult.parseAoaProtocolVersion(new byte[]{0x01}, 1));
        assertEquals(-1, UsbFeasibilityResult.parseAoaProtocolVersion(null, 2));
    }

    @Test
    public void isAoaModeVidPid_detectsGoogleAoaRangeOnly() {
        assertTrue(UsbDeviceInspection.isAoaModeVidPid(0x18D1, 0x2D00));
        assertTrue(UsbDeviceInspection.isAoaModeVidPid(0x18D1, 0x2D01));
        assertTrue(UsbDeviceInspection.isAoaModeVidPid(0x18D1, 0x2D05));
        assertFalse(UsbDeviceInspection.isAoaModeVidPid(0x18D1, 0x4EE7));
        assertFalse(UsbDeviceInspection.isAoaModeVidPid(0x04E8, 0x2D00));
    }

    @Test
    public void usbInterfaceInfo_detectsBulkInAndOutPair() {
        UsbEndpointInfo epIn = new UsbEndpointInfo(0x81, 1, UsbConstants.USB_DIR_IN, UsbConstants.USB_ENDPOINT_XFER_BULK, 512, 0);
        UsbEndpointInfo epOut = new UsbEndpointInfo(0x02, 2, UsbConstants.USB_DIR_OUT, UsbConstants.USB_ENDPOINT_XFER_BULK, 512, 0);
        UsbEndpointInfo epInt = new UsbEndpointInfo(0x83, 3, UsbConstants.USB_DIR_IN, UsbConstants.USB_ENDPOINT_XFER_INT, 64, 10);

        UsbInterfaceInfo validPair = new UsbInterfaceInfo(0, 0, UsbConstants.USB_CLASS_VENDOR_SPEC, 0xFF, 0, "AOA", Arrays.asList(epIn, epOut));
        UsbInterfaceInfo onlyIn = new UsbInterfaceInfo(1, 0, UsbConstants.USB_CLASS_HID, 0, 0, "HID", Collections.singletonList(epInt));

        assertTrue(validPair.hasBulkInAndOutPair());
        assertFalse(onlyIn.hasBulkInAndOutPair());
    }

    @Test
    public void usbRoleReport_infersObservedRoleAccurately() {
        assertEquals(UsbRoleReport.ObservedRole.USB_SERVICE_UNAVAILABLE, UsbRoleReport.inferRole(false, 1, 0));
        assertEquals(UsbRoleReport.ObservedRole.HOST_ACTIVE, UsbRoleReport.inferRole(true, 1, 0));
        assertEquals(UsbRoleReport.ObservedRole.ACCESSORY_ACTIVE, UsbRoleReport.inferRole(true, 0, 1));
        assertEquals(UsbRoleReport.ObservedRole.IDLE_OR_UNENUMERATED, UsbRoleReport.inferRole(true, 0, 0));
    }
}
