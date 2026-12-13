# Hex Editor

**一款现代化的 Material Design 3 安卓十六进制编辑器**，完全使用 **Jetpack Compose** 构建。

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)](https://www.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.x-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![minSdk](https://img.shields.io/badge/minSdk-25-orange)](https://developer.android.com)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![GitHub stars](https://img.shields.io/github/stars/LQSYMichaelLuo/HexEditor?style=social)](https://github.com/LQSYMichaelLuo/HexEditor)

> 轻量、流畅、完全 Material You 风格的 Android 十六进制编辑器。

---

## ✨ 功能特性

- **经典十六进制视图** — Offset + Hex + ASCII 三栏布局
- **原地编辑** — 点击任意字节即可输入高/低半字节（nibble）
- **多文件支持** — 同时打开多个文件，通过侧边导航抽屉快速切换
- **强大搜索** — 支持 Hex / Binary / Octal / Decimal / Text 多种模式
- **跳转到偏移** — 快速定位到任意地址
- **文件分析** — 一键查看文件大小、类型检测、零字节/0xFF 统计、ASCII 占比、熵值、高频字节等
- **完整撤销/重做** — 支持多步操作历史
- **剪贴板** — 复制/粘贴字节序列
- **文件自动扩展** — 写入超出文件末尾时自动增长
- **自适应布局**
    - 手机：上方 Hex 网格 + 下方编辑面板
    - 平板/大屏：左右分栏布局
- **快速滚动条** — 拖动滚动条实时显示偏移预览
- **完整文件操作** — 基于 Storage Access Framework（SAF）的打开 / 新建 / 另存为
- **主题系统**
    - 浅色 / 深色 / 跟随系统
    - Material You 动态取色
    - 多种 MaterialKolor 调色板风格
- **Material 3 Expressive** — 现代组件与流畅动效

---

## 📥 下载

你可以在这里下载最新的预编译 APK：

- **[GitHub Releases](https://github.com/LQSYMichaelLuo/HexEditor/releases)**（推荐）

仓库中的直接 APK 链接：

- [Debug 版本](https://github.com/LQSYMichaelLuo/HexEditor/raw/master/app/debug/app-debug.apk)
- [Release 版本](https://github.com/LQSYMichaelLuo/HexEditor/raw/master/app/release/app-release.apk)

---

## 📋 运行要求

- Android 7.1（API 25）及以上
- 推荐使用 Android Studio Ladybug / Meerkat 或更新版本

---

## 🚀 构建与运行

```bash
git clone https://github.com/LQSYMichaelLuo/HexEditor.git
cd HexEditor
./gradlew :app:assembleDebug
```

或者直接用 Android Studio 打开项目，点击 **Run** 即可。

---

## 🛠 技术栈

| 组件              | 技术                                      |
|-------------------|-------------------------------------------|
| 语言              | Kotlin                                    |
| UI                | Jetpack Compose + Material 3              |
| 架构              | Single Activity + Navigation Compose + ViewModel |
| 文件访问          | Storage Access Framework (SAF)            |
| Min / Target SDK  | 25 / 37                                   |
| 主题              | MaterialKolor（动态取色 + 多种调色板）    |
| 自适应 UI         | Compose Adaptive                          |

---

## 📁 项目结构

```
app/src/main/java/io/github/lqsymichaelluo/hexeditor/
├── MainActivity.kt              # 入口
├── MainApplication.kt
├── MainViewModel.kt             # 中央状态与文档管理
├── MainNavGraph.kt / NavGraph.kt
├── HomeScreen.kt                # 打开 / 新建文件
├── HexEditorScreen.kt           # 主编辑界面 + 抽屉 + 顶栏
├── HexEditor.kt                 # 核心 Hex 编辑器 Composable
├── HexEditorState.kt            # 每个文档的编辑状态
├── HexGrid.kt / HexGridRows.kt  # Hex 网格渲染
├── HexScrollbar.kt              # 快速滚动条
├── HexSearchPanel.kt            # 搜索面板
├── HexClipboardToolbar.kt
├── ByteDocument.kt              # 文档模型（支持高效编辑、插入、删除）
├── ByteSearch.kt                # 搜索引擎（Hex/Bin/Oct/Dec/Text）
├── ByteClipboard.kt
├── SafByteSource.kt             # SAF 后端字节源
├── CacheManager.kt
├── Prefs.kt / AppFlags.kt / ThemeMode.kt
├── SettingsScreen.kt
├── AcknowledgmentsScreen.kt
└── ui/theme/                    # 颜色、字体、主题
```

---

## 📖 使用说明

1. 启动应用
2. 点击 **Open File** 打开已有文件，或 **New File** 创建空白文件
3. 点击任意字节进行选中
4. 输入十六进制数字（第一位为高半字节，第二位为低半字节）
5. 使用顶部工具栏进行：
    - 搜索
    - 跳转到偏移
    - 撤销 / 重做
    - 另存为
    - 文件分析
6. 打开侧边导航抽屉可管理多个已打开的文件

---

## ⚙️ 设置

- **Theme Mode** — 浅色 / 深色 / 跟随系统
- **Dynamic Color** — 使用壁纸的 Material You 动态颜色
- **Palette Style** — 关闭动态颜色时可选多种 MaterialKolor 风格
- **Clean Cache** — 清理编辑器使用的临时文件

---

## 📄 许可证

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

## 👤 作者

**LQSYMichaelLuo**  
GitHub: [https://github.com/LQSYMichaelLuo](https://github.com/LQSYMichaelLuo)

---

*A Material Hex Editor.*
