# USB App Transfer

Native Android (Java + XML, Material Design 3) application for wired Android-to-Android file and application transfer over direct USB-C cable.

## Strict Offline Policy
- Zero `INTERNET`, `WIFI`, `BLUETOOTH`, or network permissions.
- No cloud fallback or wireless transfer paths.

## Current Progress
- **Phase 1 — Project Foundation**: Completed (Gradle setup, Material 3 Dark Navy / Light themes, Splash Screen, Home Dashboard, real hardware/USB capability preview, Settings, unit tests, and GitHub Actions workflow).

## Build Commands

### GitHub Actions (Primary CI)
Push to `main` or open a Pull Request to trigger `.github/workflows/android-build.yml`, which runs unit tests and produces `app-debug.apk`.

### Termux (Requires configured Android SDK & compatible Gradle)
```bash
pkg update && pkg upgrade -y
pkg install git openjdk-17 wget unzip -y
git clone YOUR_GITHUB_REPOSITORY_URL
cd USBAppTransfer
gradle wrapper --gradle-version 8.11.1
chmod +x gradlew
./gradlew testDebugUnitTest assembleDebug
```
Expected debug APK output:
`app/build/outputs/apk/debug/app-debug.apk`
