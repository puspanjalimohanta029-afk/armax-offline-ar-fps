# Armax — Offline AR FPS LAN Multiplayer

> **Armax — Made by promyth 74**

100% offline native Android AR FPS LAN multiplayer game built with **Kotlin**, **Jetpack Compose**, **Material 3**, and a **modular Gradle** architecture.

## Key Constraints
- **Orientation:** Strict landscape only (`android:screenOrientation="sensorLandscape"`).
- **Compatibility:** `minSdk = 30` (Android 11+, e.g., OPPO F11) → `targetSdk = 35` (Android 15, e.g., iQOO Z10x, 16 KB native page alignment).
- **ARCore:** Runs smoothly **without ARCore by default**; optional ARCore is auto-detected safely at runtime.
- **Offline-First:** Zero cloud servers, zero external signaling, zero internet login walls. `INTERNET` permission is strictly for local LAN UDP/TCP sockets.

## Modular Gradle Architecture
- `:app` — Host application (`com.promyth74.armax`), `sensorLandscape` `MainActivity`, bundled assets.
- `:core` — Domain models, `ArmaxAssetCatalog`, settings/brand constants, Android 15 safe list helpers.
- `:vision` — CameraX zoom scopes (`1x/2x/4x/6x/8x`) & MediaPipe Pose `LIVE_STREAM` contracts.
- `:render` — Renderer abstraction, optional `ArCapabilityDetector`, beam trail FX, Gunsmith preview state.
- `:network` — Offline UDP discovery / TCP session protocol & ZXing QR pairing codec.
- `:radar` — Bearing math & directional damage indicator calculator.
- `:gameplay` — `0.6s` hit-stun laser-tag combat rules, DBNO knock/revive, healing items, BR safe zone.
- `:economy` — Offline Coins/Diamonds/Tokens wallet, Battle Pass XP track, Daily Challenges.
- `:ui` — Tactical landscape Compose UI theme & Main Lobby shell synthesized from 7 UI references.

## Assets & Documentation
- **Design & Research:** [`references/design_and_architecture.md`](references/design_and_architecture.md)
- **Complete Assets Manifest:** [`references/assets_manifest.md`](references/assets_manifest.md)
- **UI References (7 unique screenshots):** `references/ui_screenshots/`
- **3D Models (415 files, 15.28 MB):**
  - Core backbone: `app/src/main/assets/models/kenney_blasters/` (Kenney Blaster Kit, CC0)
  - Realistic packs: `app/src/main/assets/models/realistic_guns/` (`quaternius`, `ultimate_glb` [deduplicated], `flat_east`, `low_poly_pack`, `low_poly_assets`, `obj`)
- **Categorized Audio Suite (121 clips, 3.71 MB across 6 folders):** `app/src/main/assets/audio/default_sfx/{weapons,mechanics,combat_feedback,tactical_items,pve_enemies,ui_and_bgm}/`
- **Offline Vision Model:** `app/src/main/assets/models/pose_landmarker_lite.task` (5.6 MB MediaPipe Pose Landmarker Lite, float16, zero network downloads)
- **Raw FBX Archives:** `raw_assets/` (not bundled inside the APK)

## Build & CI
```bash
./gradlew test assembleDebug
```
GitHub Actions (`.github/workflows/build-apk.yml`) automatically runs unit tests and uploads `Armax-debug-apk` on every push, and supports manual `workflow_dispatch` to build `Armax-v1.0-promyth74.apk`.
