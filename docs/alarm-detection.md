# Alarm detection decision

This is an experimental Samsung Clock integration. A physical Galaxy S24 (SM-S921B, Android 17, One UI build value 90000, Samsung Clock 12.6.06.2) delivered a ringing notification with category `alarm` and no full-screen intent. The original filter ignored it. The revised filter activated WLED in a screen-on test. In the first screen-off test, the app claimed the event, but a repost replaced the original execution result in diagnostics. The user confirmed that a subsequent screen-off alarm activated WLED after the wake lock and diagnostic update. Long idle periods and battery restrictions still need separate testing.

## Available signals

- [`AlarmManager.getNextAlarmClock()`](https://developer.android.com/reference/android/app/AlarmManager#getNextAlarmClock()) returns the next alarm scheduled through `setAlarmClock`. [`ACTION_NEXT_ALARM_CLOCK_CHANGED`](https://developer.android.com/reference/android/app/AlarmManager#ACTION_NEXT_ALARM_CLOCK_CHANGED) reports changes to that value. Neither says an alarm is ringing. Samsung Clock may use additional mechanisms, so a missing value cannot disprove an alarm.
- [`NotificationListenerService`](https://developer.android.com/reference/android/service/notification/NotificationListenerService) receives posted notifications when the user grants notification access. Android documents [full-screen intents](https://developer.android.com/reference/android/app/Notification.Builder#setFullScreenIntent(android.app.PendingIntent,%20boolean)) as a mechanism for urgent alarms and calls. The listener can inspect package, category and whether that intent exists. The platform does not promise that Samsung Clock supplies those fields consistently.
- Samsung [Modes and Routines](https://www.samsung.com/uk/support/mobile-devices/how-to-use-routines-on-your-samsung-galaxy-device/) is a user-facing automation tool. We found no documented public API that lets this app register a Samsung Clock ringing callback through it. It may become a manual fallback if a reliable explicit trigger can be configured, but it is not part of this proof of concept.
- An exported explicit intent or shortcut could be a future user-configured fallback. It would need a protected contract and an actual Samsung Routine action that invokes it. No such integration is assumed here.

We looked for existing open-source implementations documenting a stable Samsung Clock notification contract and found no dependable, versioned contract to reuse. The package name `com.sec.android.app.clockpackage` appears in [Samsung's published app lists](https://docs.samsungknox.com/CCMode/T870_Q.pdf), but that alone does not establish notification behavior.

## Selected probe

The listener only considers notifications from the alarm apps the user selected (default: Samsung Clock `com.sec.android.app.clockpackage` and Google Clock `com.google.android.deskclock`); all others are dropped before any field is read. For every selected app, an alarm-category post with a full-screen intent is a ringing alarm. In the AOSP clock this separates the ringing alarm (alarm category, full screen) from upcoming and snoozed alarms (event category), running timers (alarm category, not full screen) and expired timers (full screen, no category). Google Clock is closed source and other apps may differ; none has been tested on a phone. For Samsung Clock only, an alarm-category post also matches if it is ongoing and carries both a firing channel and the group `ALARM_GROUP_KEY`. Two firing channels are accepted: `notification_channel_firing_alarm_and_timer_in_dex` (Galaxy S24 sample) and `notification_channel_firing_alarm_and_timer` (seen on a second Samsung phone, where the alarm was ignored until this channel was added). The channel name mentions timers, so the fallback requires the alarm group as well. These Samsung identifiers are undocumented. Timer and upcoming alarm separation on the phone still needs to be checked. The detector reads metadata without inspecting notification text, actions or pending-intent contents.

For a candidate, the automation checks the persisted enabled flag and device addresses, drops posts more than 15 seconds old, claims the notification key for two minutes, then activates each distinct configured address in parallel. If a selected preset needs to be loaded, the app checks that WLED has applied it before it sends the power and brightness settings. Each addressed controller has its own diagnostic result. Reposts of the same key during that window are suppressed, including a quick snooze. A later snooze or next day's recurrence can trigger again. The key and claim time survive process recreation. A failed request is still claimed. The app makes no delayed retries. This limits duplicate actions without assuming a unique alarm identity across notification keys.

The listener is system-bound and works without the UI open when Android delivers events. It uses a partial wake lock only during a claimed WLED action, with an eight-second cap. Duplicate posts leave the first execution result intact. The result also records whether the device was interactive or idle at processing time. Android can delay or disconnect the listener under power restrictions. [Doze can suspend network access and ignore wake locks](https://developer.android.com/training/monitoring-device-state/doze-standby), and Samsung says [deep sleeping apps do not run in the background](https://www.samsung.com/uk/support/galaxy-battery/optimisation/). Force-stopping the app can prevent delivery until it is opened again.

## Privacy and permissions

Notification access is a broad Android permission. The service filters by package and records the last event's timestamp, category, flags used for classification, channel, group and result. It never stores notification text. `INTERNET` is required for direct WLED HTTP. WLED uses plain HTTP on the LAN, so Android cleartext traffic is enabled. The address parser accepts only private IPv4 addresses or `.local` names, but DNS and network routing still require trust in the local network.

## What physical testing must establish

Record device model, Android and One UI versions, Samsung Clock version, WLED firmware, notification access and battery settings. For each case, record the diagnostic fields, whether WLED changed state, and elapsed time:

1. Create, edit, disable and delete an alarm; confirm no light activation.
2. Ring an alarm with the screen unlocked, then locked and off.
3. Dismiss, snooze, ring again, and test a recurring alarm the next day.
4. Ring a timer; confirm it does not activate the light.
5. Repeat with the app backgrounded, removed from recents, after process recreation and after reboot.
6. Repeat with battery saver, Samsung sleeping/deep sleeping settings and Do Not Disturb.
7. Change an alarm shortly before it rings and cross a timezone or daylight-saving change if available.

If the ringing notification lacks the selected fields, do not broaden the classifier from guesswork. Capture only non-sensitive metadata and refine the rule against actual ringing and non-ringing samples.

## Next alarm display

The main screen shows the next alarm from [`AlarmManager.getNextAlarmClock()`](https://developer.android.com/reference/android/app/AlarmManager#getNextAlarmClock()). Android reports only the single next alarm clock across all apps. The app shows it only when the alarm's show intent was created by Samsung Clock (`PendingIntent.getCreatorPackage()`), so an earlier alarm from another app hides Samsung's next alarm. The time is a schedule for display only. Detection still relies on the ringing notification and does not use this value. Whether Samsung Clock always supplies a show intent is unverified.

## Sunrise before the alarm

The sunrise uses the next-alarm time above, so it has the same limits: it is only planned when Samsung Clock owns Android's next alarm clock. If another app's alarm is earlier, the sunrise is planned once that alarm has passed. An alarm from another app between the sunrise start and the Samsung alarm makes the sunrise skip. The app shows the planned start time, so a missing sunrise is visible in advance.

- **Timer:** one `setExactAndAllowWhileIdle` alarm, which needs the user-granted `SCHEDULE_EXACT_ALARM` permission on Android 12 and newer (not pre-granted for apps targeting API 33+). Without it, nothing is scheduled and the app shows a warning. `USE_EXACT_ALARM` is not used, because it is reserved for alarm-clock and calendar apps.
- **Re-planning:** after settings changes and on app start, on `BOOT_COMPLETED`, package update, time and time-zone changes, exact-alarm permission grant and `ACTION_NEXT_ALARM_CLOCK_CHANGED`. The `AlarmManager` reference says that last broadcast is "only sent to registered receivers", although it is on the implicit-broadcast exception list, so the manifest receiver may not get it. As a fallback, the notification listener re-plans when it connects and whenever a Samsung Clock notification is removed (for example after dismissing an alarm). An alarm edited in Samsung Clock while this app is closed may therefore only be picked up later; this needs device testing.
- **At start:** the receiver re-reads the settings and the next alarm and starts only if the alarm still matches the plan. A late timer gets a shorter sunrise that still ends at the alarm. Less than a minute left means no sunrise. Snoozes are not given a sunrise because their start time has already passed.
- **WLED command:** `{"on":false,"bri":B,"nl":{"on":true,"dur":M,"mode":3}}`. Per the WLED source (`wled00/led.cpp`, `json.cpp`), nightlight mode 3 switches to the Sunrise effect, runs a sunset instead if the light is on, and caps the effect at 60 minutes. `bri` is parsed before `on`, so this request stores B as the brightness the sunrise ends at while switching the light off first. The request also clears WLED's active preset, so the preset chosen for the alarm is applied when it rings. This is read from source and must be verified on hardware.
- **Network in Doze:** the docs promise a ~10 second power exemption when the timer fires, but they do not say whether network access is available then. This must be verified with the screen off.

