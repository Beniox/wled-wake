<p align="center">
  <img src="docs/images/icon.svg" alt="WLED Wake icon" width="96" height="96">
</p>

<h1 align="center">WLED Wake</h1>

**Wake up to light, not just noise.** When your phone's alarm rings, WLED Wake turns on your WLED lights. If you like, they can also fade in like a sunrise before the alarm goes off.

<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22io.github.beniox.wledwake%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2FBeniox%2Fwled-wake%22%2C%22author%22%3A%22Beniox%22%2C%22name%22%3A%22WLED%20Wake%22%7D"><img src="docs/images/badge-obtainium.png" alt="Get it on Obtainium" width="200" height="60"></a>
</p>

<p align="center">
  <img src="docs/images/main-screen-light.png" alt="Main screen: Alarm lights on, next alarm Thursday 06:30, sunrise 20 minutes before, two lights set up" width="280" height="622">
  &nbsp;&nbsp;
  <img src="docs/images/main-screen-dark.png" alt="The same screen in dark mode" width="280" height="622">
</p>

## The problem

Waking up in a dark room is hard, especially in winter. WLED lights can wake you gently, but on their own they don't know when your alarm is set. A timer on the light has to be changed every time your alarm changes, and smart-home setups need extra hardware and accounts.

## What it does

- **Lights on when the alarm rings.** It works with the alarm you already use (Samsung Clock, Google Clock or another clock app) and keeps working while the phone is locked.
- **Optional sunrise.** The lights slowly brighten 5 to 60 minutes before the alarm.
- **Your look.** You choose a WLED preset and brightness for each light, and can use up to four lights.
- **Easy setup.** The app finds WLED lights on your Wi-Fi by itself.
- **Private.** Everything stays on your phone and your home network: no account, no cloud, no ads, no tracking.

The app doesn't replace your alarm clock and never changes your alarms. It only reacts when they ring.

## What you need

- An Android phone with Android 9 or newer.
- A light running [WLED](https://kno.wled.ge/), on the same Wi-Fi as the phone.

## Getting started

1. **Install the app.** Tap **Get it on Obtainium** at the top, so you also get updates automatically. Or download the APK from the [latest release](https://github.com/Beniox/wled-wake/releases/latest). There is no Play Store version yet.
2. **Allow alarm detection.** Tap **Allow** and switch the app on. This lets it notice when your alarm rings. If the switch is greyed out, open App info for the app, tap ⋮ → **Allow restricted settings**, and try again.
3. **Add a light.** Tap **Add light** and pick your light from the list. Tap the light to choose a preset and brightness, and use **Preview on light** to see how it will look.
4. **Turn on Alarm lights.** Set **Sunrise** too if you want the lights to fade in.

**Tip:** under **Battery**, set the app to _Unrestricted_ so the phone doesn't put it to sleep before your alarm.

## Good to know

- This is an early, experimental app. It has been tested with Samsung Clock on a Galaxy S24. Google Clock and other clock apps should work, but haven't been tried on a phone yet.
- The lights stay on after you dismiss the alarm.
- If the phone's battery saver force-closes the app, it can miss an alarm. The _Unrestricted_ setting above helps.

## Disclaimer

**Not affiliated with WLED.** WLED Wake is an independent project. It is not made, endorsed or supported by the [WLED project](https://github.com/wled/WLED) or its developers. "WLED" is used only to say which lights the app works with. Please don't report problems with this app to the WLED project.

**Built with AI.** Much of this app's code and documentation was written with the help of an AI coding assistant, under the direction of the maintainer and tested on real devices. Like any software, it may contain mistakes. Please report anything that doesn't work as described.

**No warranty.** Use the app at your own risk. Don't rely on it as your only way to wake up: your phone's alarm keeps ringing as usual, and the lights are an extra.

## License

Released under the [MIT License](LICENSE).

## More

- [Developer notes](docs/development.md): building, tests, permissions, privacy details and known limitations
- [Alarm detection notes](docs/alarm-detection.md)
- [Compatibility checks](docs/alarm-compatibility.md)
