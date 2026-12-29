# Armax — Offline AR FPS LAN Multiplayer

> **Armax — Made by promyth 74**

[![Download Latest Official APK](https://img.shields.io/badge/Download%20Latest%20APK-Armax%20v1.0.0-ff4655?style=for-the-badge&logo=android)](https://github.com/puspanjalimohanta029-afk/armax-offline-ar-fps/releases/latest)
[![Official Releases](https://img.shields.io/github/v/release/puspanjalimohanta029-afk/armax-offline-ar-fps?style=for-the-badge&color=2ce59b)](https://github.com/puspanjalimohanta029-afk/armax-offline-ar-fps/releases)

**[Download Latest Official APK (`Armax-v1.0.0-release.apk`)](https://github.com/puspanjalimohanta029-afk/armax-offline-ar-fps/releases/latest)** — universal signed release APK for **Android 11+ (OPPO F11)** through **Android 15 (iQOO Z10x)**.

> **Updating without losing saved Coins, Skins, or HUD Profiles:**
> Install new releases signed with the **same repository keystore** (`ARMAX_KEYSTORE_BASE64`) directly over the existing app — **do not uninstall first**, so your local offline Room DB wallet, Armax Pass tier, owned weapons/skins, custom models/audio, and DataStore HUD layouts stay intact.

100% offline native Android AR FPS LAN multiplayer game built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **DataStore**, **CameraX**, **MediaPipe**, **ZXing**, and a **modular Gradle** architecture.

## Key Constraints & Device Compatibility
- **Orientation:** Strict landscape only (`android:screenOrientation="sensorLandscape"` across every Activity, menu, gunsmith, HUD editor, QR scanner, and combat viewport).
- **Compatibility:** `minSdk = 30` (Android 11+, e.g., **OPPO F11**) → `targetSdk = 35` (Android 15, e.g., **iQOO Z10x**, 16 KB native page alignment).
- **OPPO F11 Smooth Preset (No ARCore):** 720p CameraX cap, adaptive 15/30 FPS MediaPipe Pose throttling (`IDLE` → `COMBAT` ramp on ADS/Fire), 3DoF gyro PvE virtual world fallback, low-RAM textures, and **Auto-Highlight Clip Recorder OFF by default** for thermal safety.
- **iQOO Z10x (Android 15) Permissions:** Runtime handling for `CAMERA`, `ACCESS_FINE_LOCATION`, `RECORD_AUDIO` (PTT radio), `VIBRATE`, and `NEARBY_WIFI_DEVICES` (`neverForLocation`), plus zero-permission `MediaStore` saves (`Pictures/ArmaxQR/`, `Movies/Armax/`).
- **ARCore:** Runs smoothly **without ARCore by default**; optional ARCore (`com.google.ar:core:1.46.0`) is auto-detected safely at runtime.
- **Offline-First:** Zero required internet calls, zero cloud/signaling servers, zero login walls. `INTERNET` is used exclusively for local Wi-Fi Hotspot UDP/TCP LAN sockets.

---

## Modular Gradle Architecture
- `:app` — Host application (`com.promyth74.armax`), `sensorLandscape` `MainActivity`, bundled assets & `pose_landmarker_lite.task`.
- `:core` — Brand constants (`Armax — Made by promyth 74`), 32-weapon JSON catalog loader, audio & haptics engines, `HudLayoutConfig` (14 controls, 3 profiles), `HighlightClipRecorder` (10s ring buffer → `.mp4`), DataStore settings repository.
- `:vision` — CameraX 720p controller, offline MediaPipe Pose Landmarker (`15/30 FPS` thermal saver), headshot/torso/limb hitboxes, HSV 5×5 team jersey friendly-fire blocker, gyroscope parallax optics (`1x–8x`).
- `:render` — Optional ARCore bridge (`3DoF IMU Virtual World` fallback), 6-slot Build Your Blaster workbench & stat calculator, ES 3.0 GPU check.
- `:network` — Authoritative Hotspot TCP Server (`Port 7474`), UDP stream (`Port 7475`, 15–20 Hz), optional UDP PTT Voice Radio (`Port 7476`), ZXing QR pairing & Tactical QR Station codec.
- `:radar` — Offline native `LocationManager` GPS direction radar (Haversine distance + forward bearing) with automatic `COMPASS ONLY` indoor fallback.
- `:gameplay` — `0.6s` hit-stun rules, Bandage/Medkit/Energy Drink boost regen, DBNO knock/5s revive (`30 HP`), 10s Recall Tower channel, FFA, TDM, BR shrinking zone & loot/airdrop, PvE Drone Waves & Armored Boss every 5 waves, Zombie Survival waves, QR station cooldown tracker.
- `:economy` — Offline Room DB managing **Armax Coins / Diamonds / Tokens**, **50-Tier Armax Elite Pass**, Store, Supply Crates (transparent drop rates), Daily/Weekly Challenges, and post-match reward integration.
- `:ui` — Complete strict-landscape Jetpack Compose UI: Splash, Customizable Loading Screen, Main Lobby, Loadout, Build Blaster, Pass, Store, 8-tab Settings, HUD Layout Editor, QR Host/Join & Station Generator, and AR Combat Screen with MVP/Victory Results.

---

## Step-by-Step User Guides

### 1. Installing the APK from GitHub Actions (Android 11–15)
1. Open the repository on GitHub → click the **Actions** tab → select the latest green **Build Armax APK** run.
2. Under **Artifacts**, download:
   - **`Armax-debug-apk`** (`app-debug.apk`) — ready to sideload immediately on **Android 11 (OPPO F11)** through **Android 15 (iQOO Z10x)**.
   - **`Armax-v1.0-promyth74`** (`Armax-v1.0-promyth74.apk`) — release build (unsigned unless keystore secrets are configured; see below).
3. Transfer the APK to your Android phone, tap it, allow **Install unknown apps** for your file manager/browser if prompted, and launch **Armax**.
4. Grant requested runtime permissions (**Camera** for AR vision, **Location** for optional outdoor GPS radar, **Microphone** for optional PTT radio, **Nearby Devices** on Android 13–15).

### 2. Hosting an Offline Hotspot LAN Match
1. **Host Phone:** Turn ON your phone's **Wi-Fi Hotspot** (mobile data can be **OFF** — zero internet needed).
2. Open **Armax** → pick your Mode (`FFA`, `TDM`, `BR`, `Drones`, `Zombies`, or `Private LAN`) and `Solo / Duo / Squad`.
3. Tap **LAN QR** → **HOST MATCH** → **START HOST**. This starts the authoritative TCP server (`Port 7474`) + UDP telemetry stream (`Port 7475`) and generates a scannable offline QR code.
4. **Joining Phones:** Connect to the Host's Wi-Fi Hotspot → open **Armax** → **LAN QR** → **JOIN VIA QR / IP** → point the camera at the Host's QR (or type the Host IP manually and tap **CONNECT TCP 7474**).
5. Once squadmates appear in the live roster, Host taps **DEPLOY SQUAD**.

### 3. Optional Printable Tactical QR Stations (BR Bonus)
- Player-vs-player hit detection is **100% markerless**.
- In the Lobby, tap **QR STN** (or **Settings → Gameplay → Tactical QR Station Generator**).
- Choose **Medkit Crate**, **Ammo / Airdrop Box**, or **Recall Tower**, pick a Station ID and LAN cooldown (`15s–180s`), and tap **SAVE PNG TO GALLERY** (`Pictures/ArmaxQR/`).
- Print/place cards around your yard or indoor arena. Mid-match, toggle **QR SCAN** in the top-right HUD and aim at a card to trigger the pickup/recall synced over LAN.

### 4. BGMI-Style Custom HUD Layout Editor & Auto-Highlight Clips
- Open **HUD** from the Lobby (or **Settings → Controls → OPEN HUD EDITOR**).
- Drag any of the **14 controls** (`Left Fire`, `Right Fire`, `ADS`, `Reload`, `Weapon Slots 1/2/Sidearm`, `Heal`, `Grenade`, `Quick-Chat`, `PTT Mic`, `Revive/Recall`, `Compass/Radar`, `Kill Feed`).
- Adjust **Scale (`50%–180%`)**, **Opacity (`20%–100%`)**, and **Visible/Hidden** per element across **3 saveable profiles** (`Thumb 2-Finger`, `Claw 4-Finger`, `Custom`).
- To auto-save 10-second `.mp4` highlight clips on **Headshot Kills, Multi-Kills, Boss Kills, or BR Victories**, toggle **Settings → Gameplay → Auto-Highlight Clip Recorder** ON (kept **OFF** by default in `OPPO F11 Smooth` preset for thermal safety). Clips save to `Movies/Armax/` with one-tap **WATCH / SHARE** on the post-match screen.

### 5. Importing Custom Meshy AI `.glb` Models
1. Generate or download a `.glb` model (e.g., **Meshy AI**, **Kenney.nl**, **Quaternius.com**, **Poly Pizza**, **OpenGameArt**).
   - Recommended export budget: **4,000–8,000 tris** for guns/drones, **<10,000 tris** for zombies, **512–1024px** textures.
2. Open **Armax → Settings → Custom Assets → 3D Models**.
3. Pick any Gun, Drone, Zombie, or Enemy slot, tap **IMPORT .GLB** via the Android file picker (`OpenDocument`), and fine-tune **Scale / X / Y / Z / Pitch / Yaw / Roll** with the live 3D Transform Calibrator.

### 6. Uploading Custom Audio, BGM, Loading Art & Fonts
- **Custom Fonts (`.ttf`/`.otf`):** **Settings → Interface & Theme → Import Custom Font**. Dynamically updates both menus and in-match HUD typography.
- **Custom Loading Background / Music / Tips:** **Settings → Custom Assets → Loading Screen**.
- **Custom BGM & Per-Event SFX (`.mp3`/`.wav`/`.ogg`):** **Settings → Custom Assets → Audio Overrides** (supports Lobby/Loading/Combat BGM plus 15 individual combat/UI SFX slots with preview & one-tap Reset to Default).

---

## Build, Lint & Official Release Keystore Secrets
Local verification command:
```bash
./gradlew test lintRelease assembleRelease
```
To publish an **Official Signed Release** (`Armax-v1.0.0-release.apk` + `SHA256SUMS.txt`), either push a version tag (`git tag -a v1.0.0 -m "..." && git push origin v1.0.0`) or trigger **Actions → Official Armax Release → Run workflow** on GitHub mobile/web.

For **permanent signing** across updates (so players keep saved coins, skins & HUD layouts), add these secrets under **Settings → Secrets and variables → Actions**:
- `ARMAX_KEYSTORE_BASE64` — Base64-encoded `.jks` / `.keystore` file (`base64 -w0 armax-release.jks`).
- `ARMAX_STORE_PASSWORD` — Keystore password.
- `ARMAX_KEY_ALIAS` — Signing key alias (e.g., `armax`).
- `ARMAX_KEY_PASSWORD` — Signing key password.

If `ARMAX_KEYSTORE_BASE64` is not yet configured, `.github/workflows/release-armax.yml` automatically generates a valid PKCS12 release keystore (`CN=promyth 74, O=Armax`) so the release APK is **always installable** and verified with `apksigner verify --verbose`.

---

## Assets & Attributions
- **Creator:** **Armax — Made by promyth 74**
- **Complete Assets Manifest:** [`references/assets_manifest.md`](references/assets_manifest.md)
- **Design & Research:** [`references/design_and_architecture.md`](references/design_and_architecture.md)
- **3D Models (415 files):** Kenney Blaster Kit (CC0 1.0), Quaternius Ultimate Gun Pack (CC0), Ultimate Guns Pack GLB, Flat Guns East, Low Poly Weapons Pack.
- **Audio Suite (121 clips):** Snake's Authentic Gun Sounds, LoudAndClear (Ludustry), Chisper Sci-Fi Weapons (Qvantor, CC0 1.0).
- **Offline Vision & Libraries:** Google MediaPipe Pose Landmarker Lite (`pose_landmarker_lite.task`, Apache-2.0), Android CameraX, Google ARCore, Google Filament reference, ZXing, Jetpack Compose, Room & DataStore.
