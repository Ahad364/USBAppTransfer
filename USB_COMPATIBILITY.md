# USB Compatibility & Hardware Feasibility Report (Phase 2)

## 1. Public Android USB Architecture
Android's public `android.hardware.usb` APIs expose two communication models:
1. **USB Host Mode** (`UsbManager.getDeviceList()`, `UsbDevice`, `UsbInterface`, `UsbEndpoint`, `UsbDeviceConnection`):
   - Supported on devices reporting `android.hardware.usb.host` (API 12+).
   - The Host phone powers VBUS (5V) and enumerates the connected peer's USB interfaces and endpoints.
2. **USB Accessory Mode / AOA v1 & v2** (`UsbManager.getAccessoryList()`, `UsbAccessory`, `UsbManager.openAccessory()`):
   - Supported on devices reporting `android.hardware.usb.accessory`.
   - The external USB Host initiates Android Open Accessory (AOA) identification (`bRequest 51/52/53`) and the Accessory phone opens a bidirectional `ParcelFileDescriptor` without needing Host privileges.

## 2. Direct Phone-to-Phone USB-C Feasibility Findings
Direct wired transfer between two stock, unrooted Android phones over a USB-C to USB-C cable is **strictly constrained by USB hardware/OS rules**:

- **Asymmetric Roles Required:** One phone must negotiate **USB Host (DFP)** and the other must negotiate **USB Peripheral / Device (UFP)**. Two phones cannot both act as Host or both act as Peripheral simultaneously.
- **Public Role Control Limitation:** Public Android APIs (`UsbManager`) do **not** allow third-party apps to programmatically switch the USB-C port's hardware data role (`UsbPort.setRoles()` requires `MANAGE_USB` system/signature privilege). Role assignment is controlled by USB-C CC/PD negotiation and the Android System USB Settings ("USB controlled by: Connected device / This device").
- **Why Both Phones Do Not Show Each Other:** Only the **USB Host** phone sees the peer in `UsbManager.getDeviceList()`. On the Peripheral phone, `getDeviceList()` remains empty while in standard MTP/Charging/ADB mode; it only receives a `UsbAccessory` handle after the Host switches it to AOA mode (`VID 0x18D1`, `PID 0x2D00`–`0x2D05`).
- **OEM & Kernel Variations:** Some OEM firmware restricts AOA gadget switching (`f_accessory`) when the screen is locked, when battery saver/security policies restrict USB data, or when only charge-only cables are used.

## 3. Real Feasibility Probe in Phase 2
Phase 2 does **not** fake USB connectivity or claim guaranteed compatibility across all phones. Instead, `UsbConnectionManager.testDeviceFeasibility()` performs:
1. Runtime permission verification (`UsbManager.hasPermission`).
2. Real device handle acquisition (`UsbManager.openDevice`).
3. Non-destructive AOA protocol query (`controlTransfer(0xC0, 51, ...)`), parsing the returned 2-byte little-endian AOA version (`v1` or `v2`), or verifying existing AOA `VID 0x18D1` / Bulk IN+OUT endpoints.
4. On the Accessory side, `testAccessoryFeasibility()` opens and validates a real `ParcelFileDescriptor` via `UsbManager.openAccessory()`.

## 4. Real-Device Testing Instructions
1. Install the Phase 2 `app-debug.apk` on **two Android phones** (Android 8.0 / API 26+).
2. Connect the phones with a **USB-C to USB-C data cable** (or use a USB-C OTG adapter + USB-A-to-C cable on Phone A so Phone A is physically forced into Host mode and Phone B into Peripheral mode).
3. Unlock both phones and open **USB App Transfer -> Diagnostics** on both phones.
4. On the Host phone, tap **Scan USB Bus** to inspect Phone B's VID/PID, USB class, interfaces, and Bulk/Interrupt endpoints.
5. Tap **Request Permission** and accept Android's USB permission dialog.
6. Tap **Test Feasibility** to execute the live `UsbDeviceConnection` + `AOA GET_PROTOCOL (51)` check and review the genuine compatibility outcome.
