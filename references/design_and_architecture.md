# Armax — Design & Architecture Research (`design_and_architecture.md`)

> **Armax — Made by promyth 74**
> 100% Offline Native Android AR FPS LAN Multiplayer · Kotlin · Jetpack Compose · Material 3 · Modular Gradle

---

## 1. Global Engineering Constraints

| Constraint | Specification |
| --- | --- |
| **App Name / Credit** | Armax — *"Armax — Made by promyth 74"* |
| **Package / Namespace** | `com.promyth74.armax` (root app + feature modules `com.promyth74.armax.<module>`) |
| **Orientation** | **STRICT `sensorLandscape`** across every Activity, splash/loading screen, lobby, 3D Gunsmith, HUD editor, QR scanner, and active gameplay |
| **SDK Compatibility** | `minSdk = 30` (Android 11 — e.g., OPPO F11 / Helio P70) through `targetSdk = 35` (Android 15 — e.g., iQOO Z10x / 16 KB page alignment) |
| **ARCore Strategy** | **Non-ARCore default** (`CameraX` + `MediaPipe` + `SensorManager` gyro/compass + optional `SceneView`/Filament overlay). Optional ARCore is auto-detected at runtime via `ArCapabilityDetector` without bundling mandatory ARCore requirements or blocking non-ARCore devices |
| **Offline-First Policy** | Zero required internet calls, zero cloud servers, zero external signaling servers, zero login walls, zero analytics/crash SDKs. `INTERNET` permission is strictly for local LAN UDP/TCP sockets over Wi-Fi hotspot or router |
| **Android 15 Safety** | `packaging.jniLibs.useLegacyPackaging = false` (16 KB page alignment), `androidResources.noCompress += listOf("task", "tflite", "glb", "gltf", "wav", "ogg")`, never call `MutableList.removeFirst()`/`removeLast()` (always use `removeFirstOrNull()`/`removeLastOrNull()` or `removeAt(0)`) |

---

## 2. Visual & UI Analysis (7 Reference Screenshots)

All 7 screenshots are archived under [`references/ui_screenshots/`](ui_screenshots/). Armax synthesizes their sharpest tactical patterns into a unified **Dark Tactical Matte + Coral-Crimson + Amber-Gold** design system:

| Reference File | Primary Inspiration | Armax Mapping |
| --- | --- | --- |
| `IMG_3fa9de8b-1dd3-4fc8-bc44-abae7014503e.jpg` | Dark slate navy Loadout screen; top tab bar (`HOME / LOADOUTS / ACHIEVEMENTS / STATS / STORE`), gold coin pill; left class list (`ASSAULT / TACTICAL / SUPPORT / ENGINEER / MEDIC`) with crisp white active highlight & hexagonal Perk badges; right white silhouettes for `PRIMARY`, `SIDEARM`, `GADGET` | **Armory & Class Loadout Screen** (`:ui`) — instant blaster class switching, modular slot silhouettes from `kenney_blasters/Side/*.png`, offline perk hex icons |
| `IMG_b57c5a5c-908f-45b1-b8ac-865256a474ff.jpg` | Minimalist charcoal **topographic contour-line** backdrop; left vertical nav (`Gameplay / Audio / Graphics / Controls / Back`); clean two-column hairline-underlined options (`FPS Limit`, `Scale`, `AA`, `View Distance`, `Texture`, `Shadows`) | **Settings — Graphics & Controls Tab** — procedural Compose `Canvas` topographic background, low-RAM presets (`LOW / BALANCED / HIGH / ULTRA`) tailored for Helio P70 vs Snapdragon/Dimensity |
| `IMG_6ec3b032-aa50-423d-9ee9-cfff198c6e63.jpg` | Warm amber/orange active category (`GRAPHICS / AUDIO / INTERFACE / ACCOUNT`), left/right arrow steppers (`< OFF >`, `< ON >`), thin tick-mark sliders (`MUSIC VOLUME`, `SFX`), bordered `SAVE CHANGES` + `RESET TO DEFAULT` buttons | **Settings — Audio & Toggles Tab** — arrow steppers for Hit-Stun, ARCore Auto-Mode, Gyro Aim, Safety Boundary Warning, Directional Arrows; tick sliders for SFX/Voice/Music |
| `IMG_a51d194c-ac62-47fd-ac55-c728e9f3913d.jpg` | High-contrast black/white/crimson Battle Royale lobby; curved white neon halo behind operator; bold condensed title + crimson script accent; oversized white `START` CTA; right rail with Featured banner, `BATTLE PASS` XP bar, and `DAILY CHALLENGES` with countdown timer | **Battle Pass & Challenges Rail** (`:economy` + `:ui`) — offline seasonal pass track, daily local quests, crisp reset countdown |
| `IMG_a8348561-6dc8-4d53-b216-7b70f541b6ec.jpg` | Classic mobile FPS lobby layout; amber-gold gradient `STORE` (bottom-left) and `BATTLE` (bottom-right) anchors; left stacked mode/featured weapon cards; top-left profile badge; top-right currency + settings; bottom Daily Reward bar | **Quick Action Anchors & Low-Clutter HUD Ergonomics** — unmistakable thumb-zone CTAs in landscape on both small (6.5") and wide (20:9) screens |
| `original-be03505a348768cad78829a1755c8eb4.png` | High-energy crimson diagonal-slash backdrop (`#E3062C` / `#A8001D`); bold yellow-gold (`#FFD426`) `STORE` & `PLAY` CTAs; compact top-left avatar level pill; top-right XP/Coins/Squad pills; right `CONTRACTS` progress + stacked dark-red nav buttons | **Brand Identity & Highlight Palette** — Armax primary palette accent energy, high contrast readability outdoors in daylight AR camera conditions |
| `272b874dd330a68194ce83167985809e.png` | Dark matte + electric coral-red (`#FF4655`) Multiplayer Lobby; numbered mode list (`01`..`05`) with solid coral active card; center operator + arena card; right rail with `DAILY CHALLENGES`, `SQUAD 1/4` avatar slots (+ dashed invite slots), and bold `FIND MATCH` CTA | **Main & LAN Multiplayer Lobby** — primary home layout combining numbered mode cards (`01 SOLO DRONES`, `02 LAN TDM`, `03 BATTLE ROYALE`, `04 ZOMBIE WAVE`, `05 PRIVATE QR`), live `SQUAD 1/4` readiness cards, and bold `DEPLOY / HOST LAN` CTA |

---

## 3. Deep Game Study & Mechanics Blueprint

### 3.1 Light Wars AR (Core AR Blaster Identity)
- **Build Your Blaster (Modular Gunsmith)**: Anchored on `kenney_blasterKit` (`blasterA`–`blasterN`, `clipA`, `foamBulletA/B`) plus attachments from `quaternius` and `ultimate_glb` (`Scope`, `Silencer`, `Grip`, `Flashlight`, `Bipod`, `Stock`). Each slot alters visual preview + deterministic gameplay stats (`damage`, `fireRateRpm`, `magazineSize`, `reloadMs`, `recoil`, `adsZoom`, `beamColorHex`).
- **Holographic Optics & Beam Trails**: Diegetic glowing reticle synced to equipped optic tier, additive laser beam tracer from muzzle to crosshair impact point with short fade-out (`90–140 ms`), plus muzzle spark burst on fire.
- **Tag Cards**: Collectible offline player/loadout Tag Cards displaying callsign, favorite blaster build, rank tier, and K/D summary; exchanged automatically during LAN lobby handshake.
- **Solo Drones**: Offline wave targets flying along sinusoidal/orbit paths across the camera viewport using gyro+compass world-locked bearings so solo play works immediately in any room without ARCore or another phone.

### 3.2 BGMI (Tactical Mobile FPS Ergonomics & BR Systems)
- **HUD Customization Editor**: Drag, resize (`0.6x–1.5x`), and adjust opacity (`0.25–1.0`) for every combat widget (`FIRE_LEFT`, `FIRE_RIGHT`, `ADS_SCOPE`, `RELOAD`, `MEDKIT`, `QUICK_CHAT`, `MINIMAP`, `SQUAD_BAR`, `WEAPON_SWITCH`, `JUMP_CROUCH_TAG`). Persisted locally in DataStore Preferences with `SAVE / RESET / PRESET (2-Finger, 3-Finger, 4-Finger Claw)`.
- **Scoped Optics (`1x` Iron/Holo, `2x`, `4x`, `6x`, `8x`)**: Implemented natively via CameraX `setZoomRatio(ratio)` clamped to `zoomState.minZoomRatio..maxZoomRatio`, paired with crisp reticle overlays (chevron, mil-dot, rangefinder ticks) and subtle gyro sensitivity scaling per zoom tier.
- **Medkits & Healing**: Bandage (`+15 HP`, 3.0s), First Aid (`+75 HP cap`, 5.0s), Medkit (`+100 HP`, 6.5s), Energy Drink / Shield Cell (`+40 Boost`). Interruptible by firing or taking lethal stun.
- **DBNO (Down-But-Not-Out), Revive & Recall**: In Duo/Squad LAN modes, reaching 0 HP enters a bleed-out state (`30s` timer); teammates within proximity range can hold `REVIVE` (`6s`) or trigger a Recall Beacon tag card pickup.
- **Battle Royale Safe Zone**: Configurable physical arena center + shrinking circle radius (`Phase 1 -> Phase 5`) rendered on the top-right radar minimap; stepping outside triggers progressive tick warning and visual vignette.
- **Solo / Duo / Squad Modes & Quick-Chat**: Pre-baked offline tactical callouts (*"Enemy spotted!"*, *"Need medkit!"*, *"Reloading!"*, *"Push now!"*, *"Stay in zone!"*, *"Revive me!"*) transmitted as tiny 1-byte enum packets over LAN TCP/UDP + synthesized chime/TTS cue.

### 3.3 Free Fire (Fast Loop, Progression Economy & Low-RAM Smoothness)
- **Zero-Friction Lobby Navigation**: Single-tap access from Main Lobby to Deploy, Armory/Gunsmith, Loadout, Battle Pass, and Settings with zero deep modal stacks.
- **Multi-Tier Weapon Skins**: `STANDARD` -> `RARE` -> `EPIC` -> `LEGENDARY` -> `MYTHIC` cosmetic finishes (matte desert, arctic camo, neon cyan, coral forge, obsidian gold) applied as material tint/emissive overlays without duplicating large 3D meshes.
- **100% Offline Economy (`:economy`)**:
  - **Coins**: Earned every match, kill, assist, and daily challenge; unlocks blaster parts & standard skins.
  - **Diamonds (Arena Gems)**: Earned from rank-ups, BR wins, and seasonal pass milestones; unlocks legendary cosmetics & custom tracer trails (never pay-to-win, zero real-money IAP).
  - **Tokens**: Earned from dismantling duplicate Tag Cards or wave survival; unlocks tactical perks/emblems.
  - **Armax Pass**: 50-tier offline seasonal progression bar driven purely by local XP.
- **Low-RAM Optimization (OPPO F11 / 4 GB RAM Baseline)**:
  - Single-activity Compose architecture, lazy asset loading (only active blaster `.glb` + target meshes loaded in VRAM at once).
  - Compact audio buffers via `SoundPool` (max 8 concurrent streams, isolated WAV clips ~100–260 KB each).
  - Adaptive CameraX analysis resolution (`480x360` or `640x480` on low-RAM tier) with `STRATEGY_KEEP_ONLY_LATEST` and frame-drop throttling for MediaPipe Pose.

### 3.4 Real-Life Laser Tag (Fairness, Feedback & Physical Safety)
- **0.6s Hit-Stun / Invulnerability Frames**: Every confirmed hit triggers `600 ms` local shield flash + brief vibration + audio hit-marker, preventing unfair full-auto melt during close-quarters encounters.
- **Directional Damage Arrows**: Radial arc indicators around the central crosshair indicating bearing of incoming fire (computed from sender's relative compass azimuth or attacker's lane vector).
- **Physical Safety Boundary Reminders**: Periodic non-intrusive HUD toast & edge pulse reminding players to check real-world surroundings, avoid running near stairs/traffic, and stay inside the host-defined safe play radius.

---

## 4. Open-Source GitHub Reference Analysis

| Repository | License | Latest Snapshot Notes | Architectural Pattern Adopted in Armax |
| --- | --- | --- | --- |
| [`google-ai-edge/mediapipe-samples`](https://github.com/google-ai-edge/mediapipe-samples) | Apache-2.0 | `v0.1.4` (`tasks-vision:1.5.0+`) | Reference `PoseLandmarkerHelper` using `RunningMode.LIVE_STREAM`, async `ResultListener`, monotonic `SystemClock.uptimeMillis()` timestamps, frame-drop backpressure, and aspect-ratio overlay coordinate scaling (`width/height` rotation aware). Model: `pose_landmarker_lite.task` (float16, bundled locally in assets). |
| [`sceneview/sceneview`](https://github.com/sceneview/sceneview) | Apache-2.0 | `v4.85.0` (Dec 2026) — **Important Compatibility Note** | Declarative Jetpack Compose 3D `.glb` viewer + optional `ARSceneView`. **Critical version finding:** SceneView `4.80+` emits Kotlin 2.2 metadata and pulls Filament requiring `compileSdk 37` + Kotlin `2.3+`, whereas `2.2.1` and older lack **16 KB page alignment**. For our `compileSdk = 35` / Kotlin `2.0.21` floor, `:render` abstracts the renderer behind `BlasterPreviewEngine` and `TargetRenderer` interfaces: shipping a clean pure-Compose/Filament-compatible runtime contract ready to bind `io.github.sceneview:sceneview:2.3.5` (16 KB aligned, 2.x API) or upgrade to SceneView 4.x once migrating toolchain to Kotlin 2.3+. |
| [`google/filament`](https://github.com/google/filament) | Apache-2.0 | `v1.82.0` (Dec 2026) | Physically based rendering (PBR) + `gltfio` `.glb` asset loading pipeline. Target mobile lighting: 1 directional key light + lightweight prefiltered IBL, mipmapped 512–1024px textures, shadow map disabled on `LOW` preset. |
| [`android/camera-samples`](https://github.com/android/camera-samples) & [`android/platform-samples`](https://github.com/android/platform-samples) | Apache-2.0 | Active `main` | Modern CameraX Compose integration (`PreviewView` / `CameraXViewfinder`), lifecycle-bound `ProcessCameraProvider`, `cameraControl.setZoomRatio(...)` for 2x/4x/6x/8x optics, and `ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST` dedicated single-thread executor for MediaPipe. |
| [`journeyapps/zxing-android-embedded`](https://github.com/journeyapps/zxing-android-embedded) | Apache-2.0 | `v4.3.0` | Offline QR bitmap generation (`BarcodeEncoder` / `QRCodeWriter`) encoding compact JSON `{ "ip", "port", "room", "mode", "ver" }` + offline CameraX/ZXing frame decoding for instant zero-typing LAN room joining. |
| [`adroitandroid/Near`](https://github.com/adroitandroid/Near) | MIT | `v2.0` | Proven pattern for offline P2P discovery: UDP broadcast heartbeat beacons (`255.255.255.255` + subnet broadcast, port `47470`, 1s interval, stale eviction after 2× timeout) paired with reliable TCP sockets (port `47471`) for lobby handshake, Tag Card exchange, and match events; UDP fast-path for high-rate position/fire/hit packets. |

---

## 5. Modular Gradle Architecture

Armax is structured into 9 clean Gradle modules so feature work stays isolated, testable, and fast to compile:

```mermaid
flowchart TD
    app[":app (Host, DI, Navigation, sensorLandscape MainActivity)"]
    ui[":ui (Compose Screens, Theme, HUD Editor, Lobby, Gunsmith)"]
    gameplay[":gameplay (Combat State, Modes, Solo Drones, Zombie Wave, Hit-Stun, DBNO, Safe Zone)"]
    economy[":economy (Coins, Diamonds, Tokens, Battle Pass, Daily Challenges, Tag Cards, Skins)"]
    radar[":radar (Compass/Gyro Sensor Fusion, Minimap Projection, Bearing Arrows)"]
    network[":network (Offline UDP Discovery, TCP Lobby/Events, Fast UDP Sync, QR Payload)"]
    render[":render (Renderer Contracts, Asset Catalog, Optional ARCore Check, GLB/Beam FX)"]
    vision[":vision (CameraX Controller, Zoom Scopes, MediaPipe Pose Helper, Team Color Sampler)"]
    core[":core (Shared Models, Weapons/Attachments, Settings DataStore, SFX Manager, Utils)"]

    app --> ui
    app --> gameplay
    app --> economy
    app --> radar
    app --> network
    app --> render
    app --> vision
    app --> core

    ui --> core
    ui --> economy
    ui --> gameplay
    ui --> radar
    ui --> render
    ui --> network
    ui --> vision

    gameplay --> core
    gameplay --> economy
    gameplay --> network
    gameplay --> radar
    gameplay --> vision

    vision --> core
    render --> core
    network --> core
    radar --> core
    economy --> core
```

### Module Responsibilities & Package Layout
- **`:core`** (`com.promyth74.armax.core`): Immutable data classes (`BlasterBuild`, `WeaponPart`, `GameMode`, `PlayerState`, `MatchConfig`, `HudElementLayout`, `GraphicPreset`, `ArmaxSettings`), `AssetCatalog`, `SfxManager` (`SoundPool`), `SettingsRepository` (`DataStore`), safe Android 15 list helpers.
- **`:vision`** (`com.promyth74.armax.vision`): `CameraController` (CameraX bind, `setZoomRatio`), `ScopeZoomTier` (`1x/2x/4x/6x/8x`), `PoseLandmarkerConfig` & `PoseHitResult` (`LIVE_STREAM` contract), `TeamColorSampler`.
- **`:render`** (`com.promyth74.armax.render`): `ArCapabilityDetector` (runtime check for optional ARCore without requiring it), `RendererBackend` (`STANDARD_NON_AR`, `ARCORE_OPTIONAL`), `ModelAssetIndex`, `BeamTrailEffect` & `MuzzleSparkSpec`, `GunsmithPreviewState`.
- **`:network`** (`com.promyth74.armax.network`): `LanProtocol` (`@Serializable` packets for `DiscoveryBeacon`, `JoinRequest`, `FireEvent`, `HitConfirm`, `QuickChatPacket`, `StateSnapshot`, `TagCardPacket`), `LanDiscoveryEngine` (UDP broadcast pattern inspired by Near), `LanSessionTransport` (TCP reliable + UDP fast-path), `QrPairingCodec` (ZXing offline QR encode/decode).
- **`:radar`** (`com.promyth74.armax.radar`): `CompassGyroFusion` (`TYPE_ROTATION_VECTOR` / accel+mag fallback), `RadarProjection` (world bearing -> minimap polar coordinate), `DamageDirectionCalculator`.
- **`:gameplay`** (`com.promyth74.armax.gameplay`): `CombatEngine` (0.6s hit-stun, ammo/reload, DBNO knock/revive, healing timers), `SafeZoneController` (BR shrinking phases), `SoloDroneSpawner` (offline aerial target simulation), `ZombieWaveController`, `QuickChatCatalog`.
- **`:economy`** (`com.promyth74.armax.economy`): `WalletState` (Coins, Diamonds, Tokens), `BattlePassTrack` (50 offline tiers), `DailyChallengeEngine` (local deterministic seed quests), `SkinRegistry` (5 rarity tiers), `TagCardRegistry`.
- **`:ui`** (`com.promyth74.armax.ui`): Armax Theme (Dark Matte, Coral-Crimson `#FF4655`, Amber Gold `#FFD426`, Topographic Canvas background), Navigation routes, Main Lobby, Armory/Build-Your-Blaster, LAN Lobby + QR Scanner sheet, Combat HUD + Directional Arrows, HUD Editor, Settings, Post-Match Summary, Credits (*"Armax — Made by promyth 74"*).
- **`:app`** (`com.promyth74.armax`): `ArmaxApplication`, `MainActivity` (`sensorLandscape` locked, immersive sticky fullscreen), module wiring, `AndroidManifest.xml`, bundled assets under `app/src/main/assets/`.

---

## 6. Imported Asset Inventory & Deduplication Report

| Source Pack | Destination | Format & Count | Size | Notes |
| --- | --- | --- | --- | --- |
| `kenney_blasterKit.zip` (**HIGH PRIORITY**) | `app/src/main/assets/models/kenney_blasters/` | `.glb` (19: `blasterA`–`N`, `clipA`, `foamBulletA/B`, `targetA/B`), `.obj`/`.mtl`, Side/Iso `.png` previews (153 files total) | 1.60 MB | Core backbone of **Build Your Blaster** modular gunsmith; CC0 license saved in `references/licenses/kenney_blasterKit_License.txt` |
| `Ultimate Gun Pack by Quaternius.zip` | `app/src/main/assets/models/realistic_guns/quaternius/` | `.obj` + `.mtl` (110 files, incl. 15 modular accessories: Scopes, Silencers, Grip, Bipod, Stock, Flashlight, Bayonet) | 2.44 MB | Ideal realistic weapon + accessory geometry |
| `Ultimate Guns Pack-glb.zip` (**Deduplicated**) | `app/src/main/assets/models/realistic_guns/ultimate_glb/` | `.glb` (25 files: AR, Bullpup, Pistol, Revolver, Shotgun, Sniper, SMG, Scope, Bayonet, Bipod, Tripod) | 1.69 MB | Two identical copies found in Drive (`md5: da7f79e133b6916039695bbed40a931c`, 555,477 bytes each); kept **1 deduplicated copy** |
| `Flat Guns East.zip` | `app/src/main/assets/models/realistic_guns/flat_east/` | `.glb` (10), `.obj`/`.mtl` (20) — 30 files total | 2.48 MB | Eastern-bloc silhouettes (Compact/Full Pistol, SMG, Auto/Pump Shotgun, Assault/Battle Rifle, Sniper/Anti-Materiel) |
| `Low Poly Weapons Pack-zip.zip` | `app/src/main/assets/models/realistic_guns/low_poly_pack/` | `.obj` + `.mtl` (42 files) | 1.51 MB | Additional SMG/AR/Sniper/Shotgun/Pistol variety |
| `LowPolyGunAssets.zip` | `app/src/main/assets/models/realistic_guns/low_poly_assets/` + `raw_assets/LowPolyGunAssets.zip` | Preview `.png`s (21) extracted; FBX source zip archived in `raw_assets/` | 0.12 MB (+ source archive) | Contains `.fbx` source meshes rather than `.glb`/`.obj`; convert in Blender/Meshy if needed at runtime |
| `low_poly_guns_obj.zip` | `app/src/main/assets/models/realistic_guns/obj/` | `.obj` (31) + preview images (33 files total) | 5.44 MB | Extra low-poly OBJ weapon library |
| `low_poly_guns_fbx.zip` | `raw_assets/low_poly_guns_fbx.zip` | `.zip` (source FBX archive) | 2.32 MB | Stored in `raw_assets/` (not bundled in APK) |
| `Snake's Authentic Gun Sounds And More.zip` | `app/src/main/assets/audio/default_sfx/weapons/` | Isolated `.556` / `7.62x39` / `7.62x54R` shots converted to compact mono `.ogg` | included below | Lean Vorbis encoding for `SoundPool` |
| `LoudAndClear-1.0.zip` | `app/src/main/assets/audio/default_sfx/{weapons,mechanics,combat_feedback,tactical_items,ui_and_bgm}/` | Curated `.ogg` clips across AR, SMG, Marksman, Sniper, Shotgun, Pistol, Revolver, LMG, Minigun, RPG, Reloads, Scope ADS, Hit Markers, Headshots, Kill Confirm, Explosives, Handling, UI | included below | Native `.ogg` from source archive (no bloat WAVs bundled) |
| `chisper-sci-fi-weapon-sound-effects.zip` | `app/src/main/assets/audio/default_sfx/{weapons,mechanics,combat_feedback,tactical_items,pve_enemies}/` | Curated `.ogg` blasters, lasers, railgun, plasma, ion, EMP, energy reload, dry fire, overheat vent, hit-stun zap, QR scan beep, drone short-circuit | included below | Primary audio identity for Kenney Blaster Kit |
| `free-scifi-weapons-sounds-audio.zip` | `app/src/main/assets/audio/default_sfx/{weapons,mechanics,combat_feedback,pve_enemies}/` | Blaster rifle, power cell insert, jam, low-power warning, drone laser fire (`.wav` → `.ogg`) | included below | Compact mono `.ogg` |
| `FREE FPS SFX Pack.zip` | `app/src/main/assets/audio/default_sfx/{mechanics,combat_feedback,tactical_items,pve_enemies,ui_and_bgm}/` | Sniper equip, scope denied, flashlight on/off, player warning, grapple, footsteps, jump, robot/drone deaths (`.wav` → `.ogg`) | included below | Compact mono `.ogg` |
| `Free Dynamic Loops.zip` | `app/src/main/assets/audio/default_sfx/{pve_enemies,ui_and_bgm}/` | Zombie/monster vocal cues, Victory & Boss stingers, 4 dynamic BGM loops (`.wav` → `.ogg`) | included below | Compressed Vorbis loops for `MediaPlayer` |
| `Gunner.mp3` & `SPR - 208.mp3` | `app/src/main/assets/audio/default_sfx/weapons/` | 2 standalone weapon MP3 clips (`gunner_shot.mp3`, `sniper_spr208.mp3`) | 154.9 KB | Stored uncompressed via `noCompress` |
| **Total Categorized Audio Suite** | `app/src/main/assets/audio/default_sfx/` | **121 clips across 6 subfolders** (`weapons` 39, `mechanics` 31, `tactical_items` 19, `combat_feedback` 15, `ui_and_bgm` 9, `pve_enemies` 8) | **3.71 MB** | Full per-file provenance in [`assets_manifest.md`](assets_manifest.md) |
| 7 UI Reference Screenshots (**Deduplicated**) | `references/ui_screenshots/` | `.jpg` / `.png` (7 unique files; duplicate `272b874dd330a68194ce83167985809e.png` in Drive deduplicated) | 1.07 MB | Analyzed in Section 2 |

---

## 7. 3D Asset Sourcing & Optimization Pipeline

To expand Armax beyond the imported weapon packs with **enemies, drones, zombies, medkits, ammo crates, and supply drops**, follow this dual pipeline:

### 7.1 Meshy AI Pipeline (Custom Hero Assets)
1. **Generate**: Use Meshy AI **Text-to-3D** or **Image-to-3D** with clear silhouettes and *Symmetry = On* for mechanical props (drones, turrets, crates, blasters) and *A-pose / T-pose* for humanoid zombies.
2. **Remesh (Triangle Topology)** — strict mobile poly budgets:
   - **Blasters / Attachments / Medkits / Crates**: `4,000 – 8,000` triangles max (prefer `<= 3,000` tris for attachments).
   - **Solo Drones / Turrets**: `4,000 – 7,500` triangles max.
   - **Zombies / Boss Units**: `<= 10,000` triangles max (rigged low-poly LOD0, `<= 4,000` LOD1).
3. **Textures**: Bake PBR maps (`albedo`, `roughness/metallic`, optional `normal`/`emissive`) capped at **`512×512` (mobile default)** or **`1024×1024` (hero weapons only)**. Avoid 2K/4K textures in APK assets.
4. **Export**: Export as binary **`.glb`** (single self-contained file) and store under `app/src/main/assets/models/meshy/<category>/`.
5. **Post-check**: Verify bounding box scale (`1 unit = 1 meter`), pivot at grip/base, forward axis `-Z`, and run `gltfpack` or Blender decimation if file size exceeds `1.5 MB` per asset.

### 7.2 Open-Source CC0 / Free Asset Sources
| Source | License | Best Asset Categories for Armax |
| --- | --- | --- |
| **Kenney.nl** | CC0 (Public Domain) | Additional modular kits (Space Kit turrets/drones, Mini Arena crates, UI crosshair/icon vectors, particle sprites) |
| **Quaternius.com** | CC0 | Low-poly rigged Zombies, Sci-Fi Robots/Drones, Medkits, Ammo Boxes, Modular Sci-Fi environments |
| **Poly Pizza** | CC0 / CC-BY (verify per model) | Lightweight stylized props, helmets, shields, beacons, tactical radios |
| **OpenGameArt.org** | CC0 / CC-BY | Ambient tactical wind/loop beds, UI clicks, hit-marker ticks, explosion/drone hum SFX |

---

## 8. Device Compatibility & Verification Checklist

- [ ] **OPPO F11 (Android 11 / API 30 / Helio P70 / No ARCore)**: Runs in `STANDARD_NON_AR` mode using CameraX + gyro/compass; default graphics preset auto-selects `LOW` / `BALANCED`; 600ms hit-stun & SoundPool operate with zero ANR.
- [ ] **iQOO Z10x (Android 15 / API 35 / 16 KB page alignment)**: All native `.so` files stored uncompressed (`useLegacyPackaging = false`); zero `NoSuchMethodError` from JDK 21 `SequencedCollection`; optional ARCore auto-detected cleanly.
- [ ] **Strict Landscape Lock**: Every Activity sets `android:screenOrientation="sensorLandscape"` and `android:configChanges="orientation|screenSize|screenLayout|keyboardHidden"`.
- [ ] **CI/CD**: `.github/workflows/build-apk.yml` runs `./gradlew test assembleDebug` on every push (uploading Debug APK artifact) and supports `workflow_dispatch` to build `Armax-v1.0-promyth74.apk`.
