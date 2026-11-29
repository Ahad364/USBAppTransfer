package com.usbapptransfer.core.apps;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

public final class ApkInstallerHelper {

    public static final String ACTION_INSTALL_RESULT = "com.usbapptransfer.APK_INSTALL_RESULT";

    private ApkInstallerHelper() {}

    public static boolean canRequestPackageInstalls(Context context) {
        return context.getPackageManager().canRequestPackageInstalls();
    }

    public static void installApkGroup(Context context, ApkPackageGroup group) throws IOException {
        if (!group.hasBaseApk()) {
            throw new IOException("Cannot install: missing base APK.");
        }
        PackageInstaller packageInstaller = context.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        if (group.getPackageName() != null && group.getPackageName().contains(".")) {
            params.setAppPackageName(group.getPackageName());
        }

        int sessionId = packageInstaller.createSession(params);
        PackageInstaller.Session session = null;
        try {
            session = packageInstaller.openSession(sessionId);
            List<File> files = group.getApkFiles();
            byte[] buf = new byte[32 * 1024];
            for (int i = 0; i < files.size(); i++) {
                File apk = files.get(i);
                try (FileInputStream in = new FileInputStream(apk);
                     OutputStream out = session.openWrite("apk_" + i + "_" + apk.getName(), 0, apk.length())) {
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        out.write(buf, 0, n);
                    }
                    session.fsync(out);
                }
            }

            Intent callbackIntent = new Intent(ACTION_INSTALL_RESULT);
            callbackIntent.setPackage(context.getPackageName());
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                flags |= PendingIntent.FLAG_MUTABLE;
            }
            PendingIntent pi = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags);
            session.commit(pi.getIntentSender());
        } catch (IOException | RuntimeException e) {
            if (session != null) {
                session.abandon();
            }
            throw e;
        } finally {
            if (session != null) {
                session.close();
            }
        }
    }

    public static String describeStatus(int status, String rawMessage) {
        switch (status) {
            case PackageInstaller.STATUS_SUCCESS:
                return "Installation succeeded.";
            case PackageInstaller.STATUS_FAILURE_ABORTED:
                return "Installation cancelled by user.";
            case PackageInstaller.STATUS_FAILURE_BLOCKED:
                return "Installation blocked by device security policy. " + safe(rawMessage);
            case PackageInstaller.STATUS_FAILURE_CONFLICT:
                return "Package signature or version conflicts with existing installed app. " + safe(rawMessage);
            case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE:
                return "Package is incompatible with this device ABI/SDK. " + safe(rawMessage);
            case PackageInstaller.STATUS_FAILURE_INVALID:
                return "Invalid or corrupt APK archive. " + safe(rawMessage);
            case PackageInstaller.STATUS_FAILURE_STORAGE:
                return "Insufficient device storage to install. " + safe(rawMessage);
            default:
                return "Installation failed (code=" + status + "). " + safe(rawMessage);
        }
    }

    private static String safe(String s) {
        return s != null ? s : "";
    }
}
