# RAMP Android — Rust Audiophile Music Player

> A native, high-performance Hi-Res Android music player powered by a **Rust audio core (`symphonia`, `lofty`, 10-band Biquad DSP, UniFFI)** and a **60/120Hz Jetpack Compose** interface — featuring **7 UI Design Themes**, **10 Accent Color Themes**, **4-Way Navigation**, a **Poweramp-inspired Sound Hub & Signal Chain Inspector**, **fluid 32-band spectrum & analog VU meters**, **synced lyrics with offline Romaji & translation**, and **Daily / Weekly / Monthly / Yearly Listening Analytics**.

![Rust](https://img.shields.io/badge/Rust-Edition%202024-orange?logo=rust)
![Android](https://img.shields.io/badge/Android-API%2026%2B-3ddc84?logo=android)
![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose)
![Audio](https://img.shields.io/badge/Audio-Symphonia%200.5%20%2B%20Lofty%200.22-f0c258)
![DSP](https://img.shields.io/badge/DSP-10--Band%20Biquad%20EQ-1ac688)

Companion Android edition of [**RAMP Desktop**](https://github.com/ElCarr16/RAMP).

---

## Features

### Native Rust Hi-Res Audio Engine (`ramp_core`)
- **Multi-Format Decoding**: Decodes `FLAC`, `ALAC`, `WAV`, `AIFF`, `MP3`, `AAC/M4A`, `OGG/Vorbis`, and `MKV` directly in Rust via `symphonia` — zero reliance on Android `MediaPlayer`.
- **Automatic Quality Classification**: Extracts technical metadata (`sample rate`, `bit depth`, `bitrate`, `channels`, `file size`) via `lofty` and badges tracks automatically:
  - **HI-RES**: Lossless at `> 44.1 kHz` or `≥ 24-bit`
  - **SQ (Lossless)**: CD-quality lossless (`16-bit / 44.1 kHz`)
  - **HQ**: Lossy audio at `≥ 256 kbps` or `≥ 48 kHz`
  - **STD**: Standard bitrate audio
- **Poweramp-Style Audio Output & Sound Hub**:
  - Configurable output encoding (`Auto`, `PCM Float 32-bit`, `PCM 16-bit`), target sample rate (`Native`, `44.1 kHz`, `48 kHz`, `96 kHz`, `192 kHz`, `384 kHz`), buffer performance profiles, **Bit-Perfect Mode**, **True Gapless Playback (0 ms)**, **Auto-Switch EQ per Output Device** (`USB DAC` / `Bluetooth` / `Wired` / `Speaker`), **A–B Loop Repeat**, **Audio Focus Mode** (`Pause` / `Duck` / `Ignore`), **Crossfade**, and **Micro Fade-In (Anti-Pop)**.
  - **Audio Info Signal Chain Flowchart**: Interactive vertical signal-path diagram showing real-time track format, Rust decoder, resampler, DSP stage, active `AudioTrack` output, connected hardware device (`USB DAC` / `Bluetooth` / `Wired` / `Speaker`), latency estimate, and Fidelity / DSP scores.
- **Persistent Background Playback**: Foreground `RampPlaybackService` with `MediaSessionCompat`, lock-screen/notification controls, headset button handling, playback speed (`0.5× – 2.0×`), and sleep timer.

### 10-Band Biquad DSP & Equalizer Pro
- **ISO 10-Band Graphic EQ**: Real-time stereo RBJ peaking biquad IIR filters (`31 Hz – 16 kHz`, `±12 dB`) with a live analytical frequency response curve (`20 Hz – 20 kHz`).
- **9 Built-in Audiophile Presets + Custom Profiles + AutoEQ Import**: Save/delete custom EQ profiles or import headphone correction profiles directly from AutoEQ `.txt` files.
- **Tone & Spatial DSP**: Independent **Bass** & **Treble** shelving filters, **Preamp** with transparent `tanh` soft-limiter, **L/R Balance**, **Stereo Width**, **Headphone Crossfeed**, and **ReplayGain** (`Off` / `Track` / `Album`).

### 5-Stage Now Playing Studio
- **Cover Stage**: Ambient blurred backdrop with dominant-color reactive aura, dual-axis swipe gestures (horizontal track skip / vertical drag-to-dismiss), and double-tap ±10s seek.
- **Vinyl Stage**: Rotating turntable platter (`withFrameNanos` 60/120Hz) with smooth tonearm physics and tap-to-play/pause.
- **VU & Fluid Spectrum Visualizer**: Off-thread PCM spectrum polling rendered at 60/120Hz with 32-band Catmull-Rom smooth interpolation, gravity peak-hold dots, **32-Bar / Wave / Mirror** modes, and vintage **Dual Analog VU** dials.
- **Synced Lyrics Stage**:
  - Reads embedded tags, sidecar `.lrc` files, manual `.lrc` import, or searches online via **LRCLIB**.
  - **Offline Japanese Kanji → Romaji** conversion powered by Rust `lindera` + `wana_kana`.
  - One-tap lyrics translation (`Dual Line` / `Replace`), sync offset (`±0.5s`), and **pinch-to-zoom / `A-` `A+`** font scaling (`70% – 200%`).
- **EQ Pro Stage**: Compact 2-tab layout (*10-Band Equalizer* | *Tone & DSP*).
- **Samsung One UI Wavy Seek Bar**: Animated sine-wave progress bar with floating scrub preview bubble.

### 7 UI Design Themes, 10 Accent Colors & 4-Way Navigation
- **7 UI Design Styles** (Dark & Light modes):
  - **Minimalist** *(default)*, **Glassmorphism**, **Neo-Brutalism**, **Neumorphism**, **Claymorphism**, **Editorial**, and **Retro-Futuristic**.
- **10 Accent Color Themes**: *Electric Cyan*, *Amber Gold*, *Emerald Mint*, *Studio Crimson*, *Royal Violet*, *Sunset Coral*, *Deep Cobalt*, *Sakura Rose*, *Acid Lime*, and *Titanium Mono*.
- **4-Way Customizable Navigation** (independently selectable for **Library** and **Now Playing**):
  - **Upper Navbar** (*Navbar Atas*), **Bottom Navbar** (*Navbar Bawah*), **Left Sidebar** (*Sidebar Kiri*), and **Right Sidebar** (*Sidebar Kanan*) — fully responsive across Portrait and Landscape orientations.

### Poweramp-Style Library, Playlists & Analytics Pro
- **Instant Persistent Library & Clean Filtering**: Incremental `MediaStore` scanning cached locally, plus instant **Folder Blacklist** and **Short-Clip Duration Filter** (`>= 15s / 30s / 60s`).
- **Home Screen Widgets & Interactive Queue**: 4×1 Compact & 4×2 Studio Android Home Screen Widgets with live cover art & transport controls, plus interactive Queue reordering, removal, and **Save Queue as Playlist**.
- **Share Cards & Full Backup/Restore**: Export aesthetic `1080×1350` PNG **Lyric Cards** and **Song of the Day Spotlight Cards**, plus 1-file `.ramp-backup.json` backup & restore for playlists, stats, EQ profiles, and settings.
- **Full View Modes & Sorting Everywhere**: Switch between *Compact List*, *Detail List*, *Small Grid*, and *Large Grid* and sort ascending/descending by *Title*, *Artist*, *Album*, *Quality*, or *Duration* across Tracks, Artists, Albums, Genres, Folders, Favorites, History, and Playlists.
- **Poweramp-Style Playlist Manager**:
  - Multi-select (*All*, *Range*, batch add/queue/play-next/remove/share/tag-edit/cover-art), continuous drag-to-reorder (including multi-item group drag with edge auto-scroll).
  - Batch multi-file playlist import & export (`.m3u8` and portable `.ramp.json` compatible with RAMP Desktop).
- **Listening Stats Pro**:
  - **Daily, Weekly, Monthly, Yearly & All-Time** views with interactive trend bar charts, daily session goal progress, active day streak, top genres, and period-specific **Top Songs / Top Albums / Top Artists**.
  - **Today's Spotlight**: Dedicated **Song of the Day**, **Album of the Day**, and **Artist of the Day** cards with one-tap playback.
- **Online Utilities**: Online cover art search, tag editor, and optional **ListenBrainz** scrobbling.
- **Bilingual UI**: Switch seamlessly between **Bahasa Indonesia** and **English**.

---

## Project Architecture

```text
RAMP-ANDROID/
├── build-rust.ps1                       # Cross-compiles Rust core (arm64-v8a & x86_64) + UniFFI bindings
├── rust-core/
│   ├── Cargo.toml                       # Rust crate ("ramp_core", Edition 2024)
│   └── src/
│       ├── lib.rs                       # UniFFI exports, cover/lyrics extraction & AutoEQ parser
│       ├── decoder.rs                   # Streaming Symphonia audio decoder + real-time DSP pipeline
│       ├── dsp.rs                       # 10-band RBJ Biquad EQ, Tone, Balance, Stereo Width, Crossfeed, Limiter
│       ├── meter.rs                     # Lock-free real-time 16-band spectrum & dual-channel VU telemetry
│       ├── metadata.rs                  # Lofty Hi-Res audio metadata & quality tier classifier
│       ├── lyrics.rs                    # .lrc parser + offline Japanese Kanji/Kana to Romaji engine (lindera)
│       └── playlist.rs                  # Portable .m3u8 / .ramp.json import/export & multi-tier track matcher
└── android/
    └── app/src/main/java/com/ramp/audio/
        ├── MainActivity.kt              # Library UI, 4-way navigation, grid/sort engine, Settings & Mini Player
        ├── NowPlayingScreen.kt          # 5-stage Now Playing studio, wavy seek bar, lyrics & EQ Pro
        ├── PlaylistDetailView.kt        # Poweramp-style playlist detail, multi-select & drag-to-reorder
        ├── AudioInfoAndSoundHub.kt      # Poweramp-style Sound Hub & vertical Audio Info signal flowchart
        ├── VisualizerStage.kt           # 60/120Hz 32-band fluid spectrum (Bar/Wave/Mirror) & Dual Analog VU
        ├── StatsScreen.kt               # Daily/Weekly/Monthly/Yearly analytics & Song/Album/Artist of the Day
        ├── RampTheme.kt                 # 7 UI Design Styles, 10 Accent Colors, Dark/Light palettes & backdrops
        ├── RampPlaybackService.kt       # Foreground AudioTrack service, MediaSession & hardware output detection
        ├── MediaStoreScanner.kt         # Incremental MediaStore scanner + Rust lofty metadata enrichment
        ├── UserDataStore.kt             # Thread-safe JSON persistence (playlists, DSP, preferences, daily buckets)
        ├── CoverArtCache.kt             # Bounded concurrent LRU cover art decoder/cache
        ├── OnlineServices.kt            # LRCLIB lyrics, online cover/tag search, translation & ListenBrainz
        └── Strings.kt                   # Bilingual ID/EN localization & navigation/view enums
```

---

## Tech Stack & Core Dependencies

### Tech Stack
- **Audio & DSP Core**: Rust (Edition 2024), compiled to native `arm64-v8a` & `x86_64` shared libraries (`libramp_core.so`) via `cargo-ndk`.
- **FFI Bridge**: Mozilla UniFFI (`0.28`) + JNA for type-safe, zero-boilerplate Rust ↔ Kotlin bindings.
- **UI & Presentation**: Kotlin + Jetpack Compose (Material 3, custom Canvas 60/120Hz visualizers & 7 design themes).
- **Audio Output & Media Integration**: Native Android `AudioTrack` (PCM Float 32-bit / PCM 16-bit, up to `384 kHz`), `AudioManager` device routing, `MediaStore` incremental scanner, and `MediaSessionCompat` foreground playback service.
- **Build System**: Gradle `9.6` / Android Gradle Plugin `9.5` (JDK 17+, Android `minSdk 26` / `targetSdk 36`).

### Rust Core Dependencies (`rust-core/Cargo.toml`)
- [`symphonia`](https://crates.io/crates/symphonia) `0.5` — Pure-Rust multi-format audio demuxing & decoding (`FLAC`, `ALAC`, `WAV`, `AIFF`, `MP3`, `AAC/MP4`, `OGG/Vorbis`, `MKV`, `PCM`/`ADPCM`)
- [`lofty`](https://crates.io/crates/lofty) `0.22` — Hi-Res audio metadata, technical audio properties, embedded cover art, and embedded lyrics extraction
- [`uniffi`](https://crates.io/crates/uniffi) `0.28` — Multi-language FFI bindings generator for Kotlin/Android
- [`lindera`](https://crates.io/crates/lindera) `7.5.0` *(embedded IPADIC)* & [`wana_kana`](https://crates.io/crates/wana_kana) `5.0.1` — Offline Japanese Kanji/Kana tokenization and Romaji transliteration for lyrics
- [`serde`](https://crates.io/crates/serde) `1.0` & [`serde_json`](https://crates.io/crates/serde_json) `1.0` — Portable `.ramp.json` playlist serialization & interoperability with RAMP Desktop
- [`log`](https://crates.io/crates/log) `0.4` & [`android_logger`](https://crates.io/crates/android_logger) `0.14` — Structured logging routed to Android Logcat

### Android / Kotlin Dependencies (`android/app/build.gradle.kts`)
- **Jetpack Compose BOM** `2025.05.00` (`compose.ui`, `ui-graphics`, `material3`, `material-icons-extended`) — Declarative 60/120Hz UI & vector iconography
- **AndroidX Core & Activity** (`core-ktx:1.16.0`, `activity-compose:1.10.1`) — Edge-to-edge display, permissions, SAF document pickers & Compose host
- **AndroidX Media** (`media:1.7.0`) — `MediaSessionCompat`, lock-screen/notification transport controls & headset buttons
- **JNA for Android** (`net.java.dev.jna:jna:5.16.0@aar`) — Native runtime required by UniFFI Kotlin bindings

---

## Building from Source

### Prerequisites
- **Rust toolchain** (`rustup`) with Android targets:
  ```powershell
  rustup target add aarch64-linux-android x86_64-linux-android
  cargo install cargo-ndk
  ```
- **Android Studio** (SDK API 36 + **Android NDK** installed)
- **JDK 17+** (Android Studio bundled JBR works out of the box)

### 1. Build Rust Audio Core & Generate UniFFI Bindings
```powershell
.\build-rust.ps1
```
This builds `libramp_core.so` for `arm64-v8a` & `x86_64` into `android/app/src/main/jniLibs/` and generates Kotlin bindings in `android/app/src/main/java/uniffi/`.

### 2. Build Android APK
Open `android/` in **Android Studio**, or build via Gradle:
```powershell
cd android
.\gradlew assembleRelease
```
The release APK is generated at `android/app/build/outputs/apk/release/app-release.apk`.

---

## License

This project is developed as part of the **RAMP (Rust Audiophile Music Player)** ecosystem.
