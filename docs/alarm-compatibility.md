# Compatibility checks

The Galaxy S24 (SM-S921B) turned on a physical WLED light with the screen on and again with the screen off in user tests of the proof of concept. The phone reported Android 17, One UI build value 90000 and Samsung Clock 12.6.06.2. The WLED firmware version was not captured for those tests.

On the same phone, the Phase 2 build discovered two controllers, passed the connection check against the configured controller, and opened its list of saved presets. The connection check preserved the earlier screen-off alarm result. A fresh alarm with the new build and physical activation of a selected preset remain unverified.

On the Galaxy S24, the Phase 3 build showed two configured controllers and kept the alarm switch enabled. A real alarm with the screen on produced a successful WLED response from both controllers. The two-controller screen-off test and the case with one controller offline still need a device check.

Discovery uses [Android Network Service Discovery](https://developer.android.com/reference/android/net/nsd/NsdManager) and the [service advertised by WLED](https://github.com/wled/WLED/blob/main/wled00/wled.cpp). Preset names come from [WLED's preset catalog](https://kno.wled.ge/features/presets/#obtaining-preset-list).

## Repeat on each device

Record the phone model, Android and One UI versions, Clock version, WLED firmware, network setup, and any battery restrictions. Start with a preset that visibly turns on the light or a brightness setting you can distinguish from its current state.

| Case | Expected observation |
| --- | --- |
| Open the app with notification access denied | A red banner with **Allow** opens Android settings. An existing sync configuration can still be switched off. |
| Return after granting notification access | The banner disappears and **Setup** shows Alarm detection as allowed. Diagnostics shows the permission status. |
| Select Dark or Light, then reopen the app | The choice persists and the app controls, menus, dialogs and system bar icons remain legible. System follows the phone's theme. |
| Tap **Add light** with a WLED controller advertising mDNS | Searching starts automatically. The controller appears by name and is added with one tap. A network without a discoverable controller still offers manual entry. |
| Open **Preset**, choose a preset, change brightness, and tap **Done** (or swipe the sheet away) | The Lights list shows the saved preset and brightness. When an alarm rings, WLED uses the preset's colors and effects and the app's brightness. **Keep current look** changes brightness while leaving current colors and effects in place. |
| Upgrade with one configured controller, then add a second | The first light keeps its address, brightness or preset, and the global alarm switch retains its state. Choose a different look for the second light and verify both settings after reopening. |
| With two configured controllers, ring a screen-off alarm | Each reachable controller applies its own action. Repeat with one controller disconnected. Diagnostics shows the outcome for each configured address that was attempted. |
| Schedule, edit, disable or delete an alarm | The light stays unchanged. The next alarm under **Alarm lights** updates while the app is open. |
| Ring an alarm with the screen on, then with the phone locked and screen off | The chosen brightness or preset applies once per alarm. Separate the two tests by more than two minutes. |
| Run a Samsung Clock timer to completion | The light stays unchanged. |
| Open Diagnostics after the connection check or **Preview on light** | The dialog shows the previous alarm result. The connection and test results stay in the light sheet. |
| Change the preset or brightness and tap **Preview on light**, then dismiss the sheet | The light shows the preview immediately. The changes are kept for the alarm, as with **Done**. |
| Choose a sunrise length without Alarms & reminders permission | Android's permission screen opens. Until it is granted, the card shows **Needs alarm permission**. |
| Set a 10 minute sunrise for an alarm 15 minutes away, lock the phone, screen off | The card shows the start time. The light switches to WLED's sunrise effect at that time and reaches the set brightness at the alarm. At ring time the chosen preset or brightness applies. Diagnostics shows **Last sunrise** with the result per light. |
| Move or delete the alarm in Samsung Clock after a sunrise is planned, with the app closed | No sunrise at the old time. Record whether the new time was picked up without opening the app. |
| Reboot with a sunrise planned | The sunrise still starts (after the first unlock). |
| Disconnect WLED from the network and ring an alarm | The app records the failure and leaves the light unchanged if WLED comes back later. |
| Repeat after reboot, removal from recents, battery saver and long idle | Record delivery and WLED behavior for each condition. Test after the first unlock following reboot. |

Use the alarm event and result shown in the app to report ambiguous cases. Include whether the screen was off and whether the light changed during the alarm. Omit notification text and personal alarm labels.
