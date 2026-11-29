package com.usbapptransfer.core.protocol;

public final class ProtocolConstants {

    public static final byte[] MAGIC = new byte[]{'U', 'A', 'T', '1'};
    public static final int PROTOCOL_VERSION = 1;

    public static final int DEFAULT_CHUNK_SIZE_BYTES = 32 * 1024;
    public static final int USB_BULK_PACKET_LIMIT_BYTES = 16 * 1024;
    public static final int MAX_FRAME_PAYLOAD_BYTES = 1024 * 1024;

    public static final byte FRAME_HELLO = 0x01;
    public static final byte FRAME_HELLO_ACK = 0x02;
    public static final byte FRAME_BATCH_OFFER = 0x03;
    public static final byte FRAME_BATCH_ACCEPT = 0x04;
    public static final byte FRAME_BATCH_REJECT = 0x05;
    public static final byte FRAME_FILE_HEADER = 0x06;
    public static final byte FRAME_FILE_CHUNK = 0x07;
    public static final byte FRAME_FILE_EOF = 0x08;
    public static final byte FRAME_FILE_ACK = 0x09;
    public static final byte FRAME_CANCEL = 0x0A;
    public static final byte FRAME_PING = 0x0B;
    public static final byte FRAME_PONG = 0x0C;
    public static final byte FRAME_BATCH_COMPLETE = 0x0D;
    public static final byte FRAME_ERROR = 0x0E;

    public static final byte ITEM_TYPE_FILE = 0x01;
    public static final byte ITEM_TYPE_APK_BASE = 0x02;
    public static final byte ITEM_TYPE_APK_SPLIT = 0x03;

    public static final byte ACK_OK_VERIFIED = 0x00;
    public static final byte ACK_ERR_SHA256_MISMATCH = 0x01;
    public static final byte ACK_ERR_IO = 0x02;
    public static final byte ACK_ERR_INSUFFICIENT_SPACE = 0x03;
    public static final byte ACK_ERR_CANCELLED = 0x04;

    public static final String AOA_MANUFACTURER = "USBAppTransfer";
    public static final String AOA_MODEL = "USBAppTransferPeer";
    public static final String AOA_DESCRIPTION = "Wired USB-C App and File Transfer";
    public static final String AOA_VERSION = "1.0";
    public static final String AOA_URI = "";
    public static final String AOA_SERIAL = "UAT-0001";

    private ProtocolConstants() {}
}
