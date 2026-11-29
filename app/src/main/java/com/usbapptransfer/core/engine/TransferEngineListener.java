package com.usbapptransfer.core.engine;

import com.usbapptransfer.core.protocol.TransferMetadataCodec;

import java.io.File;

public interface TransferEngineListener {

    void onProgressUpdated(TransferProgress progress);

    default boolean onConfirmIncomingBatch(String peerLabel, TransferMetadataCodec.BatchOfferMessage offer) {
        return true;
    }

    default void onFileVerifiedAndSaved(int itemIndex, File savedFile, String sha256Hex) {
    }
}
