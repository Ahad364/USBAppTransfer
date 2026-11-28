package com.usbapptransfer.core.prefs;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

public final class ThemePrefs {

    private static final String PREF_NAME = "usb_app_transfer_prefs";
    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_SELECTED_ROLE = "selected_role";

    public static final int THEME_DARK = 1;
    public static final int THEME_LIGHT = 2;
    public static final int THEME_SYSTEM = 3;

    public static final String ROLE_NONE = "NONE";
    public static final String ROLE_SENDER = "SENDER";
    public static final String ROLE_RECEIVER = "RECEIVER";

    private ThemePrefs() {
    }

    public static int getSavedThemeMode(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return sanitizeThemeMode(prefs.getInt(KEY_THEME_MODE, THEME_DARK));
    }

    public static void saveThemeMode(Context context, int themeMode) {
        int validMode = sanitizeThemeMode(themeMode);
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putInt(KEY_THEME_MODE, validMode).apply();
        applyThemeMode(validMode);
    }

    public static void applySavedTheme(Context context) {
        applyThemeMode(getSavedThemeMode(context));
    }

    public static void applyThemeMode(int themeMode) {
        AppCompatDelegate.setDefaultNightMode(toNightModeFlag(themeMode));
    }

    public static int toNightModeFlag(int themeMode) {
        switch (sanitizeThemeMode(themeMode)) {
            case THEME_LIGHT:
                return AppCompatDelegate.MODE_NIGHT_NO;
            case THEME_SYSTEM:
                return AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
            case THEME_DARK:
            default:
                return AppCompatDelegate.MODE_NIGHT_YES;
        }
    }

    public static int sanitizeThemeMode(int themeMode) {
        if (themeMode == THEME_LIGHT || themeMode == THEME_SYSTEM || themeMode == THEME_DARK) {
            return themeMode;
        }
        return THEME_DARK;
    }

    public static String getSelectedRole(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return sanitizeRole(prefs.getString(KEY_SELECTED_ROLE, ROLE_NONE));
    }

    public static void saveSelectedRole(Context context, String role) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_SELECTED_ROLE, sanitizeRole(role)).apply();
    }

    public static String sanitizeRole(String role) {
        if (ROLE_SENDER.equals(role) || ROLE_RECEIVER.equals(role)) {
            return role;
        }
        return ROLE_NONE;
    }
}
