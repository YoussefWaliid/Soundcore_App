# AudioMate

A clean, Material You Android companion app for Bluetooth earbuds, headphones, and speakers.

<p align="center">
  <img src="app/src/main/res/drawable/img_audiomate_preview_v2_1796738612504.jpg" alt="AudioMate App Preview" width="760" />
</p>

## Features

- **Visual Battery Monitor:** Custom Left Earbud, elevated Charging Case, Right Earbud, and single-headphone vector graphics with animated vertical level fills, semantic battery colors, charging indicators, and A2DP codec info.
- **System-Wide Equalizer:** Global 5-band Equalizer and Bass Boost (`sessionId = 0`) with `Flat`, `Bass`, `Vocal`, `Treble`, and `Custom` presets.
- **Find Earbuds:** Emits a high-frequency locator chime through the active Bluetooth media stream while safely backing up and restoring volume.
- **Media Button Shortcuts:** Optional background service using `MediaSession` to trigger Flashlight toggle, App Launch, or diagnostic event logging.
- **Fullscreen Settings & Material You:** Dedicated Settings screen with System/Light/Dark themes, Material You Dynamic Color toggle, English and Arabic (RTL) per-app language support, and About links.
- **Smart In-App OTA Updates:** Silently checks [GitHub Releases](https://github.com/YoussefWaliid/Soundcore_App/releases) on launch, alerts with an update dialog and notification, caches verified APKs (`AudioMate-update.apk`) across install-permission redirects, and updates seamlessly in place.

## Download & CI/CD

Signed release APKs are built with a persistent release certificate on every push to `main` via [`.github/workflows/android-release.yml`](.github/workflows/android-release.yml) and published under **[Releases](https://github.com/YoussefWaliid/Soundcore_App/releases)**.
