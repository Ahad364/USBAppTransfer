# Testing Guide — USB App Transfer

## 1. Automated Unit & Integration Tests
Run all JVM unit and piped end-to-end integration tests:

    ./gradlew testDebugUnitTest --stacktrace

### Included Test Suites (`app/src/test/java/com/usbapptransfer/`)
- `ByteFormatterTest` — Storage & byte formatting edge cases.
- `ThemePrefsTest` — Theme mode and role preference sanitization.
- `UsbDiagnosticsFormatterTest` — AOA protocol parsing, VID/PID detection, Bulk pair detection, role inference.
- `ProtocolFrameTest` — UAT1 binary frame serialization, CRC-32 corruption rejection, magic validation.
- `TransferMetadataCodecTest` — Binary control payload round-trips with Unicode/Bengali filenames.
- `Sha256HelperTest` — SHA-256 digest & constant-time comparison.
- `TransferEngineIntegrationTest` — Full multi-file Sender <-> Receiver transfer over piped streams, SHA-256 verification, `.part` cleanup, and offer rejection.
- `FileCategoryAndStorageTest` — File categorization, low-storage warnings, duplicate detection.
- `TransferHistoryCodecTest` — Persistent history encoding/decoding & queue deduplication.
- `SplitApkGrouperAndQueueTest` — Split APK grouping, orphan split detection, extractor queuing.
- `Phase6AdvancedFeaturesTest` — ABI/SDK/downgrade compatibility checks, SHA-256 duplicate indexing, error logger.
- `Phase7LocalizationAndThemeTest` — Bengali/English locale mapping & sanitization.
- `Phase8ReleaseSanityTest` — Protocol constants, path-traversal filename sanitization, and staging safety.

## 2. Real Two-Device USB-C Verification
1. Install `app-debug.apk` on two Android 8.0+ (API 26+) phones.
2. Connect with a USB-C data cable (or OTG adapter + USB-A-to-C cable on the intended Host phone).
3. Open **Diagnostics** on both phones, grant USB permission on the Host phone, and run **Test Feasibility**.
4. Open **Transfer** on Host, tap **Switch Peer to AOA Mode**, accept the AOA prompt on the peer phone, select files or apps, and run **Start Bulk Send** while the peer runs **Listen as Receiver**.
5. Verify SHA-256 match in **Received Files** and install received APKs via **APK Installer**.
