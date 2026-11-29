package com.usbapptransfer.core.engine;

public enum TransferState {
    IDLE,
    HANDSHAKING,
    AWAITING_ACCEPTANCE,
    TRANSFERRING,
    VERIFYING,
    COMPLETED,
    CANCELLED,
    FAILED
}
