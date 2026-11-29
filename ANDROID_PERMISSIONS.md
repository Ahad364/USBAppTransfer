# Android Permissions Audit — USB App Transfer

USB App Transfer strictly enforces an **offline, wired-only policy**. Zero network or wireless permissions (`INTERNET`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `ACCESS_NETWORK_STATE`, `BLUETOOTH*`) are declared.

| Permission | API Scope | Purpose |
|---|---|---|
| `READ_EXTERNAL_STORAGE` | API <= 32 (`maxSdkVersion="32"`) | Read local media/files in File Browser on Android 8–12 |
| `READ_MEDIA_IMAGES` | API 33+ | Browse local photos in File Browser |
| `READ_MEDIA_VIDEO` | API 33+ | Browse local videos in File Browser |
| `READ_MEDIA_AUDIO` | API 33+ | Browse local audio files in File Browser |
| `READ_MEDIA_VISUAL_USER_SELECTED` | API 34+ | Support Android 14/15 partial photo/video selection |
| `QUERY_ALL_PACKAGES` | API 30+ | List user & accessible system applications for APK transfer |
| `REQUEST_INSTALL_PACKAGES` | API 26+ | Launch user-confirmed `PackageInstaller` sessions for received APKs |
