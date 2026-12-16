# WLED Alarm Sync

WLED Alarm Sync is a small Android app that turns on WLED lights when your alarm app rings: Samsung Clock, Google Clock or another clock app you select. It uses the phone's existing alarm and talks directly to WLED over the local network.

## Status

This is an experimental app. It supports up to four WLED controllers, each with its own brightness and optional saved preset. A Galaxy S24 turned on WLED with the screen on and with the screen off during earlier testing.

The detector listens only to the alarm apps selected under **Setup → Alarm apps** (Samsung Clock and Google Clock by default). A ringing alarm is a notification marked as an alarm that opens full screen; for Samsung Clock, the firing channel and alarm group observed on Samsung phones also count. Only Samsung Clock has been tested on a phone so far. The exact notification fields may differ by device or Clock version. See [the detection notes](docs/alarm-detection.md).

## Requirements and installation

- Android 9 or newer. Samsung Clock is tested; Google Clock and other clock apps are supported but not yet tested on a phone.
- At least one WLED device reachable by private IPv4 address or `.local` hostname on the same local network. The app uses WLED's JSON API over HTTP.
- JDK 17 or newer and an Android SDK with API 36 to build.

For local development, build with `./gradlew assembleDebug` and install `app/build/outputs/apk/debug/app-debug.apk`.

For a smaller local install, run `./gradlew assembleRelease -PlocalRelease=true`, then `adb install -r app/build/outputs/apk/release/app-release.apk`. This signs the optimized APK with this machine’s debug key so it can update a build installed with the same key. For distribution, build without `localRelease` and sign the APK with a release key.

1. If the red **Alarm detection not allowed** banner shows, tap **Allow** and enable WLED Alarm Sync (listed as **Alarm detection**) in Android settings. On Android 11 and newer this opens the app's own switch. If the switch is greyed out, Android 13+ is blocking it for an app installed from an APK: open App info, tap ⋮ → **Allow restricted settings**, then try again.
2. Tap **Add light**. The app searches the Wi-Fi for WLED lights; tap one to add it, or type its address. Lights are listed by the name configured in WLED, with the address below. Up to four lights are supported.
3. In the light’s sheet, choose a **Preset** and set **Brightness**. **Keep current look** leaves the light’s colors and effects in place. **Preview on light** applies the displayed settings immediately. Tap **Done**, or just close the sheet, to keep them for the next alarm.
4. Switch on **Alarm lights**. Below it, the app shows the next alarm of a selected alarm app when Android reports one. It can be switched on once detection is allowed and a light is added.

**Sunrise** (in the same card) starts WLED's built-in sunrise effect 10 to 60 minutes before the next alarm of a selected alarm app. The light fades from dark red to your brightness, and your chosen effect is applied when the alarm rings. It needs Android's **Alarms & reminders** permission; picking a length opens that screen. The card shows when the next sunrise starts, so you can see whether one is scheduled.

Under **Setup**, **Alarm apps** lists the installed clock apps; tick every app whose alarms should turn on the lights. Tap **Battery** and set the app to Unrestricted so Samsung does not put it to sleep. Close the app and test with Samsung Clock, first with the screen on and then with the phone locked and the screen off. The ⋮ menu has **Diagnostics**, with the last alarm and sunrise result per light, and **Appearance**. If **Alarm lights** can't be switched on yet, tapping it says what is missing. The app sends commands in parallel, so an unreachable light does not hold up the others.

## Permissions and privacy

Notification access lets the app observe notifications. The service processes only the selected alarm apps and drops every other notification unread. To list clock apps, the app can see only apps that accept Android's standard "set an alarm" request. It keeps the last event's timestamp, classification metadata and execution result on the phone for diagnosis. It stores no notification text. Names reported by lights and presets are cut to 64 characters, and WLED responses over 256 KB are rejected. Network access is used for local discovery and WLED requests. There are no accounts, analytics, ads, backend or cloud calls.

WLED's local API uses unencrypted HTTP. Use a trusted local network. The app does not turn the light off when an alarm is dismissed.

Android's wake lock permission lets the app keep the CPU awake briefly while sending the WLED command. The app uses Wi-Fi multicast permission during discovery on Android versions that need it.

## Limitations

Compatibility across Samsung models, battery management, snooze and timer separation still need physical testing. Notification access can be revoked, and Samsung deep sleep or an Android force-stop can prevent background delivery. A repeated notification is suppressed for two minutes, so a quick snooze may be missed. Network failures are reported locally without a retry.

Discovery only lists controllers advertising WLED over mDNS on the default HTTP port. It saves the selected private IPv4 address, so rerun discovery if the router assigns a new address. Manual entry also accepts `.local` hostnames. Some routers block mDNS across Wi-Fi networks. An alarm skips blanks and invalid addresses and acts once per distinct address. If you enter one controller under both its IP and its hostname, those entries are treated separately.

See the [compatibility test matrix](docs/alarm-compatibility.md) and [detection notes](docs/alarm-detection.md). When reporting results, include the device, Android, One UI and Clock versions and the observed alarm and timer behavior. Omit notification text and personal alarm labels.

## Tests

Unit tests run with `./gradlew testDebugUnitTest`. Compose UI tests live in `app/src/androidTest` and run with `./gradlew connectedDebugAndroidTest`. Run them on an emulator, not on your own phone: the task reinstalls the app and clears its settings.
