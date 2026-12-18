<div align="center">

<img src="docs/icon.png" width="112" alt="Hex Editor icon" />

# Hex Editor

**A modern Material 3 hex editor for Android, built entirely with Jetpack Compose.**

[English](README.md) · [简体中文](README.zh-CN.md) · [Release page](https://lqsymichaelluo.github.io/HexEditor/)

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)](https://www.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![minSdk](https://img.shields.io/badge/minSdk-25-orange)](https://developer.android.com)
[![Version](https://img.shields.io/badge/version-1.0.3-informational)](https://github.com/LQSYMichaelLuo/HexEditor/releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![GitHub stars](https://img.shields.io/github/stars/LQSYMichaelLuo/HexEditor?style=social)](https://github.com/LQSYMichaelLuo/HexEditor)

</div>

---

## ✨ Features

### Editing
- **Classic hex view** — offset, hex bytes and ASCII side by side
- **In-place editing** — tap a byte and type hex digits (high nibble, then low nibble)
- **Insert / delete** — grow a file automatically when writing past its end, or remove selected bytes
- **Undo / redo** — multi-step history per document
- **Clipboard** — copy and paste byte sequences as hex or UTF-8 text, with overwrite / append preview (up to 64 KiB at a time)
- **Quick select** — jump and select any address range by typing start and end offsets

### Search & navigation
- **Search** — Hex (with `?` wildcards), Binary, Octal, Decimal and UTF-8 text modes
- **Go to offset** — jump to any address in decimal or hex
- **Fast scroller** — drag the scrollbar with a live offset preview

### File analysis
- **Analysis report** — file size, estimated type, `0x00` / `0xFF` ratio, printable-character ratio, entropy, most frequent byte
- **Structure analysis** — parse the file with JSON templates and browse it as an expandable field tree; selecting a node highlights the matching bytes
- **32 built-in templates** — PNG, JPEG, GIF, BMP, TIFF, PSD, MP4, RIFF (WAV/AVI), Ogg, FLAC, MIDI, ZIP/ZIP64, 7z, GZIP, TAR, ELF, PE, Mach-O, DEX, WebAssembly, SQLite, PCAP, OpenType, PDF, AIFF, AU, ICO, NES, Android sparse and more
- **Template manager** — create, edit, import, export and restore templates (JSON, see the in-app manual)

### Files & system
- **Multiple files** — open several files at once and switch between them from the navigation drawer
- **Storage Access Framework** — open, create and save-as through SAF
- **Open from path** — open `/storage/...` paths directly; files in restricted folders such as `Android/data` need [Shizuku](https://shizuku.rikka.app/) or "All files access"
- **Share targets** — opens files sent from other apps with *Open with* and *Share*

### Look & feel
- **Adaptive layout** — hex grid on top with an editing panel below on phones; side-by-side on tablets and large screens
- **Theming** — light / dark / adaptive, Material You dynamic color, or MaterialKolor palettes with a custom seed color
- **Editor options** — font size and character display range
- **Localization** — English, Simplified Chinese, Traditional Chinese (HK / MO / TW)
- **Haptics** — tactile feedback while editing

---

## 📥 Download

Get the latest APK from **[GitHub Releases](https://github.com/LQSYMichaelLuo/HexEditor/releases)** — recommended.

Each release ships five APKs; pick the one that fits your device:

| File | Best for |
|------|----------|
| `HexEditor-arm64-v8a.apk` | Most phones (64-bit ARM) |
| `HexEditor-armeabi-v7a.apk` | Older 32-bit ARM devices |
| `HexEditor-x86_64.apk` | x86_64 emulators / devices |
| `HexEditor-x86.apk` | x86 emulators / devices |
| `HexEditor-universal.apk` | Any device — largest file |

> Prebuilt APKs are also kept in the repository under `app/release/`.

---

## 📋 Requirements

- Android 7.1 (API 25) or higher
- To build: JDK 17, Android SDK with API 37 (platform 37.2), Android Studio Ladybug / Meerkat or newer

---

## 🚀 Build & Run

```bash
git clone https://github.com/LQSYMichaelLuo/HexEditor.git
cd HexEditor
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`.

Or open the project in Android Studio and press **Run**.

Release builds can be created with `./gradlew :app:assembleRelease` (add your signing config).
Pushing a tag like `v1.0.3` triggers the [Release workflow](.github/workflows/release.yml), which builds and signs all ABI APKs and publishes a GitHub Release.

---

## 🛠 Tech Stack

| Component            | Technology |
|----------------------|------------|
| Language             | Kotlin 2.5 |
| UI                   | Jetpack Compose + Material 3 (BOM 2026.12) |
| Architecture         | Single Activity + Navigation Compose + ViewModel |
| File access          | Storage Access Framework, `lint-file`, Shizuku |
| Min / Target / Compile SDK | 25 / 37 / 37.2 |
| Theming              | MaterialKolor (Material 3) |
| Adaptive UI          | Compose Adaptive (`ListDetailPaneScaffold`) |
| Templates & parsing  | Gson + custom JSON template parser |
| Build                | AGP 9.5, Gradle wrapper |

---

## 📁 Project Structure

```
app/src/main/
├── java/io/github/lqsymichaelluo/hexeditor/
│   ├── MainActivity.kt            # Entry point
│   ├── MainViewModel.kt           # Document management & state
│   ├── HomeScreen.kt              # Open / new file
│   ├── HexEditorScreen.kt         # Editor, top bar, drawer
│   ├── HexEditor.kt               # Core editor composable
│   ├── HexGrid.kt                 # Hex / ASCII grid rendering
│   ├── HexScrollbar.kt            # Fast scroller
│   ├── HexSearchPanel.kt          # Search panel
│   ├── HexSelectorPanel.kt        # Quick select by address
│   ├── HexClipboardToolbar.kt     # Copy / paste / delete toolbar
│   ├── ByteDocument.kt            # Document model (edit / insert / delete)
│   ├── ByteSearch.kt              # Search engine
│   ├── SafByteSource.kt           # SAF-backed byte source
│   ├── ShizukuManager.kt          # Shizuku integration
│   ├── SettingsScreen.kt          # Settings
│   ├── TemplateManagerScreen.kt   # Template manager
│   └── structure/                 # Structure analysis engine + UI
│       ├── model/  parser/  template/  ui/
├── assets/templates/              # 32 bundled JSON templates
└── res/                           # Strings (en / zh-*), icons, themes
```

---

## 📖 Usage

1. Launch the app and choose **Open file** (SAF), **New file**, or **Open from path**.
2. Tap a byte to select it; type two hex digits to set it (first digit = high nibble).
3. Touch and hold, then drag, to select a range.
4. Use the top bar for **Search**, **Go to address**, **Undo / Redo**, **Save as**, **Analysis** and **Structure analysis**.
5. Open the navigation drawer to switch between or close open files.
6. To paste or delete, select bytes and use the clipboard toolbar.

---

## ⚙️ Settings

- **Theme mode** — Light / Dark / Adaptive
- **Dynamic color** — use Material You colors from the wallpaper
- **Theme color & palette style** — when dynamic color is off, pick a seed color and a MaterialKolor style
- **Editor config** — font size and the hex-to-ASCII display range
- **Template manager** — manage structure analysis templates
- **Clean cache** — remove temporary files used by the editor

---

## 📄 License

Licensed under the [Apache License 2.0](LICENSE).

```
Copyright 2025-2026 LQSYMichaelLuo
```

---

## 👤 Author

**LQSYMichaelLuo** — [GitHub](https://github.com/LQSYMichaelLuo)
