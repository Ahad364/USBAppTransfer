package com.usbapptransfer.core.transport;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;

public interface WiredTransport extends Closeable {
    void writeAll(byte[] data, int offset, int length) throws IOException;
    InputStream getInputStream();
    boolean isOpen();
    String getDescription();
}
