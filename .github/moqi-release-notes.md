## fcitx5-android-fusion-enhanced

这是 `fcitx5-android-fusion-enhanced` 的自构建发布线，包含 fcitx5-chinese-addons 的 **MoQi Auxiliary Filter**（墨奇辅助筛选）。与上游官方构建无隶属关系，请勿当作官方版本。

- fcitx5-android：当前产品开发分支
- fcitx5-chinese-addons：固定提交 `051c59475a6d74837ac454b5d6be8410da822146`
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

基于 [fcitx5-android](https://github.com/fcitx5-android/fcitx5-android)（LGPL-2.1）构建，对应源代码见上方两个 fork 的相应提交/标签。墨奇码表来自 `gaboolic/moqima-tables`（MIT），许可证文本见 [moqima-tables.LICENSE](https://github.com/choicky/fcitx5-chinese-addons/blob/feature/moqi-filter/third_party/moqima-tables.LICENSE)。英文词库 `english_lexicon.tsv` 与系统中英短语表 `cn_en_phrases.tsv` 是 GPL-3.0-only 的可分离数据文件，源自 Rime Ice/Frost；许可文本见 fcitx5-chinese-addons 的 [data-licenses/english/NOTICE](https://github.com/choicky/fcitx5-chinese-addons/blob/051c59475a6d74837ac454b5d6be8410da822146/data-licenses/english/NOTICE)。

## 本次更新（v0.1.3-fusion.16 → v0.1.3-fusion.17）

- 第三方拼音词库目录升级至 [`choicky/fusion-dictionaries`](https://github.com/choicky/fusion-dictionaries) 的 `dictionary-v1.2.0`（内嵌 `index.json` v3），完整钉点与元数据登记见 [fusion-controller ROADMAP「Shared engine pin set」](https://github.com/choicky/fusion-controller/blob/main/docs/ROADMAP.md#shared-engine-pin-set)。
- 雾凇（Rime-Ice）转为正常目录下载，不再需要手动导入研究包。
- 新下载的目录词库默认以禁用状态安装（更新已有词库保持原开关状态；手动导入 `.dict` 仍默认启用），规则与测量依据见 [fusion-controller 词库测量与跨端规则](https://github.com/choicky/fusion-controller/blob/main/docs/dictionary-v1.2.0-measurement.md)。
- 词库管理页将目录词库分为「通用词库」与「专有名词词库」两组，并在「通用词库」标题下显示推荐说明（建议仅启用一个通用词库，中文维基可作为专有名词补充同时启用）。
- 此前导入的研究版 `rime-ice.dict` 会显示「可更新」，更新后保持原启用/禁用状态。
- 注意：如果此前曾以其他文件名手动导入过雾凇词库，请在下载官方雾凇词库后删除旧副本，避免重复加载。
- versionCode 212 → 222（arm64-v8a），可在 v0.1.3-fusion.16 上直接覆盖升级。
- 本版本未做真机验收；真机行为由所有者安装后确认。未完成验收不代表已通过。
