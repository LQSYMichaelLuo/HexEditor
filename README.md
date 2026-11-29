# Hex Editor

A modern Material Design 3 Hex Editor for Android, built with Jetpack Compose.

![Android](https://img.shields.io/badge/Platform-Android-green)
![Kotlin](https://img.shields.io/badge/Kotlin-2.x-blue)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material3-purple)
![minSdk](https://img.shields.io/badge/minSdk-25-orange)

## Features

- **Hex View** — Classic offset + hex + ASCII layout
- **In-place Editing** — Tap any byte and type hex digits (high/low nibble)
- **File Growth** — Writing past the end of the file automatically expands it
- **Adaptive Layout**
    - Phone: Hex grid on top, editor panel at the bottom
    - Tablet / large screen: Side-by-side layout
- **Fast Scroller** — Drag the scrollbar with live offset preview
- **Open / Create / Save As** — System document picker support
- **Liquid Glass Theme** (optional) — Translucent, fluid, blurred Material You style UI
- **Material 3 Expressive** — Modern components and motion

## Screenshots

> *Screenshots coming soon*

## Requirements

- Android 7.1 (API 25) or higher
- Android Studio Ladybug / Meerkat or newer (recommended)

## Build & Run

```bash
git clone https://github.com/LQSYMichaelLuo/HexEditor.git
cd HexEditor
./gradlew :app:assembleDebug
```

Or simply open the project in Android Studio and click **Run**.

Pre-built APKs are also available in the repository:

- `app/debug/app-debug.apk`
- `app/release/app-release.apk`

## Tech Stack

| Component              | Technology                          |
|------------------------|-------------------------------------|
| Language               | Kotlin                              |
| UI                     | Jetpack Compose + Material 3        |
| Architecture           | Single Activity + Navigation Compose + ViewModel |
| File Access            | Storage Access Framework (SAF)      |
| Min SDK / Target SDK   | 25 / 37                             |
| Extra Effects          | Kyant Backdrop (Liquid Glass)       |

## Project Structure

```
app/src/main/java/io/github/lqsymichaelluo/hexeditor/
├── MainActivity.kt
├── MainViewModel.kt
├── NavGraph.kt / MainNavGraph.kt
├── HomeScreen.kt              # Open / New file
├── HexEditorScreen.kt         # Main editor screen + drawer
├── HexEditorComponents.kt     # Hex grid, scroller, editor panel
├── SettingsScreen.kt
├── AppFlags.kt                # Shared state
├── FileReader.kt
└── ui/theme/                  # Color, Type, Theme
```

## Usage

1. Launch the app
2. Tap **Choose the file** to open an existing file, or **Create new file**
3. Tap any byte in the hex view to select it
4. Type hex digits on the keyboard / panel (first digit = high nibble, second = low nibble)
5. Use **Save as** in the top bar to export the modified file

## Optional: Liquid Glass

Go to **Settings** and enable **Using liquid glass effects**.  
The UI will switch to a translucent, fluid, blurred style powered by the Backdrop library.

## License

This project currently has no explicit license file.  
Please contact the author if you wish to use or distribute it.

## Author

**LQSYMichaelLuo**  
GitHub: [https://github.com/LQSYMichaelLuo](https://github.com/LQSYMichaelLuo)

---

*A Material Hex Editor.*
```