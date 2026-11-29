package com.usbapptransfer.core.apps;

import com.usbapptransfer.core.protocol.ProtocolConstants;
import com.usbapptransfer.core.queue.TransferQueueItem;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class ApkExtractor {

    private ApkExtractor() {}

    public static List<TransferQueueItem> toQueueItems(InstalledAppInfo app) {
        List<TransferQueueItem> items = new ArrayList<>();
        File baseFile = new File(app.getBaseApkPath());
        String baseWireName = app.getPackageName() + "__base.apk";
        items.add(new TransferQueueItem(
                "apk://" + app.getPackageName() + "/base",
                ProtocolConstants.ITEM_TYPE_APK_BASE,
                baseWireName,
                app.getPackageName(),
                baseFile.length(),
                false,
                () -> new FileInputStream(baseFile)));

        List<String> splits = app.getSplitApkPaths();
        for (int i = 0; i < splits.size(); i++) {
            File splitFile = new File(splits.get(i));
            String rawSplitName = splitFile.getName();
            String splitWireName = app.getPackageName() + "__split_" + i + "_" + rawSplitName;
            if (!splitWireName.endsWith(".apk")) splitWireName += ".apk";
            items.add(new TransferQueueItem(
                    "apk://" + app.getPackageName() + "/split/" + i,
                    ProtocolConstants.ITEM_TYPE_APK_SPLIT,
                    splitWireName,
                    app.getPackageName(),
                    splitFile.length(),
                    false,
                    () -> new FileInputStream(splitFile)));
        }
        return items;
    }

    public static List<File> extractToLocalFolder(InstalledAppInfo app, File outputRootDir) throws IOException {
        File appDir = new File(outputRootDir, app.getPackageName());
        if (!appDir.exists() && !appDir.mkdirs()) {
            throw new IOException("Unable to create export directory: " + appDir.getAbsolutePath());
        }
        List<File> exported = new ArrayList<>();
        File baseDst = new File(appDir, app.getPackageName() + "__base.apk");
        copyFile(new File(app.getBaseApkPath()), baseDst);
        exported.add(baseDst);

        List<String> splits = app.getSplitApkPaths();
        for (int i = 0; i < splits.size(); i++) {
            File src = new File(splits.get(i));
            String name = app.getPackageName() + "__split_" + i + "_" + src.getName();
            if (!name.endsWith(".apk")) name += ".apk";
            File dst = new File(appDir, name);
            copyFile(src, dst);
            exported.add(dst);
        }
        return exported;
    }

    private static void copyFile(File src, File dst) throws IOException {
        try (FileInputStream in = new FileInputStream(src); FileOutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[32 * 1024];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            out.flush();
        }
    }
}
