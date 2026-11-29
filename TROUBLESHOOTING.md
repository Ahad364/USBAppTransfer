# USB App Transfer Troubleshooting Guide

1. **No USB Device Shown in Diagnostics**
   - Verify the cable is a **USB-C data cable** (many cheap charging cables lack data wires).
   - Unlock both phones.
   - Check System Settings -> Connected devices -> USB preferences ("USB controlled by"). Only the **Host** phone enumerates the peer in `UsbManager.getDeviceList()`.
   - If symmetric USB-C negotiation keeps picking the wrong Host, attach a **USB-C OTG adapter** to the intended Host phone and use a USB-A-to-USB-C cable to the peer.

2. **AOA Handshake Rejected (`GET_PROTOCOL` returns `-1`)**
   - Unlock the peer phone screen and switch its USB mode from Charging Only to File Transfer / MTP, then retry.
   - Some OEMs restrict AOA kernel gadget mode (`f_accessory`) when developer/enterprise restrictions are active.

3. **Missing Documents/PDF/ZIP in File Browser on Android 11+**
   - Scoped Storage hides non-media files from MediaStore. Use **Pick Files (SAF)** or **Browse Folder (SAF)** in the Files tab to access any folder safely.

4. **APK Installation Fails**
   - Allow **Install unknown apps** for USB App Transfer when prompted.
   - Check the Compatibility Checker message on the APK Installation screen (`minSdk`, CPU ABI match, or existing version downgrade conflict).
   - For Split APKs, ensure all files (`__base.apk` + `__split_*.apk`) were received together.
