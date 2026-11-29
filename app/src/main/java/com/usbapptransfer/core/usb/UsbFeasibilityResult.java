package com.usbapptransfer.core.usb;

public final class UsbFeasibilityResult {

    public enum Status {
        PERMISSION_REQUIRED,
        OPEN_FAILED,
        AOA_ACTIVE_READY,
        AOA_PROTOCOL_SUPPORTED,
        BULK_ENDPOINTS_WITHOUT_AOA,
        UNSUPPORTED_OR_BLOCKED
    }

    private final Status status;
    private final int aoaProtocolVersion;
    private final String headline;
    private final String detail;

    public UsbFeasibilityResult(Status status, int aoaProtocolVersion, String headline, String detail) {
        this.status = status;
        this.aoaProtocolVersion = aoaProtocolVersion;
        this.headline = headline;
        this.detail = detail;
    }

    public static int parseAoaProtocolVersion(byte[] buffer, int bytesRead) {
        if (buffer == null || bytesRead < 2) {
            return -1;
        }
        return (buffer[0] & 0xFF) | ((buffer[1] & 0xFF) << 8);
    }

    public Status getStatus() { return status; }
    public int getAoaProtocolVersion() { return aoaProtocolVersion; }
    public String getHeadline() { return headline; }
    public String getDetail() { return detail; }

    public boolean isFeasible() {
        return status == Status.AOA_ACTIVE_READY || status == Status.AOA_PROTOCOL_SUPPORTED;
    }
}
