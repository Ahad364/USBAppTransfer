package com.usbapptransfer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.usbapptransfer.core.apps.AppCompatibilityChecker;
import com.usbapptransfer.core.diagnostics.ErrorReportLogger;
import com.usbapptransfer.core.files.DuplicateDetector;
import com.usbapptransfer.core.protocol.Sha256Helper;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

public class Phase6AdvancedFeaturesTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void appCompatibilityChecker_validatesSdkAbiAndDowngrade() {
        File arm64Split = new File("com.app__split_0_config.arm64_v8a.apk");
        File x86Split = new File("com.app__split_0_config.x86_64.apk");

        AppCompatibilityChecker.CheckOutcome ok = AppCompatibilityChecker.evaluate(
                34, new String[]{"arm64-v8a", "armeabi-v7a"}, 26, true, Collections.singletonList(arm64Split), 20L, 15L);
        assertTrue(ok.installable);
        assertTrue(ok.summary.contains("Upgrade"));

        AppCompatibilityChecker.CheckOutcome lowSdk = AppCompatibilityChecker.evaluate(
                26, new String[]{"arm64-v8a"}, 30, true, Collections.singletonList(arm64Split), 20L, null);
        assertFalse(lowSdk.installable);

        AppCompatibilityChecker.CheckOutcome badAbi = AppCompatibilityChecker.evaluate(
                34, new String[]{"arm64-v8a"}, 26, true, Collections.singletonList(x86Split), 20L, null);
        assertFalse(badAbi.installable);

        AppCompatibilityChecker.CheckOutcome downgrade = AppCompatibilityChecker.evaluate(
                34, new String[]{"arm64-v8a"}, 26, true, Collections.singletonList(arm64Split), 10L, 15L);
        assertFalse(downgrade.installable);
    }

    @Test
    public void duplicateDetector_indexesAndMatchesBySha256() throws Exception {
        File dir = tempFolder.newFolder("rec");
        File f1 = new File(dir, "sample.bin");
        byte[] content = new byte[]{10, 20, 30, 40};
        Files.write(f1.toPath(), content);

        Map<String, File> idx = DuplicateDetector.indexDirectorySha256(dir);
        String expectedHex = Sha256Helper.toHex(Sha256Helper.computeStreamSha256(Files.newInputStream(f1.toPath())));

        assertNotNull(DuplicateDetector.findSha256Match(expectedHex, idx));
        assertNull(DuplicateDetector.findSha256Match("0000", idx));
    }

    @Test
    public void errorReportLogger_persistsAndClearsEntries() throws Exception {
        File logFile = new File(tempFolder.newFolder("logs"), "errors.dat");
        ErrorReportLogger logger = new ErrorReportLogger(logFile);
        logger.log("USB", "Cable disconnected", "Detached during bulk transfer");
        logger.log("INSTALL", "Conflict", "Signature mismatch");

        assertEquals(2, logger.loadAll().size());
        assertTrue(logger.formatRecentSummary(5).contains("INSTALL"));
        logger.clear();
        assertEquals(0, logger.loadAll().size());
    }
}
