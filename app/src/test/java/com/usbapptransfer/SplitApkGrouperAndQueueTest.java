package com.usbapptransfer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.usbapptransfer.core.apps.ApkExtractor;
import com.usbapptransfer.core.apps.ApkPackageGroup;
import com.usbapptransfer.core.apps.InstalledAppInfo;
import com.usbapptransfer.core.apps.SplitApkGrouper;
import com.usbapptransfer.core.protocol.ProtocolConstants;
import com.usbapptransfer.core.queue.TransferQueueItem;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class SplitApkGrouperAndQueueTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void groupRawFilesPure_groupsSplitApksTogetherAndStandaloneSeparately() throws Exception {
        File dir = tempFolder.newFolder("apks");
        File base = new File(dir, "com.demo.app__base.apk");
        File splitAbi = new File(dir, "com.demo.app__split_0_config.arm64_v8a.apk");
        File standalone = new File(dir, "cool_tool.apk");
        Files.write(base.toPath(), new byte[]{1, 2, 3});
        Files.write(splitAbi.toPath(), new byte[]{4, 5});
        Files.write(standalone.toPath(), new byte[]{6, 7, 8, 9});

        List<ApkPackageGroup> groups = SplitApkGrouper.groupRawFilesPure(Arrays.asList(base, splitAbi, standalone), 34);
        assertEquals(2, groups.size());
        assertEquals("com.demo.app", groups.get(0).getPackageName());
        assertTrue(groups.get(0).isSplitSet());
        assertTrue(groups.get(0).hasBaseApk());
        assertEquals(2, groups.get(0).getApkFiles().size());

        assertFalse(groups.get(1).isSplitSet());
        assertEquals(1, groups.get(1).getApkFiles().size());
    }

    @Test
    public void groupRawFilesPure_missingBaseApk_marksIncompatible() throws Exception {
        File dir = tempFolder.newFolder("orphan");
        File orphanSplit = new File(dir, "com.broken__split_0_xxhdpi.apk");
        Files.write(orphanSplit.toPath(), new byte[]{1, 2});

        List<ApkPackageGroup> groups = SplitApkGrouper.groupRawFilesPure(Collections.singletonList(orphanSplit), 34);
        assertEquals(1, groups.size());
        assertFalse(groups.get(0).hasBaseApk());
        assertFalse(groups.get(0).isCompatibleWithDevice());
    }

    @Test
    public void apkExtractor_createsGroupedQueueItems() throws Exception {
        File dir = tempFolder.newFolder("src");
        File base = new File(dir, "base.apk");
        File split = new File(dir, "split_config.en.apk");
        Files.write(base.toPath(), new byte[100]);
        Files.write(split.toPath(), new byte[50]);

        InstalledAppInfo info = new InstalledAppInfo("Demo", "com.demo.pkg", "1.2", 12L, 26, 35, false, base.getAbsolutePath(), Collections.singletonList(split.getAbsolutePath()), 150L);
        List<TransferQueueItem> queueItems = ApkExtractor.toQueueItems(info);
        assertEquals(2, queueItems.size());
        assertEquals(ProtocolConstants.ITEM_TYPE_APK_BASE, queueItems.get(0).getItemType());
        assertEquals("com.demo.pkg__base.apk", queueItems.get(0).getFileName());
        assertEquals(ProtocolConstants.ITEM_TYPE_APK_SPLIT, queueItems.get(1).getItemType());
        assertEquals("com.demo.pkg", queueItems.get(1).getGroupId());
    }
}
