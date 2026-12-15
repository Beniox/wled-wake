# WLED Alarm Sync

WLED Alarm Sync is a small Android app that turns on WLED lights when Samsung Clock rings. It uses the phone's existing alarm and talks directly to WLED over the local network.

## Status

This is an experimental app. It supports up to four WLED controllers, each with its own brightness and optional saved preset. A Galaxy S24 turned on WLED with the screen on and with the screen off during earlier testing.

The detector listens for a Samsung Clock notification marked as an alarm. It looks for a full-screen intent or the firing channel and alarm group observed on the Galaxy S24. The exact notification fields may differ by device or Clock version. See [the detection notes](docs/alarm-detection.md).

## Requirements and installation

- Android 9 or newer; Samsung Clock is the only configured alarm source.
- At least one WLED device reachable by private IPv4 address or `.local` hostname on the same local network. The app uses WLED's JSON API over HTTP.
- JDK 17 or newer and an Android SDK with API 36 to build.

Build with `./gradlew assembleDebug` and install `app/build/outputs/apk/debug/app-debug.apk` using Android Studio or `adb install -r app/build/outputs/apk/debug/app-debug.apk`. There is no release package yet.

The main screen walks through setup as numbered steps. The card at the top says what is still missing and holds the **Alarm lights** switch, which can be turned on once setup is complete.

1. **Allow alarm detection:** tap **Open notification access** and enable WLED Alarm Sync (listed as **Samsung alarm detection**) in Android settings, then return to the app.
2. **Choose your lights:** type the light's address, or tap **Search for lights** and pick a result. The app checks the connection automatically and shows whether the light is reachable. Under **When an alarm rings**, choose what the light shows: a saved preset, or **Last used colors and effect** to keep its current look, and set the brightness. **Try it now** sends exactly the command an alarm would. Tap **Add another light** for up to four lights; tap a collapsed light to edit it. If you choose a saved preset, the app applies your brightness after WLED confirms the preset is active.
3. **Keep alarms reliable (recommended):** check in the phone's battery settings that the app is not listed under Sleeping apps or Deep sleeping apps.

Then switch on **Alarm lights**. Close the app and test with Samsung Clock, first with the screen on and then with the phone locked and the screen off. The ⋮ menu has **Diagnostics**, with each light's last alarm result and the permission status, and **Appearance** to follow the phone's theme or set Light or Dark. The app sends commands in parallel, so an unreachable light does not hold up the others.

## Permissions and privacy

Notification access lets the app observe notifications. The service processes only Samsung Clock. It keeps the last event's timestamp, classification metadata and execution result on the phone for diagnosis. It stores no notification text. Network access is used for local discovery and WLED requests. There are no accounts, analytics, ads, backend or cloud calls.

WLED's local API uses unencrypted HTTP. Use a trusted local network. The app does not turn the light off when an alarm is dismissed.

Android's wake lock permission lets the app keep the CPU awake briefly while sending the WLED command. The app uses Wi-Fi multicast permission during discovery on Android versions that need it.

## Limitations

Compatibility across Samsung models, battery management, snooze and timer separation still need physical testing. Notification access can be revoked, and Samsung deep sleep or an Android force-stop can prevent background delivery. A repeated notification is suppressed for two minutes, so a quick snooze may be missed. Network failures are reported locally without a retry.

Discovery only lists controllers advertising WLED over mDNS on the default HTTP port. It saves the selected private IPv4 address, so rerun discovery if the router assigns a new address. Manual entry also accepts `.local` hostnames. Some routers block mDNS across Wi-Fi networks. An alarm skips blanks and invalid addresses and acts once per distinct address. If you enter one controller under both its IP and its hostname, those entries are treated separately.

See the [compatibility test matrix](docs/alarm-compatibility.md) and [detection notes](docs/alarm-detection.md). When reporting results, include the device, Android, One UI and Clock versions and the observed alarm and timer behavior. Omit notification text and personal alarm labels.
