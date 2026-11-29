package com.usbapptransfer;

import android.app.Application;

import com.usbapptransfer.core.prefs.ThemePrefs;

public class UsbAppTransferApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        ThemePrefs.applySavedTheme(this);
        ThemePrefs.applySavedLanguage(this);
    }
}
