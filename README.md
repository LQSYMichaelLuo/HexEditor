# Hex Editor

**A modern Material Design 3 Hex Editor for Android**, built entirely with **Jetpack Compose**.

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)](https://www.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.x-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![minSdk](https://img.shields.io/badge/minSdk-25-orange)](https://developer.android.com)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![GitHub stars](https://img.shields.io/github/stars/LQSYMichaelLuo/HexEditor?style=social)](https://github.com/LQSYMichaelLuo/HexEditor)

> A lightweight, smooth, fully Material You styled hexadecimal editor for Android.

---

## ✨ Features

- **Classic Hex View** — Offset + Hex + ASCII layout
- **In-place Editing** — Tap any byte and type hex digits (high / low nibble)
- **Multi-file Support** — Open multiple files and switch via the navigation drawer
- **Search** — Find bytes in Hex / Binary / Octal / Decimal / Text mode
- **Go to Offset** — Jump directly to any address
- **File Analysis** — Quick statistics of the current document (size, type detection, zero/0xFF count, ASCII ratio, entropy, top bytes, etc.)
- **Undo / Redo** — Multi-step operation history
- **Clipboard** — Copy & paste byte sequences
- **File Growth** — Writing past the end automatically expands the file
- **Adaptive Layout**
  - Phone: Hex grid on top, editor panel at the bottom
  - Tablet / large screen: Side-by-side layout
- **Fast Scroller** — Drag the scrollbar with live offset preview
- **Open / Create / Save As** — Full Storage Access Framework (SAF) support
- **Theme Options**
  - Light / Dark / Follow system
  - Dynamic Color (Material You)
  - Multiple palette styles (via MaterialKolor)
- **Material 3 Expressive** — Modern components and motion

---

## 📥 Download

You can download the latest pre-built APKs here:

- **[GitHub Releases](https://github.com/LQSYMichaelLuo/HexEditor/releases)** (recommended)

Direct APK links from the repository:

- [Debug APK](https://github.com/LQSYMichaelLuo/HexEditor/raw/master/app/debug/app-debug.apk)
- [Release APK](https://github.com/LQSYMichaelLuo/HexEditor/raw/master/app/release/app-release.apk)

---

## 📋 Requirements

- Android 7.1 (API 25) or higher
- Android Studio Ladybug / Meerkat or newer (recommended)

---

## 🚀 Build & Run

```bash
git clone https://github.com/LQSYMichaelLuo/HexEditor.git
cd HexEditor
./gradlew :app:assembleDebug
```

Or simply open the project in Android Studio and click **Run**.

---

## 🛠 Tech Stack

| Component              | Technology                                      |
|------------------------|-------------------------------------------------|
| Language               | Kotlin                                          |
| UI                     | Jetpack Compose + Material 3                    |
| Architecture           | Single Activity + Navigation Compose + ViewModel|
| File Access            | Storage Access Framework (SAF)                  |
| Min SDK / Target SDK   | 25 / 37                                         |
| Theming                | MaterialKolor (dynamic color & palette styles)  |
| Adaptive UI            | Compose Adaptive                                |

---

## 📁 Project Structure

```
app/src/main/java/io/github/lqsymichaelluo/hexeditor/
├── MainActivity.kt              # Entry point
├── MainApplication.kt
├── MainViewModel.kt             # Central state & document management
├── MainNavGraph.kt / NavGraph.kt
├── HomeScreen.kt                # Open / New file
├── HexEditorScreen.kt           # Main editor + drawer + top bar
├── HexEditor.kt                 # Core hex editor composable
├── HexEditorState.kt            # Per-document editor state
├── HexGrid.kt / HexGridRows.kt  # Hex grid rendering
├── HexScrollbar.kt              # Fast scroller
├── HexSearchPanel.kt            # Search UI
├── HexClipboardToolbar.kt
├── ByteDocument.kt              # Document model (efficient edit / insert / delete)
├── ByteSearch.kt                # Search engine (Hex/Bin/Oct/Dec/Text)
├── ByteClipboard.kt
├── SafByteSource.kt             # SAF-backed byte source
├── CacheManager.kt
├── Prefs.kt / AppFlags.kt / ThemeMode.kt
├── SettingsScreen.kt
├── AcknowledgmentsScreen.kt
└── ui/theme/                    # Color, Type, Theme
```

---

## 📖 Usage

1. Launch the app.
2. Tap **Open File** to open an existing file, or **New File** to create a blank one.
3. Tap any byte in the hex view to select it.
4. Type hex digits (first digit = high nibble, second = low nibble).
5. Use the top bar for:
  - **Search**
  - **Go to Offset**
  - **Undo / Redo**
  - **Save As**
  - **File Analysis**
6. Open the navigation drawer to manage multiple open files.

---

## ⚙️ Settings

- **Theme Mode** — Light / Dark / Follow system
- **Dynamic Color** — Use Material You colors from the wallpaper
- **Palette Style** — Multiple MaterialKolor styles when dynamic color is off
- **Clean Cache** — Clear temporary files used by the editor

---

## 📄 License

```
Copyright 2025-2026 LQSYMichaelLuo

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```

---

## 👤 Author

**LQSYMichaelLuo**  
GitHub: [https://github.com/LQSYMichaelLuo](https://github.com/LQSYMichaelLuo)

---

*A Material Hex Editor.*
