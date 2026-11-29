# USB App Transfer (v1.0.0)

Native Android (Java + XML, Material Design 3) application for **100% offline, wired Android-to-Android file and application transfer** over a direct USB-C data cable.

## Strict Offline & Security Policy
- **Zero wireless/network permissions:** No `INTERNET`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `ACCESS_NETWORK_STATE`, or `BLUETOOTH*`.
- **Zero wireless fallback:** Transfer strictly uses wired USB Host Bulk IN/OUT and Android Open Accessory (AOA) streams.
- **No private app data access:** Only user-accessible base/split APKs and user-selected files are read.
- **Standard Android installation flow:** Always uses user-confirmed `PackageInstaller` sessions.

## Completed Modules (Phases 1–8)
- **Foundation & UI:** Splash, 3-step Onboarding, Home Dashboard, Dark Navy & Light themes, English & Bengali (`values-bn`) live switching, Settings, and About.
- **USB Subsystem & Diagnostics:** Live USB attach/detach/permission broadcasts, interface & endpoint inspection, non-destructive `AOA GET_PROTOCOL` feasibility probe, Device/ABI/Storage diagnostics, offline error log, and clipboard diagnostic report.
- **UAT1 Wired Transfer Engine:** Binary framing with CRC-32, AOA `bRequest 52/53` switching, 16 KB bulk slicing, buffered chunked streaming, end-to-end SHA-256 verification, safe `.part` staging, disconnect detection, cancellation, and batch retry.
- **General File & App Transfer:** Categorized File Browser + SAF document/folder tree pickers, multi-select, bulk queue, duplicate detection, low-storage warnings, searchable/filterable History, Received Files manager, Installed Apps scanner, App Details, Split APK grouping, compatibility checker (SDK, ABI, downgrade check), and `PackageInstaller`.

## Documentation
- `BUILD_INSTRUCTIONS.md`
- `USB_COMPATIBILITY.md`
- `USB_PROTOCOL.md`
- `ANDROID_PERMISSIONS.md`
- `TROUBLESHOOTING.md`
- `TESTING.md`
