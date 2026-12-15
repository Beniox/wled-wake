# WLED Alarm Sync

WLED Alarm Sync is a small Android app that aims to turn on a WLED light when Samsung Clock rings. It uses the phone's existing alarm and talks directly to WLED over the local network.

## Status

This is a proof of concept. The app can store one WLED address and brightness, test the connection, request notification access, and respond to a narrowly classified Samsung Clock notification. A Galaxy S24 turned on WLED with the screen on and with the screen off.

The detector listens for a Samsung Clock notification marked as an alarm. It looks for a full-screen intent or the firing channel and alarm group observed on the Galaxy S24. The exact notification fields may differ by device or Clock version. See [the detection notes](docs/alarm-detection.md).

## Requirements and installation

- Android 9 or newer; Samsung Clock is the only configured alarm source.
- One WLED device reachable by private IPv4 address or `.local` hostname on the same local network. The app uses WLED's JSON API over HTTP.
- JDK 17 or newer and an Android SDK with API 36 to build.

Build with `./gradlew assembleDebug` and install `app/build/outputs/apk/debug/app-debug.apk` using Android Studio or `adb install -r app/build/outputs/apk/debug/app-debug.apk`. There is no release package yet.

Enter the WLED address, choose brightness, and tap **Test connection**. Open notification access settings and enable **Samsung alarm detection**, then return to the app and turn on **Alarm synchronization**. The UI can be closed afterward. Test with a real alarm while keeping your usual alarm sound enabled.

## Permissions and privacy

Notification access lets the app observe notifications. The service processes only Samsung Clock. It keeps the last event's timestamp, classification metadata and execution result on the phone for diagnosis. It stores no notification text. Internet access is used only for the configured WLED address. There are no accounts, analytics, ads, backend or cloud calls.

WLED's local API uses unencrypted HTTP. Use a trusted local network. The app does not turn the light off when an alarm is dismissed.

Android's wake lock permission lets the app keep the CPU awake briefly while sending the WLED command. The screen can stay off.

## Limitations

Compatibility across Samsung models, battery management, snooze and timer separation still need physical testing. Notification access can be revoked, and Samsung deep sleep or an Android force-stop can prevent background delivery. A repeated notification is suppressed for two minutes; a quick snooze may therefore be missed. Network failures are reported locally and are not retried. Only private IPv4 addresses and `.local` hostnames are accepted; IPv6, custom ports, presets and discovery are not implemented.

The manual test procedure is in [the detection notes](docs/alarm-detection.md). Contributions with redacted notification metadata from real Samsung devices are especially useful. Include the device, Android, One UI and Clock versions and the observed alarm and timer behavior. Please do not include notification text or personal alarm labels.
