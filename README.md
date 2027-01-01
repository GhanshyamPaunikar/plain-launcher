<p align="center"><img src="docs/banner.png" alt="Plain: a home screen that makes your phone boring again, shown in four of its themes." width="100%"></p>

<p align="center">
  <a href="../../releases/latest/download/Plain.apk"><b>Download the APK</b></a> &nbsp;·&nbsp;
  <a href="#install">Install</a> &nbsp;·&nbsp;
  <a href="#buttons">Buttons</a> &nbsp;·&nbsp;
  <a href="#before-you-turn-on-strict-mode">Strict mode</a> &nbsp;·&nbsp;
  <a href="#build">Build it yourself</a>
</p>

Plain is an Android home screen for people who want their smartphone to act more like a dumb phone. All your apps still work. They just stop pulling at you. It starts as a short list of words, and you can change every part of it.

## Make it yours

<img src="docs/themes.png" alt="Six home pages: Plain, Paper, Handset, Terminal, Ink and Clay" width="100%">

- **Ten themes**, or your own colours. On Android 12 and newer it can match your phone.
- **Eight fonts**, from light to typewriter to pixels.
- **Eight drawn wallpapers** that take on the theme's colours, or your own photo.
- **Your layout:** left, centre or right, three clock styles, size, spacing and letters, and which lines show at all.
- **Anything can be a line on the home page:** an app, a chat or playlist inside an app, someone to call, the torch, a timer.

Hold an empty part of the home page to change things. Hold a name to rename, move or remove it.

## Buttons

<img src="docs/buttons.png" alt="The page for choosing what each button does" width="30%" align="right">

Each of these can open an app, call someone, or do one of more than 20 things such as the torch, the camera, play or pause, locking the phone or Do Not Disturb.

| | |
|---|---|
| **Volume up and down** | Press, press twice, or hold, while the screen is on |
| **Power** | Press twice, or hold |
| **Sound switch** | Going to ring, vibrate or silent, from an alert slider or the volume panel |
| **Home page** | Swipe up, down, left or right, double tap, or press Home again |
| **Lock screen** | Two corners |

Android doesn't let any app change a single press of the power button. Calls, alarms and the camera always keep the normal volume buttons.

<br clear="right">

## Use your phone less

- **Daily limits** for any app. The website counts too, in Chrome, Brave, Edge, Firefox, Samsung Internet and similar browsers.
- **Walk for more.** Reach your step goal and every limit gets longer for the day.
- **Black and white.** The whole phone goes grey except the apps you choose, and anything using the camera. This one needs a computer once, see below.
- **Breathing exercise**, with a vibration that grows as you breathe in and fades as you breathe out.
- **Strict mode** stops you from undoing all this in a weak moment.

<p align="center"><img src="docs/breathe.svg" alt="A circle that grows for 4 seconds, holds for 4 and shrinks for 6" width="70%"></p>

**No internet permission.** Everything Plain remembers stays on the phone.

## Install

It needs Android 10 or newer.

1. Download [`Plain.apk`](../../releases/latest/download/Plain.apk) and open it on the phone.
2. Open Plain and follow the five short steps.

Buttons, limits and the lock screen need Plain switched on in Android's Accessibility settings. Plain explains why before it asks. On Android 13 or newer you may first need App info → ⋮ → **Allow restricted settings**.

**For black and white**, turn on USB debugging, connect the phone to a computer with [adb](https://developer.android.com/tools/adb), and run this once:

```bash
adb shell pm grant local.plain android.permission.WRITE_SECURE_SETTINGS
```

**Coming from Plain 3?** Install it over the old one. Your home page, colour apps, Instagram limit, slider and power button carry on as they were.

### On OnePlus phones

Plain finds these by itself: **Zen Mode** as something any button can start, an on and off switch for your next alarm, and the weather from OnePlus's own app.

## Before you turn on Strict mode

<img src="docs/way-out.png" alt="You ask, Strict mode stays on for 24 hours, switches off for 30 minutes, then comes back by itself" width="100%">

Strict mode is off until you turn it on, and it is meant to be hard to undo. While it's on:

- Limits can only get shorter, and no more apps can be given colour.
- Plain can't be uninstalled, and the Settings pages that could disable it close by themselves. That includes the whole **Device admin apps** list.
- With the black and white permission, automatic date and time stay on too.
- The way out is **Plain settings** → **Strict mode** → **Start the 24 hours**. It then switches off for 30 minutes. To stop for good, choose **Turn it off for good** in that window.

It was made on a OnePlus 7T with Android 12. Other phones draw their Settings pages differently, so the guard may have gaps there. Safe mode and a factory reset get around it on every phone. If you build Plain yourself, setting `ENABLED = false` in `Strict.java` and installing that build over the old one releases everything at once. This only works with the key that signed the installed copy, so it is not a way out if you installed the APK from Releases.

## Build

No Gradle. You need JDK 17 or newer and the Android command-line tools with `platforms;android-34` and `build-tools;35.0.0`, on a Mac or Linux. Set `ANDROID_HOME` if they aren't where Homebrew puts them.

```bash
./build.sh
```

This runs the checks in `test/`, then builds and signs `Plain.apk`. The first build creates your own `signing.keystore`. Keep it safe and private: updates only install over a copy signed with the same key.

`./build.sh preview` makes `Plain-preview.apk`, which installs next to the real one.

| Where | What |
|---|---|
| `src/local/plain/rules/` | Limits, steps, button timing, colours: plain Java, checked on every build |
| `Actions.java`, `Triggers.java` | Everything Plain can do, and everything that can start it |
| `Look.java`, `Wall.java`, `HomeView.java` | Themes, wallpapers and the home page |
| `GuardService.java` | The accessibility service: buttons, colour, limits |
| `OnePlus.java` | The only code for one brand of phone |

The pixel font is [VT323](https://github.com/google/fonts/tree/main/ofl/vt323) under the SIL Open Font Licence.
