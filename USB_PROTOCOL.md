# USB App Transfer Wired Protocol Specification (`UAT1`)

## 1. Physical & USB Transport Layer
- **Wired Only:** Strictly operates over USB Host Bulk IN/OUT endpoints (`HostBulkUsbTransport`) and Android Open Accessory `ParcelFileDescriptor` streams (`AccessoryUsbTransport`).
- **AOA Negotiation:** `AoaHostHandshake` uses standard AOA v1/v2 control transfers on Endpoint 0 (`bRequest 51` `GET_PROTOCOL`, `52` `SEND_STRING`, `53` `START_ACCESSORY`) with Manufacturer=`USBAppTransfer`, Model=`USBAppTransferPeer`, Version=`1.0`.
- **USB Bulk Packet Slicing:** Outgoing host writes are sliced into `<= 16,384` byte `UsbDeviceConnection.bulkTransfer()` calls.

## 2. Binary Frame Format (`UAT1`)
Every message is wrapped in a `ProtocolFrame`:

| Offset | Field | Size | Encoding |
|---|---|---|---|
| 0 | Magic | 4 B | ASCII `"UAT1"` (`0x55 0x41 0x54 0x31`) |
| 4 | Frame Type | 1 B | Unsigned byte (`0x01`..`0x0E`) |
| 5 | Payload Length | 4 B | Signed 32-bit Big-Endian (`0 .. 1,048,576`) |
| 9 | Payload | `N` B | Type-specific UTF-8 / Big-Endian binary payload |
| 9 + `N` | CRC-32 | 4 B | Big-Endian IEEE 802.3 CRC-32 over `[FrameType || PayloadLength || Payload]` |

## 3. Frame Types
- `0x01 HELLO`: Sender protocol version, acceptance flag, UTF-8 device label.
- `0x02 HELLO_ACK`: Receiver protocol version, compatibility flag, UTF-8 device label.
- `0x03 BATCH_OFFER`: Total batch byte size + item list (`index`, `itemType`, `name`, `groupId`, `sizeBytes`).
- `0x04 BATCH_ACCEPT` / `0x05 BATCH_REJECT`: Receiver user consent or storage rejection.
- `0x06 FILE_HEADER`: Item index, type (`FILE` / `APK_BASE` / `APK_SPLIT`), filename, groupId, byte size, 32-byte `SHA-256`.
- `0x07 FILE_CHUNK`: Up to `32,768` bytes of raw file data per frame.
- `0x08 FILE_EOF`: Final 32-byte `SHA-256` computed during Sender stream.
- `0x09 FILE_ACK`: Receiver status (`0x00 OK_VERIFIED`, `0x01 SHA256_MISMATCH`, `0x02 IO_ERROR`, `0x03 INSUFFICIENT_SPACE`, `0x04 CANCELLED`) + diagnostic text.
- `0x0A CANCEL`: Cooperative abort signal; both sides close transport immediately.
- `0x0B PING` / `0x0C PONG`: Keepalive frames.
- `0x0D BATCH_COMPLETE`: End-of-batch confirmation.
- `0x0E ERROR`: Fatal protocol error description.

## 4. Safety, Integrity & Temp-File Guarantees
1. Receiver cleans stale `.part` files on session start.
2. Incoming bytes stream exclusively into `<staging>/<sanitized>.<uuid8>.part` while updating a live `SHA-256` digest.
3. A `.part` file is promoted (with collision-safe naming) to `Received/` **only if** `bytesReceived == header.sizeBytes` AND `computedSha256 == header.expectedSha256 == eofSha256`.
4. Any cancellation, disconnect, CRC-32 error, or SHA-256 mismatch deletes the `.part` file immediately.
