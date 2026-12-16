# Surdoplay (Stage 1)

Native Android landscape piano & music-learning app built with **Kotlin + Jetpack Compose** (`minSdk 31`, `targetSdk 35`, `arm64-v8a`), strictly following the **Apple Minimalist OLED Black** design system (`#000000` OLED black, `#1C1C1E` charcoal cards, `#0A84FF` Apple Blue accents).

## Features in Stage 1
- **Home (`01_home_sizes`)**: 25 / 49 / 61-key selector cards with minimalist keyboard silhouettes + **Start Playing**.
- **Play (`02_play_piano`)**: Slim top bar (`Grand Piano`, `Rhythm`, Settings gear, horizontal mini-keyboard octave slider) + bottom ~74% multi-touch realistic piano keyboard with press-down depth and optional `C D E` / `Do Re Mi` note labels.
- **Low-Latency Audio Engine**: Native C++17 **Android Oboe** (`AAudio` LowLatency, `arm64-v8a`, 32-voice polyphony) with synthesized **Grand Piano**, **Electric Piano**, **Stage Bass**, BPM-synced **Auto Rhythm** (`Off`, `Slow Ballad`, `Pop`, `Acoustic`), and real-time **Bass / Reverb / Volume** DSP.
- **Sound & Rhythm Sheet (`03_sound_rhythm`) & Settings (`04_settings`)**: Instrument & rhythm selectors, BPM stepper, Key Size Zoom, Fit All Keys, 2-Row Mode, Do Re Mi Labels, Bass/Reverb/Volume sliders.
- **Upcoming Stage UI/UX (`05_lessons_roadmap` – `08_upload_scan`)**: 4-step Lessons Roadmap, interactive Finger Placement Guide with translucent hand overlay, Song Library with search/filters, and Upload & Scan falling-notes preview backed by local JSON placeholders.
- **Dual Update System**:
  - **Core App APK Updater**: Checks GitHub Releases (`mrchanchanppth-pixel/Surdoplay`) for newer signed APKs, downloads with progress, and triggers Android installation via `FileProvider`.
  - **Content OTA Updater**: Pulls updated `content/manifest.json`, `content/lessons.json`, and `content/songs.json` directly from GitHub without reinstalling the APK.

## Setting Up Signed Release APKs in GitHub Actions

1. **Generate a Release Keystore** (run once on your computer and keep `surdoplay-release.jks` safe — never commit it to Git):
   ```powershell
   keytool -genkeypair -v -keystore surdoplay-release.jks -alias surdoplay -keyalg RSA -keysize 2048 -validity 10000
   ```
2. **Base64-encode the Keystore** (PowerShell):
   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("surdoplay-release.jks")) | Set-Clipboard
   ```
3. **Add 4 Repository Secrets** in GitHub (`Settings` → `Secrets and variables` → `Actions` → `New repository secret`):
   - `SIGNING_KEY_STORE_BASE64`: The Base64 string copied in Step 2
   - `SIGNING_STORE_PASSWORD`: The keystore password you entered in Step 1
   - `SIGNING_KEY_ALIAS`: `surdoplay`
   - `SIGNING_KEY_PASSWORD`: The key password you entered in Step 1
4. **Publish a Signed Release**:
   Push a version tag (e.g. `git tag v1.0.0 && git push origin v1.0.0`) or run the workflow manually from the **Actions** tab with a `release_tag` input. The signed `arm64-v8a` APK will be attached automatically to GitHub Releases and picked up by Surdoplay's In-App Updater!
