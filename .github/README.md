# Fusion 输入法 安卓版

**中文** | [English](#fusion-input-method-for-android)

一款基于 [fcitx5-android](https://github.com/fcitx5-android/fcitx5-android) 的安卓中文输入法，支持全拼、双拼和五笔，重点改进了**语音输入**、**中英文混合输入**和**词库管理**。

**[下载最新版本](https://github.com/choicky/fcitx5-android/releases/latest)** ｜ [全部版本](https://github.com/choicky/fcitx5-android/releases)

> 本项目由个人维护，**不是** Fcitx5 for Android 官方版。官方版请到[官方仓库](https://github.com/fcitx5-android/fcitx5-android)下载。Windows 版见 [choicky/fusion-windows](https://github.com/choicky/fusion-windows)。

## 特色

- **语音输入**：点麦克风或长按空格说话。可以用本地模型、豆包、阿里云千问、腾讯云、自建服务器，或手机系统自带的语音识别。
- **中英文混合输入**：不用切换到英文，拼音和英文可以连着打。例如全拼输入 `woxiangmaiiphone`，候选里就有“我想买iPhone”。
- **词库管理**：直接下载雾凇、白霜、万象、中文维基等第三方词库，也可以导入自己的词库（`.dict`、`.txt` 或搜狗 `.scel`）。每个词库都能单独启用、停用或删除，下载的词库还能更新。
- **学过的词**：从设置首页、拼音或双拼设置进入「词库与短语」→「学过的词」，查看共用的词表。用汉字或拼音查找，点按改读音，长按多选删除。也可以添加词或导出全部词。修改立即生效。
- **墨奇辅助码筛选**：同音字太多时，按筛选键再输入一两位墨奇码，就能缩小候选范围。也可以改用笔画筛选，或者关闭。
- **可编辑的工具栏**：自己决定放哪些按钮、怎么排列，包括语音、表情、快捷短语、剪贴板、文本编辑、撤销和重做。

剪贴板管理、主题、表情和符号键盘、外接键盘候选窗口等功能来自官方版。

## 语音输入与隐私

| 方式 | 录音去哪里 | 需要准备 |
|---|---|---|
| 本地模型（X-ASR、FunASR Nano、tinyasr 中文 INT4） | **只在手机上处理** | 在设置里下载模型，下载时需要联网 |
| 豆包、阿里云千问、腾讯云 | 直接发送给你选择的服务商 | 自己的账号和密钥，密钥加密保存在手机上 |
| 自建服务器 | 发送到你填写的服务器 | sherpa-onnx、FunASR 或兼容 OpenAI 转写接口的服务器 |
| 系统语音识别 | 由手机的语音服务决定，可能联网 | 手机带有语音识别服务 |

本项目不设中转服务器。云端服务由服务商按其规则收费。

## 和官方版的区别

- 使用不同的包名（`org.fcitx.fcitx5.android.fusionenhanced`），可以和官方版**同时安装**，设置和学习记录互不相通。
- 目前在手机上显示的名称和官方版一样，都是 “Fcitx5”。
- **不支持官方版的插件**，包括日语、韩语、越南语、注音、粤拼和 RIME 等。需要这些语言或输入法时，请使用官方版。

## 安装与升级

需要 Android 6.0 或以上、64 位 ARM（arm64-v8a）的手机。

1. 从[发布页](https://github.com/choicky/fcitx5-android/releases/latest)下载 `.apk` 文件并安装。
2. 在系统的语言和输入法设置里启用它，再切换过去。
3. 在应用里添加“拼音”或“双拼”。

新版可以直接覆盖安装，设置和学习记录会保留。**安卓不允许直接退回旧版**，必须先卸载，数据会随之清除。升级前建议先在应用里导出用户数据。

F-Droid 和 Google Play 上的是官方版，不是本项目。本项目发布的安装包使用以下签名证书（SHA-256）：

```text
A5:15:B7:4A:C4:C3:84:51:54:E1:7C:AD:D1:3D:02:75:BE:70:01:DD:CF:2B:97:2A:4F:2F:06:1A:FD:26:89:0C
```

## 底层基于什么，新做了什么

| 部分 | 来源 |
|---|---|
| 安卓应用、键盘界面、剪贴板和主题 | [fcitx5-android](https://github.com/fcitx5-android/fcitx5-android)，在其基础上修改 |
| 输入法框架 | [Fcitx5](https://github.com/fcitx/fcitx5)，未修改 |
| 拼音算法、词库和语言模型 | [LibIME](https://github.com/fcitx/libime)，未修改 |
| 全拼、双拼、五笔、标点 | [fcitx5-chinese-addons](https://github.com/fcitx/fcitx5-chinese-addons)，使用本项目的[分支](https://github.com/choicky/fcitx5-chinese-addons) |
| 中英混输、墨奇辅助码筛选 | **本项目新增**，在上述分支中开发，与 Windows 版共用 |
| 语音输入、可编辑的工具栏、词库下载和管理 | **本项目新增** |
| 第三方词库目录 | **本项目整理**，由 [fusion-dictionaries](https://github.com/choicky/fusion-dictionaries) 转换和发布，与 Windows 版共用；词库内容来自各上游项目 |
| 本地语音识别 | [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) 和 [tinyasr](../lib/tinyasr)，模型来自各自的作者 |
| 墨奇码表 | [gaboolic/moqima-tables](https://github.com/gaboolic/moqima-tables) |
| 英文词表 | 整理自[雾凇拼音](https://github.com/iDvel/rime-ice)和[白霜拼音](https://github.com/gaboolic/rime-frost)，另加自选词 |

## 反馈问题

请到 [Issues](https://github.com/choicky/fcitx5-android/issues) 反馈，写明应用版本、手机型号、安卓版本和操作步骤。**上传日志或截图前，请检查里面有没有个人信息和密钥。** 请不要把本项目的问题报告给官方版的开发者。

## 开发

编译环境的准备和常见问题见[官方 README](../README.md#build)。克隆本项目时用下面的地址：

```shell
git clone --recurse-submodules https://github.com/choicky/fcitx5-android.git
cd fcitx5-android
BUILD_ABI=arm64-v8a ./gradlew :app:assembleDebug
```

构建 arm64-v8a 还需按 [tinyasr 编译说明](../lib/tinyasr/README.md) 安装指定版本的 Rust。SDK、NDK 和 CMake 的版本以 [Versions.kt](../build-logic/convention/src/main/kotlin/Versions.kt) 为准。其他资料：[开发规则](../AGENTS.md)、[路线图](https://github.com/choicky/fusion-controller/blob/main/docs/ROADMAP.md)和[决策记录](https://github.com/choicky/fusion-controller/blob/main/docs/DECISIONS.md)。

## 许可证

项目自有源码沿用 [LGPL-2.1-or-later](../LICENSE)。由于应用内链接了 tinyasr，APK 整体按 [GPL 第 3 版](../lib/tinyasr/LICENSE-GPL-3.0) 分发。每次发布随附构建所用的 tinyasr 源码，详见[对应源码说明](../lib/tinyasr/README.md)。英文词表和中英短语表采用 GPL-3.0，第三方词库、语音模型和其他组件各自沿用原有许可证。

---

# Fusion Input Method for Android

[中文](#fusion-输入法-安卓版) | **English**

A Chinese input method for Android based on [fcitx5-android](https://github.com/fcitx5-android/fcitx5-android). It supports full Pinyin, Shuangpin and Wubi, with a focus on **voice input**, **mixed Chinese–English typing** and **dictionary management**.

**[Download the latest version](https://github.com/choicky/fcitx5-android/releases/latest)** | [All releases](https://github.com/choicky/fcitx5-android/releases)

> This is a personal project and is **not** the official Fcitx5 for Android. Get the official app from [its own repository](https://github.com/fcitx5-android/fcitx5-android). For Windows, see [choicky/fusion-windows](https://github.com/choicky/fusion-windows).

## Highlights

- **Voice input.** Tap the microphone or hold the space bar and speak. Use on-device models, Doubao, Alibaba Cloud Qwen, Tencent Cloud, your own server or the phone's own speech recognition.
- **Mixed Chinese–English typing.** Type Pinyin and English together without switching modes. In full Pinyin, `woxiangmaiiphone` offers 我想买iPhone as a candidate.
- **Dictionary management.** Download third-party dictionaries such as Rime Ice, Rime Frost, Wanxiang and Chinese Wikipedia, or import your own (`.dict`, `.txt` or Sogou `.scel`). Each one can be enabled, disabled or removed separately, and downloaded ones can be updated.
- **Learned words.** Open **Dictionaries and phrases → Learned words** from the settings home page or from Pinyin or Shuangpin settings to see the shared list. Search by characters or Pinyin, tap to change a reading, or long-press to select words for removal. You can also add a word or export the entire list. Changes take effect immediately.
- **MoQi auxiliary-code filtering.** When many characters share a reading, press the filter key and type one or two MoQi code letters to narrow the list. You can use stroke filtering instead or turn it off.
- **An editable toolbar.** Choose and arrange its buttons: voice, emoji, quick phrases, clipboard, text editing, undo and redo.

Clipboard management, themes, the emoji and symbol pickers and the candidate window for physical keyboards come from the official app.

## Voice input and privacy

| Option | Where the audio goes | What you need |
|---|---|---|
| On-device models (X-ASR, FunASR Nano, tinyasr Chinese INT4) | **Processed on the phone only** | Download a model in settings, which needs a network connection |
| Doubao, Alibaba Cloud Qwen, Tencent Cloud | Sent directly to the provider you choose | Your own account and keys, stored encrypted on the phone |
| Your own server | Sent to the server you enter | A sherpa-onnx or FunASR server, or one with an OpenAI-compatible transcription API |
| System speech recognition | Decided by the phone's speech service, possibly online | A phone with a speech recognition service |

This project runs no relay server. Cloud providers charge under their own terms.

## How it differs from the official app

- It has a different package name (`org.fcitx.fcitx5.android.fusionenhanced`), so both can be **installed side by side**. Settings and learned words are separate.
- For now it appears on the phone under the same name as the official app, "Fcitx5".
- **Plugins for the official app do not work with it.** These include Japanese, Korean, Vietnamese, Zhuyin, Jyutping and RIME. Use the official app if you need them.

## Install and upgrade

Requires Android 6.0 or later on a 64-bit ARM (arm64-v8a) phone.

1. Download the `.apk` file from [Releases](https://github.com/choicky/fcitx5-android/releases/latest) and install it.
2. Enable it in the system's language and input settings, then switch to it.
3. Add Pinyin or Shuangpin in the app.

A newer version installs over the old one and keeps your settings and learned words. **Android does not allow a direct downgrade.** You must uninstall first, which deletes your data, so export your user data in the app before upgrading.

F-Droid and Google Play carry the official app, not this project. APKs released here are signed with this certificate (SHA-256):

```text
A5:15:B7:4A:C4:C3:84:51:54:E1:7C:AD:D1:3D:02:75:BE:70:01:DD:CF:2B:97:2A:4F:2F:06:1A:FD:26:89:0C
```

## What it builds on and what is new

| Part | Origin |
|---|---|
| Android app, keyboard interface, clipboard and themes | [fcitx5-android](https://github.com/fcitx5-android/fcitx5-android), with changes |
| Input method framework | [Fcitx5](https://github.com/fcitx/fcitx5), unmodified |
| Pinyin algorithms, dictionaries and language model | [LibIME](https://github.com/fcitx/libime), unmodified |
| Pinyin, Shuangpin, Wubi and punctuation | [fcitx5-chinese-addons](https://github.com/fcitx/fcitx5-chinese-addons), through this project's [fork](https://github.com/choicky/fcitx5-chinese-addons) |
| Mixed Chinese–English input and MoQi auxiliary-code filtering | **Added by this project** in that fork and shared with Windows |
| Voice input, editable toolbar, dictionary downloads and management | **Added by this project** |
| Third-party dictionary catalogue | **Curated by this project**, converted and published in [fusion-dictionaries](https://github.com/choicky/fusion-dictionaries) and shared with Windows. The words come from the upstream projects |
| On-device speech recognition | [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) and [tinyasr](../lib/tinyasr), with models from their own authors |
| MoQi code table | [gaboolic/moqima-tables](https://github.com/gaboolic/moqima-tables) |
| English word list | Derived from [Rime Ice](https://github.com/iDvel/rime-ice) and [Rime Frost](https://github.com/gaboolic/rime-frost), plus words selected by this project |

## Report a problem

Open an [issue](https://github.com/choicky/fcitx5-android/issues) with the app version, phone model, Android version and steps. **Check logs and screenshots for personal information and keys before you upload them.** Please do not report problems with this project to the developers of the official app.

## Development

The [official README](../README.md#build) explains how to prepare a build environment and solve common problems. Clone this project from the address below:

```shell
git clone --recurse-submodules https://github.com/choicky/fcitx5-android.git
cd fcitx5-android
BUILD_ABI=arm64-v8a ./gradlew :app:assembleDebug
```

For arm64-v8a, install the pinned Rust toolchain as described in the [tinyasr build instructions](../lib/tinyasr/README.md). [Versions.kt](../build-logic/convention/src/main/kotlin/Versions.kt) has the required SDK, NDK and CMake versions. See also the [development rules](../AGENTS.md), [roadmap](https://github.com/choicky/fusion-controller/blob/main/docs/ROADMAP.md) and [decision log](https://github.com/choicky/fusion-controller/blob/main/docs/DECISIONS.md).

## Licence

Project source remains [LGPL-2.1-or-later](../LICENSE). Because the app links tinyasr, the APK as a whole is distributed under [GPL version 3](../lib/tinyasr/LICENSE-GPL-3.0). Each release includes the tinyasr source used in the build. See [corresponding source](../lib/tinyasr/README.md). The English word list and Chinese–English phrase table are under GPL-3.0. Third-party dictionaries, speech models and other components keep their own licences.
