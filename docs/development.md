# Development notes

Technical details that used to live in the README. Development rules are in [AGENTS.md](../AGENTS.md).

## Build and install

You need JDK 17 or newer and an Android SDK with API 36.

- Debug build: `./gradlew assembleDebug`, then install `app/build/outputs/apk/debug/app-debug.apk`.
- Smaller local install: `./gradlew assembleRelease -PlocalRelease=true`, then `adb install -r app/build/outputs/apk/release/app-release.apk`. This signs the optimized APK with this machine's debug key, so it can update a build installed with the same key.
- Releases: built, signed and published by GitHub Actions when a version tag is pushed. See [releasing.md](releasing.md).

## Tests

- Unit tests: `./gradlew testDebugUnitTest`.
- Compose UI tests live in `app/src/androidTest` and run with `./gradlew connectedDebugAndroidTest`. Run them on an emulator, not on your own phone: the task reinstalls the app and clears its settings.
- Static checks: `./gradlew lintDebug detekt ktlintCheck`.

## How alarm detection works

The app uses Android notification access. It listens only to the alarm apps selected under **Setup → Alarm apps** (Samsung Clock and Google Clock by default).

- A ringing alarm is a notification marked as an alarm that opens full screen.
- For Samsung Clock, the firing channel and alarm group observed on Samsung phones also count.
- Only Samsung Clock has been tested on a phone so far. The exact notification fields may differ by device or Clock version.

See the [detection notes](alarm-detection.md) and the [compatibility test matrix](alarm-compatibility.md).

## WLED

- The app uses WLED's JSON API over plain HTTP, to a private IPv4 address or a `.local` hostname.
- Up to four lights, each with its own brightness and optional preset.
- Commands go to all lights in parallel, so an unreachable light does not hold up the others.
- Sunrise uses WLED's nightlight in sunrise mode, started 5 to 60 minutes before the next alarm. It needs Android's **Alarms & reminders** permission.

## Permissions and privacy

- **Notification access:** the service processes only the selected alarm apps and drops every other notification unread. It stores no notification text. It keeps the last event's timestamp, classification metadata and result on the phone for Diagnostics.
- **Package visibility:** to list clock apps, the app can see only apps that accept Android's standard "set an alarm" request.
- **Network:** local discovery and WLED requests only. There are no accounts, analytics, ads, backend or cloud calls.
- **Wake lock:** keeps the CPU awake briefly while sending the WLED command.
- **Wi-Fi multicast:** used during discovery on Android versions that need it.
- **Input limits:** names reported by lights and presets are cut to 64 characters, and WLED responses over 256 KB are rejected.
- WLED's local API is unencrypted HTTP, so use a trusted local network.
- On Android 13 and newer, apps installed from an APK need **Allow restricted settings** (App info → ⋮) before notification access can be switched on.

## Limitations

- Compatibility across Samsung models, battery management, snooze and timer separation still need physical testing.
- Notification access can be revoked. Samsung deep sleep or an Android force-stop can prevent background delivery.
- A repeated notification is suppressed for two minutes, so a quick snooze may be missed.
- Network failures are reported locally without a retry.
- The app does not turn the light off when an alarm is dismissed.
- Discovery only lists lights advertising WLED over mDNS on the default HTTP port. It saves the private IPv4 address, so search again if the router assigns a new one. Some routers block mDNS across Wi-Fi networks.
- An alarm skips blank and invalid addresses and acts once per distinct address. One light entered under both its IP and its hostname counts as two.

## Reporting test results

Include the device, Android, One UI and Clock versions, and the observed alarm and timer behavior. Leave out notification text and personal alarm labels.
