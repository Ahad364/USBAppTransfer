package com.usbapptransfer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.usbapptransfer.core.prefs.ThemePrefs;

import org.junit.Test;

public class Phase7LocalizationAndThemeTest {

    @Test
    public void sanitizeLanguageTag_validatesSupportedLanguages() {
        assertEquals(ThemePrefs.LANG_EN, ThemePrefs.sanitizeLanguageTag("en"));
        assertEquals(ThemePrefs.LANG_BN, ThemePrefs.sanitizeLanguageTag("bn"));
        assertEquals(ThemePrefs.LANG_SYSTEM, ThemePrefs.sanitizeLanguageTag("system"));
        assertEquals(ThemePrefs.LANG_EN, ThemePrefs.sanitizeLanguageTag("fr"));
        assertEquals(ThemePrefs.LANG_EN, ThemePrefs.sanitizeLanguageTag(null));
    }

    @Test
    public void toLocaleList_mapsLanguageTagsCleanly() {
        assertEquals("bn", ThemePrefs.toLocaleList(ThemePrefs.LANG_BN).toLanguageTags());
        assertEquals("en", ThemePrefs.toLocaleList(ThemePrefs.LANG_EN).toLanguageTags());
        assertTrue(ThemePrefs.toLocaleList(ThemePrefs.LANG_SYSTEM).isEmpty());
    }
}
