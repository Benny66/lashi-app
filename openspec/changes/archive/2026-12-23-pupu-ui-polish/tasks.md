# 任务清单（pupu-ui-polish）

> 3 批 / 12 条任务；每批结束必须 `:app:assembleDebug` + `testDebugUnitTest` 全绿。
> 通用命令前缀（`GW`）：`JAVA_HOME="$HOME/Library/Android/jdk/jdk-21.0.13.1+2/Contents/Home" ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew`
> Python：`/Users/shahao/miniconda/bin/python3`。真机：`ADB="$HOME/Library/Android/sdk/platform-tools/adb"`，设备 `344e9023`。
> **禁令**：不引新依赖、不新增权限/埋点事件、不改 `domain/` 除 `Copy.kt` 外的文件、不改 `ShareCardRenderer`/`PoopCanvas`/`RecorderArt`、不改 `AndroidManifest.xml`。

## 1. 批次 1 · 11 张语义图标资源（主文件 `tools/ip_art/build_icon_assets.py`）

- [x] 1.1 用 `image_gen(transparent=true)` 生成 11 张语义小图标（统一风格：棕色三层卷卷噗噗 + 大眼 + 珊瑚粉腮红 + 墨色粗描边，居中占满画面，无文字无背景），落盘 `tools/ip_art/raw_icon/icon_<name>.png`：`today`（抱橙色小日历）、`overview`（举放大镜）、`shape`（捧小饼图）、`scene`（坐小坐垫/场景）、`feeling`（抱爱心/眯眼笑）、`records`（抱小本子+铅笔）、`privacy`（举小盾牌）、`prefs`（拿小齿轮）、`shortcut`（举小手机/小方块）、`about`（抱爱心信息牌）、`example`（捧小礼盒/星星）。
  验证：`ls tools/ip_art/raw_icon/*.png | wc -l` = 11；逐张目检同风格、22px 缩略仍能看出手持物件。
- [x] 1.2 编写 `tools/ip_art/build_icon_assets.py`：复用 `build_ui_assets.py` 的加载/最大连通域/归一化（768×768、宽 0.86、居中、透明底）导出 `app/src/main/res/drawable-nodpi/pupu_icon_<name>.webp`（q90 平铺）；`--selfcheck` 校验全仓 101 张（80 + 10 + 11）尺寸/透明底/清单一致；`--preview` 产出 `tools/ip_art/preview/qa_icon_assets.png`（11 张 × 奶油/深色/白底 × 22px/48px 实际尺寸行）；更新 `build_ui_assets.py` 与 `build_assets.py` 自检忽略/计入 `pupu_icon_*`。
  验证：`python3 tools/ip_art/build_icon_assets.py --selfcheck` 输出 `TOTAL=101/101 OK`；`build_assets.py --selfcheck` 仍 `TOTAL=80/80 OK`；`build_ui_assets.py --selfcheck` 输出 `TOTAL=101/101 OK`。
- [x] 1.3 扩展 `ui/design/PupuArtMap.kt`（纯 Kotlin）：新增 `ICON_KEYS`（11 个 `pupu_icon_*`）、`enum class PupuUiIcon(val key: String)` 11 项与 `iconKey()`；`allResourceKeys()` = 101；`ui/art/PupuSprites.kt` `RES_DRAWABLES` 增 11 条；`scripts/smoke_static.py` 白名单 101（并解析 `ICON_KEYS` 比对），`PupuArtMapTest` 改 101 + 新增 11 图标映射唯一性测试。
  验证：`python3 scripts/smoke_static.py` 退出码 0；`GW testDebugUnitTest --tests '*PupuArtMapTest*'` 通过。

## 2. 批次 2 · 4 项体验优化（主文件 `ui/SharePreviewDialog.kt`）

- [x] 2.1 选填面板按钮：`domain/Copy.kt` 增 `OPTIONAL_CONFIRM = "确认"` + `STRING_RESOURCES` + `strings.xml` 双写；`ui/RecorderScreen.kt` `OptionalPanel` 底部 `SecondaryButton(text = Copy.OPTIONAL_CONFIRM, onClick = onClose)`（不再用 `Copy.CLOSE`）。
  验证：`GW :app:assembleDebug` 通过；`CopyComplianceTest`、`ForbiddenWordsTest` 全绿。
- [x] 2.2 `ui/art/PupuUi.kt` 增 `@Composable fun Icon(icon: PupuUiIcon, size: Dp = 22.dp, modifier: Modifier = Modifier)`（`imageResource` + `Fit` + 装饰语义）；按语义替换所有标题图标：`TimelineScreen` 日期分组→`today`、示例卡 `mascot`→`example`；`StatsScreen` 概览→`overview`、形状→`shape`、场景→`scene`、感受→`feeling`；`ProfileScreen` 记录与回顾→`records`、隐私与数据→`privacy`、偏好→`prefs`、桌面快捷方式→`shortcut`、关于→`about`；`CalendarScreen` 月份行→`today`。标题不再使用 `PupuUi.Badge()`。
  验证：`GW :app:assembleDebug` 通过；`grep -rn "PupuUi.Badge" ui/` 只剩 `PupuUi.kt` 定义（无调用）。
- [x] 2.3 分享直达预览：`ui/SharePreviewDialog.kt` 签名改 `ShareCardPreviewDialog(file, spec, onSpecChange, onShare, onDismiss, modifier)`，中部预览下方加 `ToggleRow(Copy.SHARE_CARD_NOTE)` 与 `ToggleRow(Copy.SHARE_CARD_SCENE_CUSTOM)`（默认关，切换回调 `onSpecChange(spec.with(field, checked))`）；`JournalApp.kt` 删 `shareTarget`/`ShareCardDialog` 调用，新增 `private data class SharePreviewState(record, spec, file)`，`onShare = { record -> 默认 spec → renderShareCard → sharePreview = state }`，`onSpecChange` 重渲染并更新 `sharePreview`，`onShare` 用当前 `file`；删除 `ProfileScreen.kt` 的 `ShareCardDialog` 函数。
  验证：`GW :app:assembleDebug` 通过；`grep -n "ShareCardDialog(" ui/*.kt` 无输出；`JournalApp` 的 `onShare` 路径不再出现字段弹窗。
- [x] 2.4 同意页居中：`ui/ConsentScreen.kt` 根 `Column` 加 `verticalArrangement = Arrangement.Center`（保留 `fillMaxSize().verticalScroll(...)`）；不动文案/勾选/拒绝逻辑。
  验证：`GW :app:assembleDebug` 通过；`grep -n "verticalArrangement = Arrangement.Center" ui/ConsentScreen.kt` 有输出。
- [x] 2.5 测试与冒烟收尾：`scripts/smoke_static.py` 更新（101 张白名单 + 新断言：`OptionalPanel` 用 `OPTIONAL_CONFIRM`；`JournalApp` 无 `ShareCardDialog`、`onShare` 直接 `renderShareCard`；预览页含 `ToggleRow` 与 `SHARE_CARD_NOTE`/`SHARE_CARD_SCENE_CUSTOM`；各页面用 `PupuUi.Icon` 且标题无 `PupuUi.Badge()`；`ConsentScreen` 含居中）；全量 `GW :app:assembleDebug :app:testDebugUnitTest`（35+ 类全绿）与 `bash scripts/smoke.sh` 输出 `SMOKE OK`。
  验证：命令退出码 0；`tools/ip_art/build_icon_assets.py --selfcheck` `TOTAL=101/101 OK`。

## 3. 批次 3 · 真机验收与文档（主文件 `docs/IP形象设计-噗噗.md`）

- [x] 3.1 `/tmp/lashi-iptest` 同步构建安装，真机 `344e9023` 截图：① 选填面板「确认」按钮 ② 记录器保存键三态（含简洁列表）③ 时间线直接进入的分享预览页（无中间弹窗）④ 预览页切换「显示备注」前后 ⑤ 保存图片后相册文件与提示 ⑥ 系统分享面板 ⑦ 各页语义图标（时间线/统计/我的/日历/示例卡）⑧ 深色（时间线/统计/预览）⑨ 同意页居中；写入 `openspec/changes/pupu-ui-polish/screenshots.md` + `screenshots/`。
  验证：`ls /tmp/lashi_ui2_*.png | wc -l` ≥ 9；`screenshots.md` 条目齐全。
- [x] 3.2 对照 `docs/ip/01–05` 与用户 4 点诉求逐项判定（不合格回批次 1/2 返工 ≤3 轮）；结论写 `screenshots.md` 首行，并把合并验收结论同步到 `pupu-ui-presence/screenshots.md`（12 类中 ⑨ 改为「直接进预览」证据）与两个变更的 `tasks.md`。
  验证：两份 `screenshots.md` 结论非「失败」。
- [x] 3.3 文档收尾：`docs/IP形象设计-噗噗.md` 第 10 节补「11 张语义图标 + 101 张总量 + 分享直达预览/预览页开关 + 选填确认 + 同意页居中」；`README.md` 统计/资源数更新（101 张、测试数、`build_icon_assets.py`）；两个变更 `state.md` 写验收结论；`git status` 检查无临时文件；`wbspec validate pupu-ui-presence` 与 `wbspec validate pupu-ui-polish` 均通过。
  验证：两条 `wbspec validate` 输出「校验通过」。