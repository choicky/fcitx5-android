## fcitx5-android-fusion-enhanced

这是 `fcitx5-android-fusion-enhanced` 的自构建发布线，包含 fcitx5-chinese-addons 的 **MoQi Auxiliary Filter**（墨奇辅助筛选）。与上游官方构建无隶属关系，请勿当作官方版本。

- fcitx5-android：当前产品开发分支
- fcitx5-chinese-addons：固定提交 `a20508d448dbf1578682d94f7437e03339061e43`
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

- FunASR Nano、X-ASR 离线 INT8、X-ASR 960 ms 流式 INT8 均可在 Voice Settings
  中由用户按需下载、启用、管理和使用；debug 与 release 均包含 Local ASR
  runtime 及其 JNI 库。
- 旧 bilingual Zipformer 已移除，且本轮不做旧模型兼容迁移。
- D035 本地回落顺序固定为：X-ASR 离线 → X-ASR 960 ms 流式 → FunASR Nano；每一步只
  选择已启用、完整安装且当前 runtime 可用的模型。
- 本发布使用既定的 Fusion 发布签名身份；真机行为（含中英混输、Auxiliary Filter、
  Local ASR 等）的验收由所有者在安装本 APK 后完成。未完成验收不代表已通过；真机
  验收是否作为发布前置条件，按该次发布的所有者授权执行。

## 许可

基于 [fcitx5-android](https://github.com/fcitx5-android/fcitx5-android)（LGPL-2.1）构建，对应源代码见上方两个 fork 的相应提交/标签。墨奇码表来自 `gaboolic/moqima-tables`（MIT），许可证文本见 [moqima-tables.LICENSE](https://github.com/choicky/fcitx5-chinese-addons/blob/feature/moqi-filter/third_party/moqima-tables.LICENSE)。英文词库 `english_lexicon.tsv` 与系统中英短语表 `cn_en_phrases.tsv` 是 GPL-3.0-only 的可分离数据文件，源自 Rime Ice/Frost；许可文本见 fcitx5-chinese-addons 的 [data-licenses/english/NOTICE](https://github.com/choicky/fcitx5-chinese-addons/blob/a20508d448dbf1578682d94f7437e03339061e43/data-licenses/english/NOTICE)。

## 本次更新（v0.1.3-fusion.14 → v0.1.3-fusion.15）

- 共享引擎固定到 `a20508d448dbf1578682d94f7437e03339061e43`（Android 产品 gitlink 与
  release-apk 工作流的 addons 提交一致）。该 pin 带来 addons PR #15（标点表受检保存）、
  #16（翻译目录路径）、#17（R59 混输准入第二轮）、#18（R59 第三轮：R5–R8）与 #20
  （恢复常用开发者/AI 词汇）；D091 将 canonical/literal 并存收窄到完整键入的词。混输
  放置规则不在本说明中重复，唯一权威是 addons `im/pinyin/mixed/placement.h` 中
  `classifyMixedPlacement` 的文档注释。
- 英文词库 1,795 → 1,850 条：恢复 20 个品牌词（Clash、Trojan、Helm、Jenkins、Kafka、
  Emacs、Gradle、Postman、Markdown、Flutter、Flask、Svelte、Vite、Gemini、Kimi、
  Mistral、Perplexity、NVIDIA、Obsidian、Rime）、32 个小写技术常用词（merge、commit、
  push、pull、branch、fork、issue、server、client、backend、frontend、debug、deploy、
  config、token、webhook、localhost、cron、prompt、agent、embedding、compose、yarn、
  bash、swift、spring、edge、arch、alpine、transformer、whisper、cursor）以及
  NAT、RAG、LoRA。词库与系统中英短语表仍是 GPL-3.0-only 的可分离数据。
- Android 固定引擎的 §3 对照结果与 Linux `a7f2528`/`171edcf` 参考**逐字节一致**
  （自然码/全拼，纠错 None/QWERTY 的前 5 项）；已有 Windows 记录（woxdmlipho、etf、
  T恤、到岸价）一致，未发现 Android/Windows 差异。
- versionCode 192 → 202（arm64-v8a），可在 v0.1.3-fusion.14 上直接覆盖升级。
- 已知问题（仅调试构建）：开启 LibIME 断言的调试构建在自然码下键入 3 字母的整串英文
  缩写（如 mac）或某些完成词前缀时会触发 `pinyinView.size() <= 2` 断言；发布版
  （NDEBUG）不受影响，另行立项处理。
- 本版本未做真机验收；真机行为由所有者安装后确认。未完成验收不代表已通过。
