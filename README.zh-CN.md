<div align="center">

<img src="docs/icon.png" width="112" alt="Hex Editor 图标" />

# Hex Editor

**一款现代化的 Material 3 安卓十六进制编辑器，完全使用 Jetpack Compose 构建。**

[English](README.md) · [简体中文](README.zh-CN.md) · [发布页](https://lqsymichaelluo.github.io/HexEditor/zh/)

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)](https://www.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![minSdk](https://img.shields.io/badge/minSdk-25-orange)](https://developer.android.com)
[![Version](https://img.shields.io/badge/version-1.0.3-informational)](https://github.com/LQSYMichaelLuo/HexEditor/releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![GitHub stars](https://img.shields.io/github/stars/LQSYMichaelLuo/HexEditor?style=social)](https://github.com/LQSYMichaelLuo/HexEditor)

</div>

---

## ✨ 功能特性

### 编辑
- **经典十六进制视图** — 偏移、十六进制字节与 ASCII 并排显示
- **原地编辑** — 点击任意字节即可输入十六进制数字（先高半字节，后低半字节）
- **插入 / 删除** — 写入超出文件末尾时自动扩展文件，也可删除选中的字节
- **撤销 / 重做** — 每个文档独立的多步历史
- **剪贴板** — 以 Hex 或 UTF-8 文本复制 / 粘贴字节序列，粘贴前可预览覆盖 / 追加（单次最多 64 KiB）
- **快速选择** — 输入起止地址，直接定位并选中一段范围

### 搜索与导航
- **搜索** — 支持 Hex（`?` 通配）、二进制、八进制、十进制与 UTF-8 文本模式
- **跳转到地址** — 按十进制或十六进制地址快速定位
- **快速滚动条** — 拖动时实时预览偏移

### 文件分析
- **分析报告** — 文件大小、推测类型、`0x00` / `0xFF` 占比、可打印字符占比、信息熵、最高频字节
- **结构分析** — 使用 JSON 模板解析文件，以可展开的字段树展示；选中节点会高亮对应的字节
- **内置 32 个模板** — PNG、JPEG、GIF、BMP、TIFF、PSD、MP4、RIFF（WAV/AVI）、Ogg、FLAC、MIDI、ZIP/ZIP64、7z、GZIP、TAR、ELF、PE、Mach-O、DEX、WebAssembly、SQLite、PCAP、OpenType、PDF、AIFF、AU、ICO、NES、Android sparse 等
- **模板管理** — 新建、编辑、导入、导出与恢复模板（JSON，格式见应用内手册）

### 文件与系统
- **多文件** — 同时打开多个文件，在侧边导航抽屉中切换
- **存储访问框架（SAF）** — 通过 SAF 打开、新建和另存为
- **按路径打开** — 直接打开 `/storage/...` 路径；`Android/data` 等受限目录中的文件需要 [Shizuku](https://shizuku.rikka.app/) 或「所有文件访问权限」
- **分享目标** — 可从其他应用的「打开方式」和「分享」直接打开文件

### 外观与体验
- **自适应布局** — 手机上为上方十六进制网格 + 下方编辑面板；平板和大屏为左右分栏
- **主题** — 浅色 / 深色 / 自适应，支持 Material You 动态取色，或在关闭动态取色时选择 MaterialKolor 调色板风格与自定义种子色
- **编辑器选项** — 字体大小与字符显示范围
- **多语言** — 英语、简体中文、繁体中文（香港 / 澳门 / 台湾）
- **触感反馈** — 编辑时的震动反馈

---

## 📥 下载

前往 **[GitHub Releases](https://github.com/LQSYMichaelLuo/HexEditor/releases)** 下载最新 APK（推荐）。

每个版本提供五个 APK，按设备选择：

| 文件 | 适用设备 |
|------|----------|
| `HexEditor-arm64-v8a.apk` | 大多数手机（64 位 ARM） |
| `HexEditor-armeabi-v7a.apk` | 较旧的 32 位 ARM 设备 |
| `HexEditor-x86_64.apk` | x86_64 模拟器 / 设备 |
| `HexEditor-x86.apk` | x86 模拟器 / 设备 |
| `HexEditor-universal.apk` | 任意设备，体积最大 |

> 仓库中的 `app/release/` 目录也保留了预编译的 APK。

---

## 📋 运行要求

- Android 7.1（API 25）及以上
- 构建需要：JDK 17、带 API 37（platform 37.2）的 Android SDK、Android Studio Ladybug / Meerkat 或更新版本

---

## 🚀 构建与运行

```bash
git clone https://github.com/LQSYMichaelLuo/HexEditor.git
cd HexEditor
./gradlew :app:assembleDebug
```

Debug APK 输出到 `app/build/outputs/apk/debug/`。

也可以直接用 Android Studio 打开项目并点击 **Run**。

发布版本可通过 `./gradlew :app:assembleRelease` 构建（需配置签名）。
推送形如 `v1.0.3` 的标签会触发 [Release 工作流](.github/workflows/release.yml)，自动构建并签名各 ABI 的 APK 并发布 GitHub Release。

---

## 🛠 技术栈

| 组件 | 技术 |
|------|------|
| 语言 | Kotlin 2.5 |
| UI | Jetpack Compose + Material 3（BOM 2026.12） |
| 架构 | Single Activity + Navigation Compose + ViewModel |
| 文件访问 | Storage Access Framework、`lint-file`、Shizuku |
| Min / Target / Compile SDK | 25 / 37 / 37.2 |
| 主题 | MaterialKolor（Material 3） |
| 自适应 UI | Compose Adaptive（`ListDetailPaneScaffold`） |
| 模板与解析 | Gson + 自研 JSON 模板解析器 |
| 构建 | AGP 9.5、Gradle Wrapper |

---

## 📁 项目结构

```
app/src/main/
├── java/io/github/lqsymichaelluo/hexeditor/
│   ├── MainActivity.kt            # 入口
│   ├── MainViewModel.kt           # 文档管理与状态
│   ├── HomeScreen.kt              # 打开 / 新建文件
│   ├── HexEditorScreen.kt         # 编辑界面、顶栏、抽屉
│   ├── HexEditor.kt               # 核心编辑器 Composable
│   ├── HexGrid.kt                 # Hex / ASCII 网格渲染
│   ├── HexScrollbar.kt            # 快速滚动条
│   ├── HexSearchPanel.kt          # 搜索面板
│   ├── HexSelectorPanel.kt        # 快速选择地址范围
│   ├── HexClipboardToolbar.kt     # 复制 / 粘贴 / 删除工具栏
│   ├── ByteDocument.kt            # 文档模型（编辑 / 插入 / 删除）
│   ├── ByteSearch.kt              # 搜索引擎
│   ├── SafByteSource.kt           # SAF 字节源
│   ├── ShizukuManager.kt          # Shizuku 集成
│   ├── SettingsScreen.kt          # 设置
│   ├── TemplateManagerScreen.kt   # 模板管理
│   └── structure/                 # 结构分析引擎与界面
│       ├── model/  parser/  template/  ui/
├── assets/templates/              # 32 个内置 JSON 模板
└── res/                           # 字符串（en / zh-*）、图标、主题
```

---

## 📖 使用说明

1. 启动应用，选择 **打开文件**（SAF）、**新建文件** 或 **按路径打开**。
2. 点击字节选中它，输入两位十六进制数字即可修改（第一位为高半字节）。
3. 长按并拖动可选中一段范围。
4. 顶栏提供 **搜索**、**跳转到地址**、**撤销 / 重做**、**另存为**、**分析** 和 **结构分析**。
5. 打开导航抽屉可切换或关闭已打开的文件。
6. 选中字节后，通过剪贴板工具栏进行粘贴或删除。

---

## ⚙️ 设置

- **主题模式** — 浅色 / 深色 / 自适应
- **动态取色** — 使用壁纸生成的 Material You 颜色
- **主题颜色与调色板风格** — 关闭动态取色时，可选择种子色和 MaterialKolor 风格
- **编辑器配置** — 字体大小与 Hex 转 ASCII 的显示范围
- **模板管理** — 管理结构分析模板
- **清理缓存** — 清除编辑器产生的临时文件

---

## 📄 许可证

基于 [Apache License 2.0](LICENSE) 授权。

```
Copyright 2025-2026 LQSYMichaelLuo
```

---

## 👤 作者

**LQSYMichaelLuo** — [GitHub](https://github.com/LQSYMichaelLuo)
