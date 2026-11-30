# WatchLink

**Bluetooth LE inspector and pairing diagnostics for Apple Watch on Android.**

[![Android CI](https://github.com/CocoCopi/watchlink/actions/workflows/android.yml/badge.svg)](https://github.com/CocoCopi/watchlink/actions/workflows/android.yml)

> **Read this first.** watchOS pairing and activation require Apple's proprietary
> handshake, certificates and activation servers, and Apple publishes no API for
> them. A normal Android app cannot perform them. In 2026 one narrow, root-only
> research project has demonstrated parts of the protocol on a single phone and
> watch combination, but no supported or reliable activation path exists — and
> none has been shown for Apple Watch Series 6. WatchLink does not pretend
> otherwise. It gives you the part that is technically possible from Android:
> discovery, advertisement decoding, GATT inspection and a real BLE bond attempt,
> with an honest report of where Apple's protocol takes over.

## What it does

- Scans Bluetooth LE and highlights devices advertising Apple manufacturer data
  (company ID `0x004C`).
- Decodes Apple Continuity message types, shows the payload as hex and labels
  unknown types instead of guessing.
- Displays the rotating private address, RSSI, advertised service UUIDs and the
  full raw advertisement.
- Connects over GATT, enumerates every service and characteristic, and reads
  standard Device Information values when the peripheral exposes them.
- Sends a standard Android BLE bond request and reports whether Android obtained
  a bond.
- Keeps a local session log with copy/clear controls.

## What it does not do

- It cannot complete watchOS pairing or activation.
- It cannot install apps, mirror notifications, read health data or unlock an
  activation lock.
- It does not bypass ownership or security controls.

A standard BLE bond is not watchOS pairing. Apple Watch expects a proprietary
Apple handshake and validates activation with Apple's servers. That protocol has
no public API.

A root-only research project, `LordixDemon/apple_watch_connector`, demonstrates
parts of the Apple protocol using Magisk on a rooted phone. It is experimental,
carries no license, and was tested only on a OnePlus 13 with an Apple Watch Ultra
2 on watchOS 26.2. It is not a supported product, does not cover Series 6, and is
not part of WatchLink. Any app claiming one-tap, root-free Apple Watch activation
is either misleading you or asking you to install something unsafe.

## Experimental research path (not part of WatchLink)

The in-app **Field guide → Research path: root + Magisk** section documents the
only public project that has demonstrated parts of pairing and activation:
`https://github.com/LordixDemon/apple_watch_connector`.

- It requires a rooted phone with Magisk; the documented HAL accepts OnePlus
  CPH2653 only.
- Verification is limited to Apple Watch Ultra 2 (`Watch7,5`) on watchOS 26.2
  (`23S303`). Series 6 is not covered.
- It is experimental RC software with no license. It is not a supported
  activation product, and WatchLink does not bundle, install or patch it.

### Shizuku method (diagnostics only)

Shizuku exposes shell/ADB-level APIs without root. It does **not** provide the
`uid=0` Bluetooth HAL access the research bridge needs, and it cannot create
Apple pairing keys or contact Apple activation servers. It will not activate a
watch.

1. Install Shizuku only from its official project.
2. Enable Developer options and Wireless debugging, pair with the pairing code,
   then start Shizuku from its notification.
3. Use shell access only for local diagnostics such as `dumpsys bluetooth_manager`
   and `logcat`. It does not change WatchLink's scan, GATT or bond results.

If `su -c id` does not return `uid=0`, the documented Magisk path is unavailable;
no Shizuku setting changes that.

## Install

1. Open the repository's **Actions** tab and select the latest successful
   **Android CI** run.
2. Download the **watchlink-apks** artifact.
3. Install `watchlink-debug.apk`:

```bash
adb install -r watchlink-debug.apk
```

The debug APK is signed with the standard Android debug key. When release
signing secrets are configured (see below), the artifact also contains a
production-signed `watchlink-release.apk`.

Requirements: Android 8.0 (API 26) or newer and Bluetooth LE hardware.

## Build from source

Prerequisites:

- JDK 17
- Android SDK Platform 35 and Build-Tools 35.0.0
- `ANDROID_HOME` or `local.properties` pointing at the SDK

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

Release builds enable R8 and resource shrinking:

```bash
./gradlew assembleRelease
```

### Signing a release

The Gradle build reads signing material from environment variables. Without them
it produces an unsigned release APK.

| Variable | Purpose |
| --- | --- |
| `WATCHLINK_KEYSTORE_PATH` | Absolute path to the JKS/PKCS12 keystore |
| `WATCHLINK_KEYSTORE_PASSWORD` | Keystore password |
| `WATCHLINK_KEY_ALIAS` | Key alias (defaults to `watchlink`) |
| `WATCHLINK_KEY_PASSWORD` | Key password (defaults to the keystore password) |

Create a keystore once and back it up somewhere safe. Losing it prevents updates
to an installed release build.

```bash
keytool -genkeypair -v \
  -keystore watchlink-release.jks \
  -alias watchlink \
  -keyalg RSA -keysize 4096 -validity 10000

base64 -w0 watchlink-release.jks > keystore.b64
gh secret set WATCHLINK_KEYSTORE_BASE64 < keystore.b64
gh secret set WATCHLINK_KEYSTORE_PASSWORD
gh secret set WATCHLINK_KEY_ALIAS --body watchlink
gh secret set WATCHLINK_KEY_PASSWORD
```

Never commit the keystore or its passwords. `.gitignore` already excludes them.

## How it works

```
app/src/main/java/dev/cococopi/watchlink/
├── MainActivity.kt              Edge-to-edge Compose host
├── WatchLinkApp.kt              Navigation, tabs, detail routing
├── ble/
│   ├── AppleAdvertisementParser.kt  Continuity type decoding
│   ├── BleEnvironment.kt        Capability and permission snapshot
│   ├── BlePermissions.kt        Android 12+ / legacy permission rules
│   ├── BleScanner.kt            One-at-a-time LE scan wrapper
│   ├── GattExplorer.kt          Connection, discovery, serialised reads
│   └── GattNames.kt             Bluetooth SIG name tables
├── model/Models.kt              Immutable state and UI models
├── ui/
│   ├── ScanViewModel.kt         Scanning, GATT, bonding, logging
│   ├── components/              Shared Compose components
│   ├── screens/                 Scan, device detail, guide, log
│   └── theme/                   Material 3 colour and type system
└── util/Hex.kt                  Locale-stable hex formatting
```

Flow:

1. `ScanViewModel.startScan()` checks BLE support, permissions and the adapter
   state, then starts a 20-second low-latency scan.
2. Every `ScanResult` is de-duplicated by address. Manufacturer data is parsed
   and the list is sorted by name match, Apple data, RSSI and address.
3. Selecting a device stops the scan. **Connect & inspect** opens a GATT link,
   discovers services, then reads Device Information characteristics serially
   (GATT permits only one outstanding operation).
4. **BLE bond** registers a `ACTION_BOND_STATE_CHANGED` receiver and calls
   `createBond()`. The UI shows the real outcome.
5. Every meaningful event is appended to an in-memory log capped at 300 entries.

## Permissions

| Android version | Permission | Why |
| --- | --- | --- |
| 12+ | `BLUETOOTH_SCAN` (with `neverForLocation`) | Discover BLE advertisements without location access |
| 12+ | `BLUETOOTH_CONNECT` | Read device details, connect GATT, bond |
| 8–11 | `ACCESS_FINE_LOCATION` | Required by the platform for BLE scan results |
| 8–11 | `BLUETOOTH`, `BLUETOOTH_ADMIN` | Install-time Bluetooth access |

On Android 11 and lower the system location toggle must also be on; the app
detects this and links to the setting. No internet permission is declared.

## Testing

Unit tests cover advertisement parsing, company-ID filtering and hex formatting:

```bash
./gradlew testDebugUnitTest
```

CI additionally runs `lintDebug` and builds both debug and release variants on
every push and pull request.

Manual BLE checklist:

1. Toggle Bluetooth off/on and verify the readiness card updates on resume.
2. Deny the permission, then grant it from system settings and rescan.
3. Scan with an Apple device nearby; confirm manufacturer data and type label.
4. Connect to a peripheral that exposes Device Information and confirm reads.
5. Attempt a bond against a non-Apple peripheral to exercise success and failure
   paths without involving a watch.

## Limitations

- Apple does not document Continuity payloads. Type labels follow the
  community-documented protocol; payload bytes are always shown raw.
- Apple Watch usually refuses GATT access until it is paired with an iPhone, and
  may drop the link during discovery. GATT status 133 is a common Android stack
  failure and is reported as such.
- Advertised names are often absent and can be spoofed. The **WATCH NAME** badge
  is a heuristic, not device attestation.
- Private BLE addresses rotate. Do not treat an address as a stable identity.
- A successful Android bond does not grant watchOS access.

Use WatchLink only on hardware you own or are authorised to service. Do not use
it to bypass activation locks.

## Privacy

WatchLink has no network permission, no analytics, no accounts and no on-disk
storage. Scan results, GATT values and logs stay in memory and disappear when the
process ends.

## Trademarks

Apple Watch and watchOS are trademarks of Apple Inc. WatchLink is an independent
diagnostic tool and is not affiliated with, endorsed by or sponsored by Apple.

## License

Apache License 2.0. See [LICENSE](LICENSE).
