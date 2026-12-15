# WLED Alarm Sync

WLED Alarm Sync is a small Android app that aims to turn on a WLED light when Samsung Clock rings. It uses the phone's existing alarm and talks directly to WLED over the local network.

## Status

This is an experimental app. It can find one WLED device on your local network, test the connection, and choose a brightness or a saved preset. A Galaxy S24 turned on WLED with the screen on and with the screen off during earlier testing.

The detector listens for a Samsung Clock notification marked as an alarm. It looks for a full-screen intent or the firing channel and alarm group observed on the Galaxy S24. The exact notification fields may differ by device or Clock version. See [the detection notes](docs/alarm-detection.md).

## Requirements and installation

- Android 9 or newer; Samsung Clock is the only configured alarm source.
- One WLED device reachable by private IPv4 address or `.local` hostname on the same local network. The app uses WLED's JSON API over HTTP.
- JDK 17 or newer and an Android SDK with API 36 to build.

Build with `./gradlew assembleDebug` and install `app/build/outputs/apk/debug/app-debug.apk` using Android Studio or `adb install -r app/build/outputs/apk/debug/app-debug.apk`. There is no release package yet.

1. Tap **Find WLED devices** and select a controller, or enter its address. Tap **Test connection** to check that it responds.
2. Set brightness, or open **Alarm action** to load and choose a saved preset. WLED applies the preset as saved, including any brightness or power settings it contains.
3. Tap **Grant notification access** and enable **Samsung alarm detection** in Android settings. Return to the app and enable **Turn on WLED when an alarm rings** at the top.
4. Close the app and test with Samsung Clock, first with the screen on and then with the phone locked and the screen off. Open **Diagnostics** for the latest alarm result.

## Permissions and privacy

Notification access lets the app observe notifications. The service processes only Samsung Clock. It keeps the last event's timestamp, classification metadata and execution result on the phone for diagnosis. It stores no notification text. Internet access is used only for the configured WLED address. There are no accounts, analytics, ads, backend or cloud calls.

WLED's local API uses unencrypted HTTP. Use a trusted local network. The app does not turn the light off when an alarm is dismissed.

Android's wake lock permission lets the app keep the CPU awake briefly while sending the WLED command. The app uses Wi-Fi multicast permission during discovery on Android versions that need it.

## Limitations

Compatibility across Samsung models, battery management, snooze and timer separation still need physical testing. Notification access can be revoked, and Samsung deep sleep or an Android force-stop can prevent background delivery. A repeated notification is suppressed for two minutes, so a quick snooze may be missed. Network failures are reported locally without a retry.

Discovery only lists controllers advertising WLED over mDNS on the default HTTP port. It saves the selected private IPv4 address, so rerun discovery if the router assigns a new address. Manual entry also accepts `.local` hostnames. Some routers block mDNS across Wi-Fi networks.

See the [compatibility test matrix](docs/alarm-compatibility.md) and [detection notes](docs/alarm-detection.md). When reporting results, include the device, Android, One UI and Clock versions and the observed alarm and timer behavior. Omit notification text and personal alarm labels.
