# 任务清单（pupu-ui-presence）

> 3 批 / 19 条任务。每批主文件 1 个，**批内任务按依赖顺序**，每批结束必须 `:app:assembleDebug` + `testDebugUnitTest` 全绿。
> 通用命令前缀（`GW`）：`JAVA_HOME="$HOME/Library/Android/jdk/jdk-21.0.13.1+2/Contents/Home" ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew`
> Python：`/Users/shahao/miniconda/bin/python3`（已装 Pillow）。
> 真机：`ADB="$HOME/Library/Android/sdk/platform-tools/adb"`，设备 `344e9023`（Xiaomi 12S Pro / Android 15 / 1220×2712）。
> **禁令**：不引新依赖、不新增权限（Manifest 仍 INTERNET+VIBRATE）、不改 `domain/` 除 `Copy.kt` 外的文件（含 `ShareCardLayouts`/`Motion`/`Analytics`/`Render`）、不改 `Palette.kt`/`Contrast.kt`/`Metrics.kt`/`Tokens.kt`/`RecorderArt.kt`/`BubbleTrack.kt`、不改 `AndroidManifest.xml`、不改 `ShareCardRenderer` 渲染逻辑、不改记录器舞台与气泡交互、不 `pm clear` 设备上原有 `com.poopjournal.app`（用并行测试包 `com.poopjournal.app.iptest` 测）。

## 1. 批次 1 · UI 场景贴图资源生产（主文件 `tools/ip_art/build_ui_assets.py`）

- [x] 1.1 准备 10 张 UI 场景贴图源素材落盘 `tools/ip_art/raw_ui/ui_<name>.png`：从 `docs/ip/04-噗噗日常动作.png` 按 2×3 网格裁出 `write/water/walk/cheer/pat/sleep` 6 格；从 `docs/ip/05-噗噗主海报.png` 裁出主角 `hero`（去标题/台座/背景）；用 `image_gen(transparent=true)` 新生成 `peek`（探头半身：双手扒住边缘、三层卷卷、大眼腮红）、`pencil`（橙色小铅笔、墨线、贴纸感）、`badge`（圆徽：奶油底圆章 + 三层卷卷 + 大眼 + 腮红，无手脚）。
  验证：`ls tools/ip_art/raw_ui/*.png | wc -l` = 10；逐张打开目检与 `docs/ip/01` 设定卡同风格（无五官错位、无脏底）。
- [x] 1.2 编写 `tools/ip_art/build_ui_assets.py`：复用 `build_assets.py` 的去背（角点众数 + flood-fill + 边界 alpha 渐变）→ 最大连通域 bbox → 归一化进 768×768（主体宽 0.84，居中，透明底）→ WebP quality 90 导出到 `app/src/main/res/drawable-nodpi/pupu_ui_<name>.webp`（10 张，平铺）；带 `--selfcheck` 校验总数 90（既有 80 + UI 10）、每张 768×768、透明底存在、文件名与 `PupuArtMap.UI_KEYS` 一致；不改 `build_assets.py` 的 80 张输出。
  验证：`/Users/shahao/miniconda/bin/python3 tools/ip_art/build_ui_assets.py --selfcheck` 退出码 0 输出 `TOTAL=90/90 OK`；重跑幂等（两次输出 md5 一致）。
- [x] 1.3 扩展 `ui/design/PupuArtMap.kt`（仍纯 Kotlin，无 android/androidx import）：新增 `UI_KEYS`（10 个 `pupu_ui_*` 全名：write/water/walk/cheer/pat/sleep/hero/peek/pencil/badge）、`enum class PupuUiPose(val key: String)` 10 项与 `uiKey(pose)`；`allResourceKeys()` = 80 + `UI_KEYS` = 90；`ui/art/PupuSprites.kt` 的 `RES_DRAWABLES` 增 10 条 `"pupu_ui_xxx" to R.drawable.pupu_ui_xxx`。
  验证：`grep -n "import android\|import androidx" ui/design/PupuArtMap.kt` 无输出；`GW :app:compileDebugKotlin` 通过。
- [x] 1.4 更新 `scripts/smoke_static.py` 与 `app/src/test/java/com/poopjournal/PupuArtMapTest.kt`：`PUPU_EXPECTED` 80 → 90（并入 `UI_KEYS` 10 个，常量计数改 90）；三处逐名一致断言加入 `UI_KEYS`；`PupuArtMapTest` 改为断言 90 个资源键 + `UI_KEYS` 10 项唯一/命名 + `uiKey` 10 项映射；保持其他断言不动。
  验证：`/Users/shahao/miniconda/bin/python3 scripts/smoke_static.py` 退出码 0；`GW testDebugUnitTest --tests '*PupuArtMapTest*'` 通过。
- [x] 1.5 离线 QA 拼图 `tools/ip_art/preview/qa_ui_assets.png`：用 `preview_compose.py` 同风格脚本把 10 张 `pupu_ui_*` 分别合成到奶油底、深色底、橙色按钮底、白色卡片角 4 种底上（含 96dp 空态尺寸与 20dp 圆徽尺寸缩放）目检并记录结论。
  验证：拼图存在且 10 张 × 4 底完整；透明边无白边/脏底、20dp 缩略仍可辨三层卷卷轮廓。

## 2. 批次 2 · IP 进入组件与页面 + 分享预览与保存（主文件 `ui/art/PupuUi.kt`）

- [x] 2.1 新建 `ui/art/PupuUi.kt`：`object PupuUi { @Composable fun Pose(pose: PupuUiPose, size: Dp, modifier: Modifier = Modifier, contentDescription: String? = null); @Composable fun Peek(size: Dp = 44.dp); Badge(size: Dp = 20.dp); Pencil(size: Dp = 22.dp); Hero(size: Dp = 120.dp); @Composable fun BrandArt(size: Dp = 200.dp) }`；`Pose` 用 `ImageBitmap.imageResource(R.drawable.…)`（经 `PupuSprites.RES_DRAWABLES` / `PupuArtMap.uiKey` 映射）；`BrandArt` 保留同心两环 + 右下小盾（Canvas），主角换 `pupu_ui_hero`；装饰图 `contentDescription = null`。
  验证：`GW :app:compileDebugKotlin` 通过；`grep -rn "imageResource(\|painterResource(\|BitmapFactory\|Image(" ui/ --exclude-dir=art | grep -v "^ui/art/"` 无输出。
- [x] 2.2 扩展 `ui/design/Components.kt`（全部带默认值向后兼容）：`PrimaryButton(leading: (@Composable () -> Unit)? = null)` 文字左侧槽位（loading/disabled 占位不塌陷、alpha 0.5）；`AppCard(mascot: (@Composable () -> Unit)? = null)` 根 `Box` + 右上角 8dp 内边距、mascot `clearAndSetSemantics` 不拦截点击、`contentPadding` 不变；`SectionHeader(mascot: (@Composable () -> Unit)? = null)` 标题前 20dp + 6dp 间距；`EmptyState` 增 `pose: PupuUiPose = PupuUiPose.PAT`，默认 art 改 `PupuUi.Pose(pose, artSize)`（传 `art` 仍优先；`Illustrations.Empty` 函数保留不删）；`ErrorState` 纸箱 `Box` 右上叠 `PupuUi.Peek(56.dp)`。
  验证：`GW :app:assembleDebug` 通过；未传新参数的既有组件渲染不变（`git diff` 仅新增分支）；`ui/design/` 无 `import android.`。
- [x] 2.3 时间线 `ui/TimelineScreen.kt`：概览卡 `AppCard(mascot = { PupuUi.Peek(44.dp) })`（右上「本周次数/连续记录天数」加 `padding(end = 36.dp)` 防撞）；日期分组 `SectionHeader(mascot = { PupuUi.Badge() })`；空态 `pose = PupuUiPose.WRITE`、`body = Copy.IP_EMPTY_TIMELINE_BODY`；示例卡 `AppCard(mascot = { PupuUi.Badge() })`；「记一笔」`PrimaryButton(leading = { PupuUi.Pencil(22.dp) })`。
  验证：`GW :app:assembleDebug` 通过；`Copy.HOME_EMPTY` 仍逐字作为空态主标题。
- [x] 2.4 统计 `ui/StatsScreen.kt`：概览卡 `mascot = PupuUi.Peek(44.dp)`（右上文本同理留白）；3 个分区 `SectionHeader(mascot = { PupuUi.Badge() })`；形状空态 `pose = PAT`、矩阵空态 `pose = SLEEP`、感受空态 `pose = WATER`，三者 `body = Copy.IP_EMPTY_STATS_BODY`；主标题仍 `Copy.STATS_EMPTY`。
  验证：`GW :app:assembleDebug` 通过；三处 `EmptyState` 均传 `pose`。
- [x] 2.5 我的/关于/回收站/日历/同意页：`ProfileScreen.kt` 顶部品牌卡 `mascot = { PupuUi.Hero(56.dp) }`、4 个分组 `SectionHeader(mascot = { PupuUi.Badge() })`、`AboutScreen` 的 `Illustrations.Empty(size = 120.dp)` → `PupuUi.Hero(120.dp)`；`TrashScreen.kt` 空态 `pose = SLEEP` + `body = Copy.IP_EMPTY_TRASH_BODY`；`CalendarScreen.kt` 月份行左侧加 `PupuUi.Badge(20.dp)`；`ConsentScreen.kt` `Illustrations.Consent()` → `PupuUi.BrandArt()`、主按钮「同意并开始」`leading = { PupuUi.Pencil(22.dp) }`。
  验证：`GW :app:assembleDebug` 通过；同意页双勾选逻辑/卖点文案/隐私政策入口与 `Copy` 原文未改；日历日期格热区未改。
- [x] 2.6 记录器与简洁列表保存键：`RecorderScreen.kt` 与 `ListRecorderScreen.kt` 底部保存 `PrimaryButton` 传 `leading = { PupuUi.Pencil(22.dp) }`（缺项态/可保存态/保存中态三态一致占位）；不改舞台、气泡、抽屉与布局。
  验证：`GW :app:assembleDebug` 通过；`git diff --stat` 显示两文件仅按钮传参行改动。
- [x] 2.7 新建 `ui/art/SharePreview.kt`：`@Composable fun SharePreviewImage(file: File, modifier: Modifier = Modifier)`，`produceState<ImageBitmap?>(null, file.path)` 在 `Dispatchers.IO` 用 `BitmapFactory.decodeFile(...).asImageBitmap()` 解码；`null` 时画 `surfaceAlt` 圆角占位不崩；`Image(bitmap, contentDescription = Copy.SHARE_PREVIEW_TITLE, contentScale = ContentScale.Fit)`。
  验证：`GW :app:compileDebugKotlin` 通过；文件位于 `ui/art/`（不触发位图 API 白名单断言）。
- [x] 2.8 新建 `data/ShareCardStore.kt` 并扩 `domain/Copy.kt` + `res/values/strings.xml`：`ShareCardStore.fileName(now, zone)`（`便便日记-yyyyMMdd-HHmm.png`）、`RELATIVE_DIR = "Pictures/便便日记"`、`enum SaveOutcome { SAVED_GALLERY, NEEDS_SAF, FAILED }`、`saveToGallery(context, file, now, zone)`（API ≥ 29：MediaStore `EXTERNAL_CONTENT_URI` + `DISPLAY_NAME` + `MIME_TYPE=image/png` + `RELATIVE_PATH` + `IS_PENDING` 1→0，失败删行返回 `FAILED`；API < 29 返回 `NEEDS_SAF` 不申请权限）、`writeToUri(resolver, file, uri): Boolean`（SAF fallback 流拷贝）。`Copy.kt` 新增 `IP_EMPTY_TIMELINE_BODY / IP_EMPTY_STATS_BODY / IP_EMPTY_TRASH_BODY / SHARE_PREVIEW_TITLE / SHARE_SAVE_IMAGE / SHARE_GO_SHARE / SHARE_SAVED / SHARE_SAVED_AS / SHARE_SAVE_FAILED` 并双写 `STRING_RESOURCES` 与 `strings.xml`；`SHARE_CARD_GENERATE` 值「生成并分享」→「生成预览」（两处同步）。
  验证：`:app:compileDebugKotlin` 通过；`CopyComplianceTest`、`ForbiddenWordsTest` 全绿（违禁词 0 命中、strings.xml 逐字一致）。
- [x] 2.9 分享预览 UI 与 `JournalApp.kt` 接线：新建 `ui/SharePreviewDialog.kt` 的 `ShareCardPreviewDialog(file, onShare, onDismiss)`（全屏 `Dialog(usePlatformDefaultWidth = false)`，`bg` 底；顶部关闭按钮 + 标题「分享预览」；中部 `SharePreviewImage` 9:16、`weight(1f)` 自适应、圆角描边；底部提示文本 + `SecondaryButton(Copy.SHARE_SAVE_IMAGE)` + `PrimaryButton(Copy.SHARE_GO_SHARE, leading = PupuUi.Pencil(22.dp))`；保存：API ≥ 29 调 `ShareCardStore.saveToGallery` 成功→`SHARE_SAVED`、失败→`SHARE_SAVE_FAILED`；API < 29 用 `rememberLauncherForActivityResult(CreateDocument("image/png"))` 默认文件名 `ShareCardStore.fileName(now)`，回调写 URI 成功→`SHARE_SAVED_AS`）；`ProfileScreen.ShareCardDialog` 主按钮用新文案「生成预览」；`JournalApp.kt`：`shareCard()` 拆为 `renderShareCard(record, spec, now): File?`（render 成功记 `SHARE_CARD_EXPORTED` 并返回 file，不再起 chooser）+ `shareFile(file): Intent`（`renderer.shareIntent(file)`）；新增 `sharePreview: File?` 状态，`ShareCardDialog.onGenerate` → `shareTarget = null; sharePreview = renderShareCard(...)`；预览页 `onShare = { graph.shareFile(it) }` 起 chooser 且保持预览打开，`onDismiss = { sharePreview = null }`。
  验证：`GW :app:assembleDebug` 通过；`AnalyticsEvent.kt` 未改（8 个事件）；`AndroidManifest.xml` 未改。
- [x] 2.10 测试与全量回归：新增 `app/src/test/java/com/poopjournal/ShareCardStoreTest.kt`（`fileName` 格式/时区边界、`RELATIVE_DIR`、`SaveOutcome` 三项）；`smoke_static.py` 增断言（`SharePreviewDialog` 含「保存图片/去分享」常量引用、`ShareCardStore` 位于 `data/`、`PUPU=90`、`ui/art/SharePreview.kt` 存在）；跑 `GW :app:assembleDebug :app:testDebugUnitTest`（34+ 类全绿）、`bash scripts/smoke.sh` 输出 `SMOKE OK`、`tools/ip_art/build_ui_assets.py --selfcheck` 输出 `TOTAL=90/90 OK`。
  验证：上述命令退出码均为 0；`AnalyticsEventTest.whitelistHasExactlyEightEvents` 与 `CopyComplianceTest.fixedCopyIsVerbatimAppendixB8` 仍通过。

## 3. 批次 3 · 真机验收与文档（主文件 `docs/IP形象设计-噗噗.md`）

- [x] 3.1 `/tmp/lashi-iptest` 并行测试包同步 `app/src/main/java` 与 `app/src/main/res`，构建并安装到真机 `344e9023`（包名 `com.poopjournal.app.iptest`）；确认 APK 含 90 个 pupu 资源；冷启动进入时间线。
  验证：`adb -s 344e9023 shell dumpsys package com.poopjournal.app.iptest | grep versionName`；`unzip -l app-debug.apk | grep -c "pupu_ui_"` = 10。
- [x] 3.2 真机截图 12 类写入 `openspec/changes/pupu-ui-presence/screenshots.md`（首行总体结论 + 每项「文件/设备/结论/对照备注」）：① 时间线（概览卡探头、空态「记下来」、示例卡圆徽、记一笔小铅笔）② 记录器保存键（缺项/就绪/简洁列表）③ 统计（概览卡 + 三处空态）④ 我的头部卡 + 关于页 hero ⑤ 回收站空态 ⑥ 日历圆徽 ⑦ 同意页 BrandArt ⑧ 深色（时间线 + 统计 + 预览页）⑨ 字段弹窗「生成预览」⑩ 分享预览页 ⑪ 保存图片后系统相册（`adb -s 344e9023 shell ls /sdcard/Pictures/便便日记/` + 相册截图）⑫ 系统分享面板；截图归档到 `openspec/changes/pupu-ui-presence/screenshots/`（等比缩到 900 宽）+ 离线 `qa_ui_assets.png`。
  验证：`ls /tmp/lashi_ui_*.png | wc -l` ≥ 12；`screenshots.md` 12 类条目齐全。
- [x] 3.3 逐张对照 `docs/ip/01–05` 判定（贴图风格一致性、锚点/角标不遮挡文字、空态主文案与固定文案未变、深色可辨），不合格回批次 1/2 返工（≤3 轮）；最终结论写 `screenshots.md` 首行（通过 / 通过（含待人工确认） / 失败）。
  验证：`screenshots.md` 所有结论非「失败」；返工项有记录。
- [x] 3.4 文档收尾：`docs/IP形象设计-噗噗.md` 增第 10 节「UI 场景贴图（10 张）与页面渗透点位 + 分享预览/保存流程」，更新资源总数 90 与目录说明；`README.md` 更新（90 张贴图、测试数、`tools/ip_art/build_ui_assets.py`、`ui/art/PupuUi.kt`、`ui/SharePreviewDialog.kt`、`data/ShareCardStore.kt`）；`state.md` 写验收结论（四层证据表 + 待人工确认项：Android 8/9 SAF 未真机覆盖）；`git status` 检查无临时文件；`node …/wbspec.cjs validate pupu-ui-presence` 通过。
  验证：`wbspec validate pupu-ui-presence` 输出「校验通过」；`git status --short` 仅含本次与上轮预期文件。