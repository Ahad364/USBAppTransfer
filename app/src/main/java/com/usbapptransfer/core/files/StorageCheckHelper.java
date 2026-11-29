package com.usbapptransfer.core.files;

import android.os.Environment;
import android.os.StatFs;

import com.usbapptransfer.core.device.DeviceCapabilitySummary;

import java.io.File;
import java.util.Locale;

public final class StorageCheckHelper {

    public static final long LOW_REMAINING_THRESHOLD_BYTES = 250L * 1024L * 1024L;

    public enum Level {
        OK,
        LOW_SPACE_WARNING,
        INSUFFICIENT_SPACE
    }

    public static final class StorageEvaluation {
        public final Level level;
        public final long availableBytes;
        public final long requiredBytes;
        public final String message;

        public StorageEvaluation(Level level, long availableBytes, long requiredBytes, String message) {
            this.level = level;
            this.availableBytes = availableBytes;
            this.requiredBytes = requiredBytes;
            this.message = message;
        }
    }

    private StorageCheckHelper() {}

    public static long queryAvailableBytes(File targetDir) {
        try {
            File dir = targetDir != null ? targetDir : Environment.getDataDirectory();
            if (!dir.exists()) dir.mkdirs();
            StatFs statFs = new StatFs(dir.getAbsolutePath());
            return statFs.getAvailableBytes();
        } catch (Exception e) {
            return 0L;
        }
    }

    public static StorageEvaluation evaluateBatchStorage(long availableBytes, long requiredBytes) {
        if (availableBytes < requiredBytes) {
            return new StorageEvaluation(
                    Level.INSUFFICIENT_SPACE,
                    availableBytes,
                    requiredBytes,
                    String.format(Locale.US, "Insufficient storage: %s required, only %s free.", DeviceCapabilitySummary.formatBytes(requiredBytes), DeviceCapabilitySummary.formatBytes(availableBytes)));
        }
        long remainingAfter = availableBytes - requiredBytes;
        if (remainingAfter < LOW_REMAINING_THRESHOLD_BYTES) {
            return new StorageEvaluation(
                    Level.LOW_SPACE_WARNING,
                    availableBytes,
                    requiredBytes,
                    String.format(Locale.US, "Low storage warning: only %s free would remain after this batch.", DeviceCapabilitySummary.formatBytes(remainingAfter)));
        }
        return new StorageEvaluation(Level.OK, availableBytes, requiredBytes, "");
    }
}
