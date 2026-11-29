package com.usbapptransfer.core.transport;

import com.usbapptransfer.core.protocol.ProtocolFrame;

import java.io.Closeable;
import java.io.IOException;

public final class FrameChannel implements Closeable {

    private final WiredTransport transport;
    private final Object writeLock = new Object();
    private final Object readLock = new Object();

    public FrameChannel(WiredTransport transport) {
        this.transport = transport;
    }

    public void sendFrame(ProtocolFrame frame) throws IOException {
        byte[] wire = frame.toWireBytes();
        synchronized (writeLock) {
            if (!transport.isOpen()) throw new IOException("Wired USB transport is closed.");
            transport.writeAll(wire, 0, wire.length);
        }
    }

    public ProtocolFrame readFrame() throws IOException {
        synchronized (readLock) {
            if (!transport.isOpen()) throw new IOException("Wired USB transport is closed.");
            return ProtocolFrame.readFromStream(transport.getInputStream());
        }
    }

    public boolean isOpen() { return transport.isOpen(); }
    public String getDescription() { return transport.getDescription(); }

    @Override
    public void close() throws IOException {
        transport.close();
    }
}
