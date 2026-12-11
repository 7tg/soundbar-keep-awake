# Soundbar Keep Awake

Stops your soundbar from going to standby while the TV is on, and from cutting off the
first second of audio after quiet scenes.

Many soundbars switch themselves off (or drop into a low-power state) after a few minutes
of silence. This Android TV / Google TV app plays a short, near-inaudible 50 Hz tone every
few minutes so the soundbar never sees long silence. It's the same idea as the Nvidia
Shield's "Play comfort noise on HDMI" option, for any Android TV or Google TV device. It
also runs on phones, for Bluetooth speakers that turn themselves off.

<p>
<img src="screenshots/tv_1.png" width="560" alt="TV layout">
<img src="screenshots/phone_1.png" width="180" alt="Phone layout">
</p>

- Presets for typical soundbars (Most soundbars, Stubborn, Quick sleeper) or a custom level
  and interval
- "Last hour" timeline showing every keep-awake tone
- Never plays over other audio and never takes audio focus
- Pauses when the TV / screen turns off, starts at boot
- Remote-friendly TV layout
- No ads, no tracking, no internet permission, about 110 KB, no third-party libraries

## Download

- **GitHub:** the APK is attached to every [release](https://github.com/7tg/soundbar-keep-awake/releases/latest).
  Install it with a file manager or `adb install`.
- **Google Play:** [Soundbar Keep Awake on Google Play](https://play.google.com/store/apps/details?id=com.barbarosgoren.soundbarkeepawake).
  It's the same app, but paid. If the app helps you, buying it there is the way to support
  development, and you get automatic updates.

The two builds are signed with different keys, so to switch between the GitHub APK and the
Play version, uninstall the other one first.

## Requirements

Android 10 (API 29) or newer. The soundbar or speaker must get its sound from the device
the app runs on (HDMI ARC/eARC, optical or Bluetooth). It can't help on TVs that don't run
Android TV / Google TV (for example LG webOS or Samsung Tizen) unless the sound comes from
a Google TV box connected to them.

## Build

Plain Android SDK tools, no Gradle:

    ./build.sh      # -> build/app-release.apk

Needs the Android SDK at `$ANDROID_HOME` (default `~/Android/Sdk`) with build-tools 37.0.0
and platform android-36, a JDK 17+, and python3. Without the release key the APK is signed
with the standard Android debug key, which is fine for installing your own build.

    ./emu.sh tv     # headless Android TV emulator (AVD tv36)
    adb install -r build/app-release.apk

## License

GPL-3.0. See [LICENSE](LICENSE).
