# Build Instructions — USB App Transfer

## 1. Primary Build Environment: GitHub Actions
1. Push your repository to GitHub (`main` branch).
2. Open the **Actions** tab -> **Android CI Build**.
3. The workflow `.github/workflows/android-build.yml` automatically:
   - Configures JDK 17 (Temurin) and Android SDK 35 (`platforms;android-35`, `build-tools;35.0.0`).
   - Generates `gradle/wrapper/gradle-wrapper.jar`, `gradlew`, and `gradlew.bat` if missing.
   - Runs `./gradlew testDebugUnitTest`.
   - Builds `app/build/outputs/apk/debug/app-debug.apk`.
   - Packages and verifies `USBAppTransfer-Source.zip` (`unzip -t`).
   - Uploads both `USBAppTransfer-debug-apk` and `USBAppTransfer-Source` artifacts.

## 2. Android Studio Build
1. Open the `USBAppTransfer` root folder in Android Studio (Ladybug / Hedgehog or newer with JDK 17).
2. Allow Gradle Sync to complete.
3. Run **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**.

## 3. Termux Build (Requires Configured Android SDK)
GitHub Actions is the primary build environment because Termux does not ship Android SDK Build-Tools/Platforms by default. If you have a compatible Android SDK configured in Termux (`ANDROID_HOME` set):

    pkg update && pkg upgrade -y
    pkg install git openjdk-17 wget unzip -y
    git clone YOUR_GITHUB_REPOSITORY_URL
    cd USBAppTransfer
    chmod +x gradlew
    ./gradlew assembleDebug

Expected APK output: `app/build/outputs/apk/debug/app-debug.apk`.
