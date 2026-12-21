<div align="center">

<a href="#features">
  <img src="./docs/banner.svg" alt="Vibe Player — Pure AMOLED Video Player" width="100%" />
</a>

<br />
<br />

[![Platform](https://img.shields.io/badge/Platform-Android_7.0%2B-000000?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-000000?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Compose-Material_3-000000?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Media3](https://img.shields.io/badge/Media3-ExoPlayer_1.5.1-000000?style=for-the-badge&logo=googleplay&logoColor=white)](https://developer.android.com/media/media3)
[![Theme](https://img.shields.io/badge/AMOLED-%23000000_Pure_Black-FFFFFF?style=for-the-badge&labelColor=000000&color=FFFFFF)](#design-system)
[![Version](https://img.shields.io/badge/Release-v1.0-000000?style=for-the-badge)](#getting-started)

<p align="center">
  <strong>Zero clutter. Zero color noise. Zero ads.</strong><br />
  A Swiss-minimal, pure <code>#000000</code> AMOLED video player engineered with MX-class playback precision,<br />
  root parent/child folder browsing, direct in-app file management, live subtitle sync, and network streaming.
</p>

<p align="center">
  <a href="#features">Features</a> &nbsp;·&nbsp;
  <a href="#gesture-map">Gestures</a> &nbsp;·&nbsp;
  <a href="#live-subtitle-sync">Subtitles</a> &nbsp;·&nbsp;
  <a href="#network-streaming">Streaming</a> &nbsp;·&nbsp;
  <a href="#design-system">Design System</a> &nbsp;·&nbsp;
  <a href="#architecture">Architecture</a> &nbsp;·&nbsp;
  <a href="#getting-started">Build</a>
</p>

</div>

---

## Why Vibe Player?

Most mobile video players bury great playback engines under bright neon themes, cluttered tabs, ads, and flat media galleries. **Vibe Player** strips everything back to **pure black pixels (`#000000`) and crisp white typography (`#FFFFFF`)** — while packing every precision control power users expect from MX Player.

| Principle | How Vibe Player Delivers |
| :--- | :--- |
| **True AMOLED Minimalism** | `#000000` background everywhere — OLED pixels turn completely off, framed by hairline `#1F1F1F` dividers. |
| **Real Root Hierarchy** | Scans directly from `/storage/emulated/0`, showing **parent → child → video** folders and pruning empty/non-video directories. |
| **Direct File Control** | Requests `Allow access to manage all files` right on first launch so you can **delete, rename, move, hide, and share** files right inside the app. |
| **Live Scene Subtitle Sync** | Floating translucent **Sub Sync** bar sits cleanly at the top while the movie and subtitles keep playing live below. |
| **MX-Class Power** | `HW / HW+ / SW` decoders, **200% SW volume boost**, equalizer, A-B repeat, frame step, pinch-to-zoom, 2× hold, PiP, background play, and screenshots. |
| **Offline-First & Private** | 100% local Room database + DataStore preferences. No accounts, no tracking, no ad SDKs. |

---

## Features

### Root Storage Browser & File Manager
- **Parent / Child Tree from Root**: Opens at `Internal Storage` showing only video-bearing parent folders with live summaries like `3 folders · 24 videos`.
- **Interactive Breadcrumbs**: Jump instantaneously back up to any parent level or straight to root.
- **Smart Video Metadata**: Accurate resolution badges (`360p`, `480p`, `720p`, `1080p`, `2K`, `4K`) including **2.39:1 cinemascope widescreen movies**, file size, duration, `SUB` indicator, `NEW` badge, watched checkmarks, and inline resume progress bars.
- **Bright Frame Thumbnails**: Extracts preview frames via Coil Video past dark opening logos (around 10% into longer videos).
- **Full In-App File Operations**: Long-press any row for **multi-select**, or use the overflow menu to:
  - `Delete` files or entire folders permanently from storage (with MediaScanner + Room cleanup)
  - `Rename` files/folders cleanly while preserving extensions
  - `Move to Folder` using an integrated directory picker
  - `Hide / Restore` folders (manage hidden folders anytime inside Settings)
  - `Share` single or multiple videos via `FileProvider`
  - `Properties` inspector showing resolution, bitrate, frame rate, MIME type, audio presence, sidecar subtitle, and modified date
- **Instant Search & Sorting**: Filter folders and videos globally by name or path; sort by **Name**, **Date Modified**, **File Size**, or **Duration** (ascending / descending).
- **Quick Resume FAB**: Minimal pure white play button resumes your last watched video right where you left off.
- **External `ACTION_VIEW` Support**: Open local or networked `video/*` files directly from any file manager or browser.

---

### Gesture Map

Every MX Player touch gesture is wired into one unified, responsive gesture layer (each individually toggleable in **Settings → Gestures**):

```text
┌──────────────────────────────────────────────────────────────────────────────┐
│                     HOLD ANYWHERE (420ms) ──▶  2.0× Speed                    │
│                   PINCH (2 Fingers)       ──▶  Zoom 25%–400% + Pan           │
│                                                                              │
│  ┌─────────────────────┐  ┌─────────────────────┐  ┌─────────────────────┐   │
│  │                     │  │                     │  │                     │   │
│  │   ↑  Brightness     │  │                     │  │   ↑  Volume + Boost │   │
│  │      (1% – 100%)    │  │   Double-Tap Center │  │      (0% – 200%)    │   │
│  │   ↓                 │  │    Play  /  Pause   │  │   ↓                 │   │
│  │                     │  │                     │  │                     │   │
│  │  Double-Tap Left    │  │  ←  Drag to Scrub → │  │  Double-Tap Right   │   │
│  │   Rewind (−10s)     │  │   Live Delta Time   │  │   Forward (+10s)    │   │
│  │                     │  │                     │  │                     │   │
│  └─────────────────────┘  └─────────────────────┘  └─────────────────────┘   │
│                                                                              │
│  ┌────────────────────────────────────────────────────────────────────────┐  │
│  │   BOTTOM 18% · Horizontal Swipe ──▶ Jump to Prev / Next Subtitle Cue   │  │
│  └────────────────────────────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────────────────────────────────────┘
```

> **Note:** Hardware volume keys also step seamlessly all the way from `0%` up to **`200%` SW Boost** during playback.

---

### Live Subtitle Sync

<p>Vibe Player renders subtitles in <strong>strictly pure white &amp; black monochrome</strong> — no garish color pickers — with instant real-time control:</p>

- **Floating Live `Sub Sync` Bar**: Tap the **`Sub Sync`** quick pill (or **Adjust Sync Live on Video** inside the subtitle sheet) to dismiss the main controls and keep the **movie scene and bottom subtitles completely unobstructed**.
  - Fine-tune live with **`-1.0s` · `-0.1s` · `0.0s` · `+0.1s` · `+1.0s`** (`±60s` range, instant `100ms` update even when paused)
  - **`-5s` Replay** button to immediately re-check the exact spoken line
  - Inline **Play / Pause** and **Done** buttons
- **Formats**: Sidecar auto-detection & picker for `.srt`, `.vtt`, `.ass`, `.ssa`, `.sub`, plus full embedded Media3 text track selection.
- **Persian & Unicode Encodings**: Switch instantly between **`UTF-8`**, **`Windows-1256 (Persian / Arabic)`**, **`ISO-8859-1`**, and **`UTF-16`** without restarting the video.
- **Minimal Styling**: Font size (`12sp–44sp`), bottom margin offset, bold toggle, drop shadow outline, and pure black translucent box.

---

### Audio, Equalizer & 200% Boost

- **200% Software Volume Boost**: Uses Android `LoudnessEnhancer` (`0` to `+1200 mB` gain) seamlessly beyond 100% system volume.
- **Multi-Band Equalizer**: Real-time sliders with one-tap presets: `Flat`, `Bass`, `Cinema`, `Vocal`, `Night`, `Treble`, and `Custom`.
- **Bass Boost**: Dedicated `0% – 100%` strength slider.
- **Multi-Track Audio & Sync**: Switch embedded audio tracks (with language, codec & channel count tags), disable audio, or fine-tune audio sync (`±5.0s` in `50ms / 250ms` steps).

---

### Network Streaming

Open any live or on-demand URL right from the top bar globe icon:

| Protocol / Format | Support |
| :--- | :--- |
| **HTTP / HTTPS Progressive** | Full MP4, MKV, WebM, MOV, AVI via OkHttpDataSource |
| **HLS (`.m3u8`)** | Adaptive live & VOD streaming (`media3-exoplayer-hls`) |
| **DASH (`.mpd`)** | Adaptive bitrate streaming (`media3-exoplayer-dash`) |
| **SmoothStreaming** | Microsoft SmoothStreaming (`media3-exoplayer-smoothstreaming`) |
| **RTSP** | Live camera & media feeds (`media3-exoplayer-rtsp`) |

- Optional **Custom Title**, **`User-Agent`**, and **`Referer`** HTTP headers per stream.
- **Recent Streams History** stored locally in Room for instant one-tap replay or deletion.

---

### Playback Tools & MX Settings

<details>
<summary><strong>Expand Full Player Tools & Settings Matrix</strong></summary>

<br />

**Decoder & Video Engine**
- Instant **`HW` / `HW+` / `SW`** decoder pill switcher + automatic **`HW → SW` fallback** on codec error
- Aspect ratio cycle: **`Fit` · `Stretch` · `Crop` · `100%` · `16:9` · `4:3`**
- Playback speed: **`0.25×` – `4.00×`** (`0.05×` steps) + quick presets (`0.5×`, `0.75×`, `1×`, `1.25×`, `1.5×`, `2×`, `3×`)
- **A-B Repeat** with crisp white timeline markers on the seekbar
- **Frame-by-Frame Stepping** (`Frame -1` / `Frame +1`)
- **Sleep Timer** (`15m`, `30m`, `45m`, `60m`, `90m`, or **End of current video**)
- **Background Audio Play** via foreground `MediaSessionService` with media notifications
- **Picture-in-Picture (PiP)** matching exact video aspect ratio (button + auto-enter on leaving app)
- **Frame Screenshot** via `PixelCopy` saved directly to `Pictures/VibePlayer`
- **Screen Lock** (blocks all touch gestures except revealing the floating unlock icon)
- **Elapsed / Remaining Time** tap toggle on the seekbar timecode
- **Repeat Modes** (`Off`, `Repeat One`, `Repeat All`) & **Shuffle**

**MX-Style Settings Categories**
- **List**: thumbnails toggle, file extensions toggle, `NEW` badge toggle, hidden folders manager
- **Player & Controls**: orientation preference (`Match Video`, `Sensor`, `Landscape`, `Portrait`), resume behavior (`Auto Resume`, `Ask`, `Start Over`), double-tap seek interval (`5s / 10s / 15s / 30s`), auto-play next, keep screen on, default background play
- **Gestures**: individual switches for brightness, volume, seek, double-tap, pinch-zoom, long-press 2×, and subtitle cue swipe
- **Decoder**: default decoder (`HW / HW+ / SW`) & automatic SW fallback
- **Audio**: toggle 200% software volume boost
- **Subtitle**: auto-load matching local subtitles, default encoding, font size, bold, black backdrop box
- **General & Storage**: All Files Access status shortcut & Clear Playback History

</details>

---

## Design System

**Aesthetic Direction:** *Pure AMOLED Swiss Minimalism*

### Monochrome Palette

| Token | Hex | Swatch | Role |
| :--- | :--- | :---: | :--- |
| `PureBlack` | `#000000` | ![#000000](https://placehold.co/18x18/000000/000000.png) | Primary AMOLED background, player canvas, launcher icon bg |
| `SurfaceBlack` | `#0A0A0A` | ![#0A0A0A](https://placehold.co/18x18/0A0A0A/0A0A0A.png) | Subtle recessed surfaces & chips |
| `SheetBlack` | `#101010` | ![#101010](https://placehold.co/18x18/101010/101010.png) | Bottom sheets, dialogs, selection bar |
| `HairlineBorder` | `#1F1F1F` | ![#1F1F1F](https://placehold.co/18x18/1F1F1F/1F1F1F.png) | `0.5dp`–`0.75dp` structural dividers |
| `SubtleBorder` | `#2C2C2C` | ![#2C2C2C](https://placehold.co/18x18/2C2C2C/2C2C2C.png) | Outlined buttons, frames & badges |
| `MutedSilver` | `#9A9A9A` | ![#9A9A9A](https://placehold.co/18x18/9A9A9A/9A9A9A.png) | File sizes, folder counts & secondary captions |
| `PureWhite` | `#FFFFFF` | ![#FFFFFF](https://placehold.co/18x18/FFFFFF/FFFFFF.png) | Primary text, active states, seekbar, play mark |

### Bundled Typography (`res/font/`)
- **`Space Grotesk`** — Brand title, headings, and folder hierarchy titles
- **`Inter`** — File listings, menus, dialogs, and high-legibility subtitles
- **`JetBrains Mono`** — Non-jittering timecodes, `HW/SW` badges, playback speeds, and sync offsets

### Adaptive App Icon
Ultra-minimal pure white rounded-corner **Play triangle** optically centered on a completely flat `#000000` background (`mdpi` through `xxxhdpi` + `anydpi-v26` adaptive round & square icons).

---

## Architecture

Clean **MVVM** architecture with Jetpack Compose, Kotlin Coroutines/Flow, and strict local persistence:

```text
┌──────────────────────────────────────────────────────────────────────────────┐
│                         Vibe Player UI (Jetpack Compose)                     │
│  ┌──────────────────┐  ┌────────────────────────┐  ┌──────────────────────┐  │
│  │ Permission Gate  │  │ Root Folder & Video    │  │ Fullscreen Player    │  │
│  │ (All Files       │─▶│ Browser (Parent/Child, │─▶│ (Media3 Surface,     │  │
│  │  Access Onboard) │  │  Search, Multi-Select, │  │  Gesture Layer, Live │  │
│  └──────────────────┘  │  Delete, Stream Sheet) │  │  Sub Sync, EQ, PiP)  │  │
│                        └───────────┬────────────┘  └──────────┬───────────┘  │
│                                    │                          │              │
│                        ┌───────────▼────────────┐             │              │
│                        │ MX-Style Settings      │             │              │
│                        │ (List/Player/Dec/Sub)  │             │              │
│                        └───────────┬────────────┘             │              │
└────────────────────────────────────┼──────────────────────────┼──────────────┘
                                     │                          │
┌────────────────────────────────────▼──────────────────────────▼──────────────┐
│                    ViewModels & Playback Orchestration                       │
│  ┌───────────────────────────────┐    ┌───────────────────────────────────┐  │
│  │ BrowserViewModel              │    │ PlayerViewModel + PlaybackService │  │
│  │ • Root tree scan & pruning    │    │ • Media3 ExoPlayer (HW/HW+/SW)    │  │
│  │ • Breadcrumb navigation stack │    │ • AudioEffects (EQ + 200% Boost)  │  │
│  │ • Delete / Rename / Move      │    │ • SubtitleParser (SRT/VTT/ASS)    │  │
│  │ • Search / Sort / Hide        │    │ • A-B Repeat / Sleep / PiP / BG   │  │
│  └──────────────┬────────────────┘    └─────────────────┬─────────────────┘  │
└─────────────────┼───────────────────────────────────────┼────────────────────┘
                  │                                       │
┌─────────────────▼───────────────────────────────────────▼────────────────────┐
│                       Local Data & System Layer                              │
│  ┌─────────────────────┐  ┌──────────────────────┐  ┌─────────────────────┐  │
│  │ RootStorageScanner  │  │ Room Database        │  │ DataStore Prefs     │  │
│  │ FileOperationsMgr   │  │ • VideoProgress      │  │ • Gesture Toggles   │  │
│  │ (/storage/emulated/0│  │ • NetworkStream      │  │ • Subtitle Style    │  │
│  │  + MediaScanner)    │  │ • HiddenFolder       │  │ • Decoder & Player  │  │
│  └─────────────────────┘  └──────────────────────┘  └─────────────────────┘  │
└──────────────────────────────────────────────────────────────────────────────┘
```

### Tech Stack

| Layer | Library / Version |
| :--- | :--- |
| Language | Kotlin `2.4.21` |
| UI Framework | Jetpack Compose (BOM `2024.09.00`) + Material 3 |
| Playback Engine | Jetpack Media3 `1.5.1` (`exoplayer`, `hls`, `dash`, `rtsp`, `smoothstreaming`, `datasource-okhttp`, `ui`, `session`) |
| Networking | OkHttp `4.10.0` (custom `User-Agent` & `Referer` header support) |
| Thumbnails | Coil `2.7.0` + `coil-video` |
| Local Database | Room `2.7.0` (with KSP `2.3.14`) |
| Preferences | Jetpack DataStore Preferences `1.1.7` |
| Concurrency | Kotlin Coroutines `1.10.2` + `StateFlow` / `collectAsStateWithLifecycle` |
| Android SDK | `minSdk 24` · `targetSdk 36` · `compileSdk 36` |

---

## Permissions

| Permission | Purpose |
| :--- | :--- |
| `MANAGE_EXTERNAL_STORAGE` | Browse parent/child folders from storage root and directly delete, rename, or move video files inside the app (Android 11+). |
| `READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE` | Legacy fallback for Android 10 and below (`maxSdkVersion 32/29`). |
| `INTERNET` / `ACCESS_NETWORK_STATE` | Play `HTTP/HTTPS`, `HLS`, `DASH`, `SmoothStreaming`, and `RTSP` network streams. |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Keep audio playing in the background with media notification controls. |
| `POST_NOTIFICATIONS` | Display background playback media notifications. |
| `MODIFY_AUDIO_SETTINGS` | Enable equalizer, bass boost, and 200% `LoudnessEnhancer` software boost. |
| `WAKE_LOCK` | Prevent playback interruption when the screen dims or in background mode. |

---

## Getting Started

### Prerequisites
- **Android Studio** (latest stable with JDK 11+)
- Android device or emulator running **Android 7.0 (API 24)+**

### Build & Run

```bash
# 1. Clone the repository
git clone <your-repo-url>
cd Vibe-Player

# 2. Build the debug APK
./gradlew assembleDebug

# 3. Install on a connected device
./gradlew installDebug
```

> On first launch, grant **`Allow access to manage all files`** when prompted so Vibe Player can scan your full root directory tree and enable direct file management.

---

<div align="center">

<br />

**Vibe Player** · *Crafted in pure `#000000` and `#FFFFFF`.*

<sub>Built with Kotlin · Jetpack Compose · Media3 ExoPlayer · Room · DataStore</sub>

</div>
