<p align="center"><img src="docs/banner.png" alt="Plain: a home screen that makes your phone boring again. Two phones show a black screen with a clock and a short list of app names, and the full app list." width="100%"></p>

<p align="center">
  <a href="../../releases/latest/download/Plain.apk"><b>Download the APK</b></a> &nbsp;·&nbsp;
  <a href="#install">Install</a> &nbsp;·&nbsp;
  <a href="#before-you-turn-on-strict-mode">Strict mode</a> &nbsp;·&nbsp;
  <a href="#build">Build it yourself</a>
</p>

Plain is an Android home screen for people who want their smartphone to act more like a dumb phone. All your apps still work. They just stop pulling at you.

<table>
  <tr>
    <td width="25%"><img src="docs/home.png" alt="Home screen with the time, date, weather, alarm and timer switches, and a list of app names"></td>
    <td width="25%"><img src="docs/apps.png" alt="The full app list with an A to Z strip on the right"></td>
    <td width="25%"><img src="docs/limit.png" alt="Instagram marked as done, with a message to walk 760 more steps for 15 more minutes"></td>
    <td width="25%"><img src="docs/strict.png" alt="A message saying Strict mode is on and takes 24 hours to switch off"></td>
  </tr>
  <tr>
    <td valign="top"><b>Just words</b><br>Clock, weather, alarm, a 30-minute timer and the few apps you need.</td>
    <td valign="top"><b>Swipe for the rest</b><br>Swipe left for every app. Slide down the A–Z strip to jump.</td>
    <td valign="top"><b>Walk for more</b><br>Instagram gets 15 minutes a day. 2,000 steps earn 15 more.</td>
    <td valign="top"><b>Hard to quit</b><br>Strict mode stops you from removing Plain in a weak moment.</td>
  </tr>
</table>

## Black and white, until you need colour

<img src="docs/colour.png" alt="A social feed in grey next to a camera in full colour" width="100%">

You choose which apps open in colour. Any app turns to colour while it uses the camera, so video calls and scanning to pay still look right.

## The alert slider does more

<img src="docs/slider.png" alt="Slider at the top starts Zen, in the middle is normal, at the bottom starts a breathing exercise" width="100%">

This part is for OnePlus phones. Zen uses OnePlus's own Zen Mode, and you get 7 seconds to cancel. The breathing exercise looks like this, with a vibration that grows as you breathe in and fades as you breathe out:

<p align="center"><img src="docs/breathe.svg" alt="A circle that grows for 4 seconds, holds for 4 and shrinks for 6" width="70%"></p>

## Also inside

- **Instagram's website counts too**, in Brave, Chrome and similar browsers.
- **Press power twice** to start a voice chat in the Claude app, if it's installed.
- **No internet permission.** Everything Plain remembers stays on the phone.

## Install

> Built for a OnePlus 7T on Android 12, and only tested there. It needs Android 10 or newer.

1. Download [`Plain.apk`](../../releases/latest/download/Plain.apk) and install it.
2. Press Home and choose **Plain**.
3. Tap **Tap to turn on Plain in Accessibility** and turn Plain on. This is how it sees which app is open. On Android 13 or newer you may first need App info → ⋮ → **Allow restricted settings**.
4. Turn on USB debugging, connect the phone to a computer with [adb](https://developer.android.com/tools/adb), and run these once:

```bash
adb shell pm grant local.plain android.permission.WRITE_SECURE_SETTINGS
```

```bash
adb shell pm grant local.plain android.permission.ACTIVITY_RECOGNITION
```

The first lets Plain switch between colour and black and white. The second lets it count steps.

Hold any app name to change what's on the home screen, choose colour apps, or turn on Strict mode.

## Before you turn on Strict mode

<img src="docs/way-out.png" alt="You ask, Strict mode stays on for 24 hours, switches off for 30 minutes, then comes back by itself" width="100%">

Strict mode is off until you turn it on, and it is meant to be hard to undo. While it's on:

- Plain can't be uninstalled, and the Settings pages that could disable it close by themselves. That includes the whole **Device admin apps** list.
- Automatic date and time stay on.
- The way out is to hold any app name → **Strict mode: on** → **Start the 24 hours**. It then switches off for 30 minutes. To remove Plain, choose **Allow uninstalling** in that window and pick another home app.

Safe mode and a factory reset still get around it. If you build Plain yourself, setting `ENABLED = false` in `Strict.java` and installing that build over the old one releases everything at once. This only works with the key that signed the installed copy, so it is not a way out if you installed the APK from Releases.

## Build

No Gradle. You need a Mac with Homebrew, `openjdk@17`, and the Android command-line tools with `platforms;android-34` and `build-tools;35.0.0`.

```bash
./build.sh
```

This runs the checks in `test/`, then builds and signs `Plain.apk`. The first build creates your own `signing.keystore`. Keep it safe and private: updates only install over a copy signed with the same key.

The pictures on this page are drawings with sample details, made from `docs/images.html` by `docs/make.sh`.
