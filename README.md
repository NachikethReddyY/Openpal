# OpenPal

OpenPal is a focus and app-blocker app for Android. It blocks distracting apps and websites during focus sessions and on schedules, tracks your screen time, and rewards focus streaks.

- `design/index.html` is an interactive HTML prototype of the whole UI. Open it in a browser.
- `android/` is the native app, written in Kotlin and Jetpack Compose. It needs minSdk 26 (Android 8) or later.

## Features

| Area | What it does |
| --- | --- |
| **Home** | Animated opal gem, focus score, today's screen time, "culprit" apps, a streak card, a summary of active rules, and the **Start to focus** sheet: pick apps, set a duration, toggle Hard mode, then hold to commit. |
| **My apps** | Shows the apps blocked right now. Rules come in three types: **Schedule** (days plus a time window, overnight windows allowed), **Time limit** (a daily minute budget), and **Open limit** (N opens a day). Each rule can block a list or allow only a list. App groups: **Distracting**, **Always allowed**, and **Never allowed** (with an adult-sites filter). |
| **Timer** | Retro LCD focus timer with an optional "Block apps" switch, "For you" presets (Deep study, Workout, …), and long **Digital detox** resets (Touch grass 8h, Quiet day, The retreat 5 days), which run in Hard mode. |
| **Block screen** | A full-screen page over any blocked app or site. **Unblock** makes you take a 10-second breath first, then offers a 5 or 15 minute break. Hard mode has no unblock. |
| **Hard mode** | No unblocks, no ending the session early, no pausing or editing the rule. While it's active, the Settings screens that could turn OpenPal off or uninstall it are closed automatically. |

Everything that is "PRO" in other blockers (Hard mode, allow-only lists, unlimited rules) is free here. Nothing leaves the phone. All state is stored on the device.

## How blocking works

- An **Accessibility Service** (`service/BlockerService.kt`) watches which app is in the foreground. It also reads the address bar of Chrome, Firefox, Brave, Edge, Samsung Internet and similar browsers for website blocking. When `engine/BlockEngine.kt` decides an app or site is blocked, it shows `BlockActivity`.
- **Usage Access** (`UsageStatsManager`) supplies screen time and time-limit rules.

## Install

The quickest way is the prebuilt APK at `releases/OpenPal-1.0.apk`. Copy it to your phone and open it to sideload. UI screenshots rendered from the real Compose code are in `design/android-screens/`.

## Build from source

```bash
cd android
./gradlew assembleRelease     # -> app/build/outputs/apk/release/app-release.apk
adb install -r app/build/outputs/apk/release/app-release.apk
```

Every push also builds the APK in GitHub Actions. Download it from the run's **OpenPal-apk** artifact.

After installing, the onboarding flow asks for **Usage access** and **Accessibility**. On Android 13 and later, sideloaded apps can't turn on Accessibility until you allow it: open *Settings → Apps → OpenPal → ⋮ → Allow restricted settings*, then enable OpenPal under *Accessibility*.
