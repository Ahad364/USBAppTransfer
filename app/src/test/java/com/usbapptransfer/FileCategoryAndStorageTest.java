package com.usbapptransfer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.usbapptransfer.core.files.DuplicateDetector;
import com.usbapptransfer.core.files.FileCategory;
import com.usbapptransfer.core.files.StorageCheckHelper;

import org.junit.Test;

import java.util.Collections;
import java.util.Set;

public class FileCategoryAndStorageTest {

    @Test
    public void classify_detectsAllCoreCategories() {
        assertEquals(FileCategory.PHOTOS, FileCategory.classify("photo.jpg", "image/jpeg"));
        assertEquals(FileCategory.VIDEOS, FileCategory.classify("clip.mp4", "video/mp4"));
        assertEquals(FileCategory.AUDIO, FileCategory.classify("song.mp3", "audio/mpeg"));
        assertEquals(FileCategory.PDF, FileCategory.classify("manual.PDF", ""));
        assertEquals(FileCategory.ZIP, FileCategory.classify("archive.zip", ""));
        assertEquals(FileCategory.APK, FileCategory.classify("base.apk", ""));
        assertEquals(FileCategory.DOCUMENTS, FileCategory.classify("report.docx", ""));
        assertEquals(FileCategory.OTHER, FileCategory.classify("data.bin", "application/octet-stream"));
    }

    @Test
    public void evaluateBatchStorage_handlesOkWarningAndInsufficient() {
        assertEquals(StorageCheckHelper.Level.INSUFFICIENT_SPACE,
                StorageCheckHelper.evaluateBatchStorage(100L, 200L).level);
        assertEquals(StorageCheckHelper.Level.LOW_SPACE_WARNING,
                StorageCheckHelper.evaluateBatchStorage(200L * 1024L * 1024L, 10L * 1024L * 1024L).level);
        assertEquals(StorageCheckHelper.Level.OK,
                StorageCheckHelper.evaluateBatchStorage(2L * 1024L * 1024L * 1024L, 50L * 1024L * 1024L).level);
    }

    @Test
    public void duplicateDetector_matchesCaseInsensitiveNameAndSize() {
        Set<String> known = Collections.singleton(DuplicateDetector.signature("MyApp.APK", 1024L));
        assertTrue(DuplicateDetector.isDuplicateNameAndSize("myapp.apk", 1024L, known));
        assertFalse(DuplicateDetector.isDuplicateNameAndSize("myapp.apk", 2048L, known));
    }
}
