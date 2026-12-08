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
- **Material You & Localization:** Dynamic Light/Dark theme switcher plus English and Arabic (RTL) language support.
- **In-App OTA Updates:** Automatically checks [GitHub Releases](https://github.com/YoussefWaliid/Soundcore_App/releases) on app open and installs updates directly via `DownloadManager` and `FileProvider`.

## Download & CI/CD

Signed release APKs are built automatically on every push to `main` via [`.github/workflows/android-release.yml`](.github/workflows/android-release.yml) and published under **[Releases](https://github.com/YoussefWaliid/Soundcore_App/releases)**.
