# Plain

A calm, text-only Android home screen that turns a smartphone into something close to a dumb phone. All your apps still work; they just stop pulling at you.

Built for a OnePlus 7T on Android 12, and only tested there. It needs Android 10 or newer. Some features depend on OnePlus's own apps and its alert slider.

## What it does

- **Text-only home screen**: clock, weather, next alarm, a 30-minute timer and a short list of apps. Swipe left for all apps, with an A–Z strip.
- **Black and white by default**: only the apps you choose open in colour. Any app turns to colour while it uses the camera.
- **Instagram limit**: 15 minutes a day, in the app and on the website in Brave, Chrome and similar browsers. Walk 2,000 steps to earn 15 more.
- **Strict mode** (off until you turn it on): Plain can't be uninstalled or switched off. To get out, you ask and then wait 24 hours.
- **Alert slider** (OnePlus): top starts Zen Mode by itself and turns the screen off, middle is normal, bottom starts a 5-minute breathing exercise.
- **Double-press power**: starts a voice chat in the Claude app, if it's installed.

Plain has no internet permission. Everything it remembers stays on the phone.

## Install

1. Download `Plain.apk` from [Releases](../../releases) and install it.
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

It is meant to be hard to undo. While it's on:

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
