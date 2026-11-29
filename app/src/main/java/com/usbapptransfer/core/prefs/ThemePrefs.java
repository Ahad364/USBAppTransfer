package com.usbapptransfer.core.prefs;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

public final class ThemePrefs {

    private static final String PREF_NAME = "usb_app_transfer_prefs";
    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_SELECTED_ROLE = "selected_role";
    private static final String KEY_LANGUAGE_TAG = "language_tag";
    private static final String KEY_ONBOARDING_DONE = "onboarding_done";

    public static final int THEME_DARK = 1;
    public static final int THEME_LIGHT = 2;
    public static final int THEME_SYSTEM = 3;

    public static final String ROLE_NONE = "NONE";
    public static final String ROLE_SENDER = "SENDER";
    public static final String ROLE_RECEIVER = "RECEIVER";

    public static final String LANG_SYSTEM = "system";
    public static final String LANG_EN = "en";
    public static final String LANG_BN = "bn";

    private ThemePrefs() {}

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
            case THEME_LIGHT: return AppCompatDelegate.MODE_NIGHT_NO;
            case THEME_SYSTEM: return AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
            case THEME_DARK:
            default: return AppCompatDelegate.MODE_NIGHT_YES;
        }
    }

    public static int sanitizeThemeMode(int themeMode) {
        if (themeMode == THEME_LIGHT || themeMode == THEME_SYSTEM || themeMode == THEME_DARK) return themeMode;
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
        if (ROLE_SENDER.equals(role) || ROLE_RECEIVER.equals(role)) return role;
        return ROLE_NONE;
    }

    public static String getSavedLanguage(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return sanitizeLanguageTag(prefs.getString(KEY_LANGUAGE_TAG, LANG_EN));
    }

    public static void saveLanguage(Context context, String tag) {
        String valid = sanitizeLanguageTag(tag);
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_LANGUAGE_TAG, valid).apply();
        applyLanguageTag(valid);
    }

    public static void applySavedLanguage(Context context) {
        applyLanguageTag(getSavedLanguage(context));
    }

    public static void applyLanguageTag(String tag) {
        LocaleListCompat target = toLocaleList(tag);
        LocaleListCompat current = AppCompatDelegate.getApplicationLocales();
        if (!target.equals(current)) {
            AppCompatDelegate.setApplicationLocales(target);
        }
    }

    public static LocaleListCompat toLocaleList(String tag) {
        String valid = sanitizeLanguageTag(tag);
        if (LANG_BN.equals(valid)) return LocaleListCompat.forLanguageTags("bn");
        if (LANG_EN.equals(valid)) return LocaleListCompat.forLanguageTags("en");
        return LocaleListCompat.getEmptyLocaleList();
    }

    public static String sanitizeLanguageTag(String tag) {
        if (LANG_BN.equals(tag) || LANG_EN.equals(tag) || LANG_SYSTEM.equals(tag)) return tag;
        return LANG_EN;
    }

    public static boolean isOnboardingCompleted(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_ONBOARDING_DONE, false);
    }

    public static void setOnboardingCompleted(Context context, boolean completed) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, completed).apply();
    }
}
