## fcitx5-android-fusion-enhanced

这是 `fcitx5-android-fusion-enhanced` 的自构建发布线，包含 fcitx5-chinese-addons 的 **MoQi Auxiliary Filter**（墨奇辅助筛选）。与上游官方构建无隶属关系，请勿当作官方版本。

- fcitx5-android：`v0.1.3-fusion.23`
- fcitx5-chinese-addons：固定提交 `08ff491454b0ff88d2112a461170b0ed455a658d`
- 墨奇码表：[`gaboolic/moqima-tables`](https://github.com/gaboolic/moqima-tables) @ `6d8ba8f1c57466f358e682baefe11bbd0fe389ab`（MIT），SHA256 `66deab4aaba1285e3c85eb3a364c21bc08db1911b61df8e934f0d006ca7e7923`

## 安装与升级

- 包名 `org.fcitx.fcitx5.android.fusionenhanced`，可与官方 Fcitx5 共存；同一发布线之间可**直接覆盖升级**（使用固定的发布签名密钥）。
- 与更早的 `.moqi` 发布线**不互通**：本产品线已改用全新包名，从旧 `.moqi` 升级到本线需先卸载旧包再全新安装，不做偏好/数据迁移。
- 与早前的 pre-release（包名 `.debug`、每次构建随机 debug 密钥）**不互通**：要换到本发布线需先卸载那个测试包。
- 安装后在 系统设置 → 语言和输入法 中启用，并在应用内添加「拼音」。

## 使用墨奇辅助筛选

1. 拼音设置里把 `Auxiliary Filter` 设为 `MoQi`（另有 `Disabled` / `Stroke`）。
2. 输入拼音 → 按反引号 **`** 触发筛选 → 输入墨奇码。
3. 例：`xian` → **`** → `ak`（西 = `ak`）；安 = `bn`，你 = `rx`。
4. 墨奇筛选在**整串拼音内持续生效**：部分选词（编码后选词、数字键、鼠标 / 触摸点选）之后**无需再按** **`**，可直接继续输入下一段的墨奇码；整串选完上屏后自动退出筛选。退出方式：墨奇码缓冲为空时按一次退格（Backspace）退出筛选，已选前缀保留，之后可继续输入普通拼音（再按一次退格是普通退格，反选上一个已选字）；使用实体键盘时也可按 Escape 退出。

## Local ASR

- FunASR Nano、X-ASR 离线 INT8、X-ASR 960 ms 流式 INT8 和 tinyasr 中文 INT4 均可在 Voice Settings
  中由用户按需下载、启用、管理和使用；debug 与 release 均包含 Local ASR
  runtime 及其 JNI 库。
- X-ASR 离线版自动分段识别长语音，录音上限仍为 180 秒。tinyasr 仅供 arm64-v8a 用户手动选择，模型按需下载或导入，不参与推荐或自动回落。
- 旧 bilingual Zipformer 已移除，且本轮不做旧模型兼容迁移。
- D035 本地回落顺序固定为：X-ASR 离线 → X-ASR 960 ms 流式 → FunASR Nano；每一步只
  选择已启用、完整安装且当前 runtime 可用的模型。
- 本发布使用既定的 Fusion 发布签名身份；真机行为（含中英混输、Auxiliary Filter、
  Local ASR 等）的验收由所有者在安装本 APK 后完成。未完成验收不代表已通过；真机
  验收是否作为发布前置条件，按该次发布的所有者授权执行。

## 许可

基于 [fcitx5-android](https://github.com/fcitx5-android/fcitx5-android) 构建。项目自有源码沿用 LGPL-2.1-or-later。由于应用内链接了 tinyasr，APK 整体按 GPL 第 3 版分发。对应源码见本发布标签、上方的 addons 提交、标签内的 `lib/tinyasr/revision` 和 `lib/tinyasr/build.sh`，以及随发布附带的 tinyasr 源码压缩包。词库、模型等独立数据各自沿用原许可证。墨奇码表来自 `gaboolic/moqima-tables`（MIT），许可证文本见 [moqima-tables.LICENSE](https://github.com/choicky/fcitx5-chinese-addons/blob/08ff491454b0ff88d2112a461170b0ed455a658d/third_party/moqima-tables.LICENSE)。英文词库 `english_lexicon.tsv` 与系统中英短语表 `cn_en_phrases.tsv` 是 GPL-3.0-only 的可分离数据文件，源自 Rime Ice/Frost；许可文本见 fcitx5-chinese-addons 的 [data-licenses/english/NOTICE](https://github.com/choicky/fcitx5-chinese-addons/blob/08ff491454b0ff88d2112a461170b0ed455a658d/data-licenses/english/NOTICE)。

## 本次更新（v0.1.3-fusion.22 → v0.1.3-fusion.23）

- 修复 X-ASR 离线一次说话超过约 40 秒就识别失败的问题。长语音会在停顿处自动分段识别，再拼成一段文字上屏，一次最长 180 秒。
- 新增本地语音模型「tinyasr 中文 INT4」：下载约 39 MB，带标点，识别只在手机上进行。请在语音设置中下载、启用并选择它。仅支持 arm64-v8a。
- **许可变化：** 由于应用内链接了 tinyasr，从本版起 APK 整体按 GPL 第 3 版分发。项目自有源码仍为 LGPL-2.1-or-later。
- 共享引擎版本不变，见[共享引擎版本表](https://github.com/choicky/fusion-controller/blob/main/docs/ROADMAP.md#shared-engine-pin-set)。
- versionCode 272 → 282（arm64-v8a）。
- 以上语音改动已于 2026-12-29 由所有者在[测试版](https://github.com/choicky/fcitx5-android/releases/tag/test-voice-tinyasr-b3f37cfb)上完成真机验收，结果通过。正式签名的 APK 尚未进行真机验收。
