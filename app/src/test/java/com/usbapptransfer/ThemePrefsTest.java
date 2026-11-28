package com.usbapptransfer;

import static org.junit.Assert.assertEquals;

import androidx.appcompat.app.AppCompatDelegate;

import com.usbapptransfer.core.prefs.ThemePrefs;

import org.junit.Test;

public class ThemePrefsTest {

    @Test
    public void sanitizeThemeMode_invalidInput_defaultsToDark() {
        assertEquals(ThemePrefs.THEME_DARK, ThemePrefs.sanitizeThemeMode(-1));
        assertEquals(ThemePrefs.THEME_DARK, ThemePrefs.sanitizeThemeMode(999));
    }

    @Test
    public void toNightModeFlag_mapsAllValidModesCorrectly() {
        assertEquals(AppCompatDelegate.MODE_NIGHT_YES, ThemePrefs.toNightModeFlag(ThemePrefs.THEME_DARK));
        assertEquals(AppCompatDelegate.MODE_NIGHT_NO, ThemePrefs.toNightModeFlag(ThemePrefs.THEME_LIGHT));
        assertEquals(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, ThemePrefs.toNightModeFlag(ThemePrefs.THEME_SYSTEM));
    }

    @Test
    public void sanitizeRole_invalidOrNull_defaultsToNone() {
        assertEquals(ThemePrefs.ROLE_NONE, ThemePrefs.sanitizeRole(null));
        assertEquals(ThemePrefs.ROLE_NONE, ThemePrefs.sanitizeRole("INVALID"));
        assertEquals(ThemePrefs.ROLE_SENDER, ThemePrefs.sanitizeRole(ThemePrefs.ROLE_SENDER));
        assertEquals(ThemePrefs.ROLE_RECEIVER, ThemePrefs.sanitizeRole(ThemePrefs.ROLE_RECEIVER));
    }
}
