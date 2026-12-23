# 技术设计（pupu-ui-presence）

## 0. 口径

**已定口径（用户明说）**

1. 噗噗 IP 元素要进入按钮、卡片（框框）、空白数据（空态）等 UI 组件，覆盖各个页面；现状「还是之前那个设计」。
2. 点分享后先看到预览效果，再选择「保存图片」或「去分享」。

**推断口径（待确认）**

1. 沿用上一轮资源口径（整套资源批量生成 + 分层/独立 WebP + `drawable-nodpi/` 平铺），新增 **10 张** `pupu_ui_*.webp` 场景贴图；包体预计 +0.3–0.5MB（APK 32.8MB → ~33.2MB）。
2. 「保存图片」写入系统相册 `Pictures/便便日记/`：Android 10+ 免权限直存；Android 8/9（minSdk 26）走系统「另存为」（SAF `CREATE_DOCUMENT`），**不新增存储权限**（Manifest 仍仅 INTERNET + VIBRATE，`smoke_static.py` 的权限断言不变）。若否决：改为全版本走 SAF，多一次系统保存框。
3. IP 只做「点缀」不改版式骨架：既有卡片/按钮尺寸、间距、交互与固定文案（Appendix B8）不变；空态只追加 IP 口吻副文案（新 Copy 常量，双写 `strings.xml`，并过违禁词扫描）。

---

## 1. 资源层：10 张 UI 场景贴图

### 1.1 清单（`PupuArtMap.UI_KEYS`，10 张）

| 键 | 来源 | 用途 |
|---|---|---|
| `pupu_ui_write` | `docs/ip/04` 「记下来」格裁切 | 时间线空态（空数据） |
| `pupu_ui_water` | `docs/ip/04` 「多喝水」格 | 统计 · 感受空态 |
| `pupu_ui_walk` | `docs/ip/04` 「去散步」格 | 备用（日历空月 / 数据加载插画） |
| `pupu_ui_cheer` | `docs/ip/04` 「加油」格 | 备用（错误态 / 保存成功插画位，可先不落页面） |
| `pupu_ui_pat` | `docs/ip/04` 「求摸摸」格 | 统计 · 形状分布空态、`EmptyState` 默认 |
| `pupu_ui_sleep` | `docs/ip/04` 「呼呼睡」格 | 统计 · 场景矩阵空态、回收站空态 |
| `pupu_ui_hero` | `docs/ip/05` 主海报主角（去标题/背景/台座） | 关于页、我的头部卡、同意页品牌插画 |
| `pupu_ui_peek` | `image_gen(transparent=true)` 新生成：噗噗探头半身（双手扒住边缘、大眼、腮红） | 时间线/统计概览卡右上角、错误态 |
| `pupu_ui_pencil` | `image_gen(transparent=true)` 新生成：橙色小铅笔（带墨线、贴纸感） | 主按钮前导小图（CTA） |
| `pupu_ui_badge` | `image_gen(transparent=true)` 新生成：圆徽（奶油底圆章 + 三层卷卷 + 大眼 + 腮红，无手脚） | `SectionHeader` 圆徽、示例卡角标 |

- 规格：768×768 px、透明底、ARGB WebP（quality 90），与现有 80 张贴图同画布；全部平铺在 `res/drawable-nodpi/`（Android res 不允许子目录）。
- 生产：`tools/ip_art/raw_ui/` 存 10 张源图；`tools/ip_art/build_ui_assets.py` 复用 `build_assets.py` 的去背/最大连通域/归一化逻辑（抽公共函数或复制最小实现，**不改**原 80 张输出），产出 `pupu_ui_<name>.webp`；`--selfcheck` 覆盖 80 + 10 = 90 张（数量、768×768、透明底、文件名与 `PupuArtMap.UI_KEYS` 一致）。
- `PupuArtMap`：新增 `UI_KEYS`（10 个全名，与 `FACE_KEYS` 等一致都带 `pupu_` 前缀），`allResourceKeys()` = 80 + `UI_KEYS` = 90；新增纯 Kotlin 枚举 `enum class PupuUiPose(val key: String)`（WRITE/WATER/WALK/CHEER/PAT/SLEEP/HERO/PEEK/PENCIL/BADGE）与 `uiKey(pose)`。
- `PupuSprites.RES_DRAWABLES`：新增 10 条 `"pupu_ui_xxx" to R.drawable.pupu_ui_xxx`（`RES_DRAWABLES` 成为 90 条唯一映射）。
- 离线 QA：`tools/ip_art/preview/qa_ui_assets.png` 把 10 张分别合成到奶油底/深底/橙色按钮底/白色卡片角 4 种底上目检。

### 1.2 备选与取舍

- 方案 A（选定）：裁现有设计稿 7 张 + 新生成 3 张，沿用 768 画布与 WebP 管线。风格与记录器一致、复用既有断言。
- 方案 B：全部 `image_gen` 重画 10 张。多花生成批次且动作设计稿已有，弃。
- 方案 C：用矢量/代码画 UI 装饰（铅笔、圆徽）。与「贴图化 IP」口径不一致且 Canvas 画不出设计稿质感，弃。
- 512 画布导出：体积略小但要改 selfcheck 统一 768 的断言，收益小，弃。

---

## 2. 加载层与组件层

### 2.1 新文件 `ui/art/PupuUi.kt`

仍是**唯一**允许出现位图 API 的目录（`smoke_static.py` 断言：`painterResource(|imageResource(|BitmapFactory|Image(` 仅 `ui/art/`）。对外只暴露：

- `object PupuUi`：
  - `@Composable fun Pose(pose: PupuUiPose, size: Dp, modifier: Modifier = Modifier, contentDescription: String? = null)` — `Image(bitmap = ImageBitmap.imageResource(R.drawable.pupu_ui_xxx), contentDescription = …, modifier = modifier.size(size), contentScale = ContentScale.Fit)`。
  - `@Composable fun Peek(size: Dp = 44.dp, modifier: Modifier = Modifier)`、`Badge(size: Dp = 20.dp)`、`Pencil(size: Dp = 22.dp)`、`Hero(size: Dp = 120.dp)` — 快捷包装，`contentDescription = null`（纯装饰，读屏不重复朗读）。
  - `@Composable fun BrandArt(size: Dp = 200.dp)` — 同意页品牌插画：保留原同心两环 + 右下小盾（Canvas 画环与盾），中间主角改为 `pupu_ui_hero` 贴图（替代旧 `drawPoopFriend`）。
  - 内部 `uiDrawable(pose)` 映射 `pupu_ui_key → R.drawable.pupu_ui_key` 走 `PupuSprites.RES_DRAWABLES`（单一来源，避免第二份 switch）。
- 资源键映射在 `PupuArtMap`（纯 Kotlin）单测，Compose 包装不单测。

### 2.2 `ui/design/Components.kt` 槽位（全部带默认值，向后兼容）

| 组件 | 新参数 | 渲染 |
|---|---|---|
| `PrimaryButton` | `leading: (@Composable () -> Unit)? = null` | 文字左侧 `Row` 槽位（尺寸由调用方给 22–24dp）；`loading`/`enabled=false` 仍占位不塌陷（只降 alpha 0.5）；未传 `leading` 且未传 `icon` 时与现状逐像素一致。 |
| `AppCard` | `mascot: (@Composable () -> Unit)? = null` | 卡片根改为 `Box`，`mascot` 放 `Alignment.TopEnd`，`padding(8.dp)`；`Modifier.clickable` 仍作用于整卡，mascot `Modifier.clearAndSetSemantics {}` 不拦截点击；`contentPadding` 不变（右上角留白由各页面内容自身避免撞角：概览卡右上为「本周次数」两行文本，mascot 放顶部右缘 40–48dp，必要时给右上文本 `padding(end = 40.dp)`）。 |
| `SectionHeader` | `mascot: (@Composable () -> Unit)? = null` | 标题 `Text` 前 `Row` 放 20dp 圆徽 + 6dp 间距；行高不变（`titleM` 行高 ≥ 24sp）。 |
| `EmptyState` | `pose: PupuUiPose = PupuUiPose.PAT`、`artSize` 保留、`art` 槽位保留（传了 `art` 优先）、`body` 保留 | 默认 `art = { PupuUi.Pose(pose, artSize) }`，替代旧 `Illustrations.Empty`（旧函数保留不删，避免大范围删代码）。 |
| `ErrorState` | 无签名变化 | `Illustrations.Error()` 组合保留（纸箱 + `?`），其右上叠 `PupuUi.Peek(56.dp)`（`Box` 包裹）。 |

`ui/design/` 仍不得 `import android.`；`Components.kt` 允许 import `com.poopjournal.ui.art.PupuUi`（不引入位图 API 字样）；`Palette.kt` / `Contrast.kt` / `Metrics.kt` 的纯 Kotlin 断言不变。

### 2.3 逐页落点（IP 渗透表）

| 页面 / 组件 | 落点 | 贴图 | 备注 |
|---|---|---|---|
| 全局 `PrimaryButton` | 主要 CTA 左侧前导 22dp | `Pencil`（主 CTA）/ `Badge`（同意页主按钮用 Pencil） | 调用点：时间线「记一笔」、记录器「拉完了」、同意页「同意并开始」、分享弹窗「生成预览」、预览页「去分享」 |
| 时间线 | 概览卡 `mascot = Peek(44.dp)` | `peek` | 右上角探头，右上「本周次数/连续记录天数」加 `padding(end = 36.dp)` 防撞 |
| 时间线 | 「今天」分组 `SectionHeader(mascot = Badge())` | `badge` | 仅日期分组标题（每个分组一致） |
| 时间线 | 空态 `pose = WRITE` + `body = IP_EMPTY_TIMELINE_BODY` | `write` | 主标题仍为固定 `Copy.HOME_EMPTY`「拉完记一笔，只要 3 下」逐字不变 |
| 时间线 | 示例卡 `AppCard(mascot = Badge(20.dp))` | `badge` | 示例徽标文案不变 |
| 时间线 | 记录卡 | 缩略图已是主体贴图 | 不在记录卡再叠角标，避免列表噪点 |
| 统计 | 概览卡 `mascot = Peek(44.dp)` | `peek` | 同时间线 |
| 统计 | 3 个 `SectionHeader(mascot = Badge())` | `badge` | 形状分布 / 场景×顺畅度 / 便后感受 |
| 统计 | 形状空态 `pose = PAT`；矩阵空态 `pose = SLEEP`；感受空态 `pose = WATER`；`body = IP_EMPTY_STATS_BODY` | `pat/sleep/water` | 主标题仍为 `Copy.STATS_EMPTY`「还没有足够的数据」逐字不变；`artSize = 96.dp` 保留 |
| 我的 | 顶部品牌卡 `AppCard(mascot = Hero(56.dp))`；4 个分组 `SectionHeader(mascot = Badge())` | `hero/badge` | 品牌卡左侧 `AppIconView(RECORD)` 保留 |
| 关于（二级页） | `Illustrations.Empty(size = 120.dp)` → `PupuUi.Hero(size = 120.dp)` | `hero` | 免责声明原文与列表行不动 |
| 回收站 | 空态 `pose = SLEEP` + `body = IP_EMPTY_TRASH_BODY` | `sleep` | 主标题仍为「回收站是空的」 |
| 日历 | 月份切换行左侧加 `PupuUi.Badge(20.dp)` | `badge` | 不改日期格与热区 |
| 同意页 | `Illustrations.Consent()` → `PupuUi.BrandArt()`；主按钮 `leading = Pencil` | `hero/pencil` | 双勾选逻辑、卖点文案、隐私政策入口逐字不动 |
| 错误态 | `ErrorState` 纸箱右上探头 | `peek` | 清空/保留两按钮与文案不动 |
| 记录器 | 底部保存键 `leading = Pencil`（含缺项/保存中三态） | `pencil` | 不动舞台、气泡、布局；简洁列表模式保存键同样加 |
| 加载态 `LoadingState` | 不改（三点动效） | — | 保持轻量 |

### 2.4 文案（`domain/Copy.kt` + `string.xml` 双写，`CopyComplianceTest` 要求逐字一致）

新增常量（不动任何 Appendix B8 固定文案）：

- `IP_EMPTY_TIMELINE_BODY = "噗噗在等你记下今天的第一笔～"`
- `IP_EMPTY_STATS_BODY = "记几笔之后，噗噗就能帮你画出小图表啦"`
- `IP_EMPTY_TRASH_BODY = "回收站空空的，噗噗睡得很香"`
- `SHARE_PREVIEW_TITLE = "分享预览"`
- `SHARE_SAVE_IMAGE = "保存图片"`
- `SHARE_GO_SHARE = "去分享"`
- `SHARE_SAVED = "已保存到相册"`
- `SHARE_SAVED_AS = "已保存到你选的位置"`
- `SHARE_SAVE_FAILED = "保存失败，请重试"`

修改既有值：`SHARE_CARD_GENERATE`「生成并分享」→「生成预览」（同名 key，`STRING_RESOURCES` 与 `strings.xml` 同步改）。`CopyComplianceTest` 未固定该常量，需复跑确认；全部新文案过 `ForbiddenWords` 扫描（`allTexts`）。

---

## 3. 分享预览与保存

### 3.1 流程

```
时间线记录卡「分享」
  → ShareCardDialog（字段勾选 + 摘要，主按钮「生成预览」）
      ├─ 取消 → 无文件
      └─ 生成预览 → JournalApp.shareCard(record, spec) → ShareCardRenderer.render() → File
                      （沿用 ShareCardRenderer.render；render 成功记 SHARE_CARD_EXPORTED）
                      → sharePreview = file（ShareCardDialog 关闭）
  → ShareCardPreviewDialog(file)（全屏）
      ├─ 顶部：标题「分享预览」+ 关闭按钮（X）→ 关闭，回时间线
      ├─ 中部：SharePreviewImage(file)（9:16，fit，圆角，轻阴影）
      ├─ 底部：SecondaryButton「保存图片」 | PrimaryButton「去分享」
      ├─ 保存图片：
      │    ├─ API ≥ 29 → ShareCardStore.saveToGallery(context, file, now)（MediaStore）
      │    │       成功 → 按钮下方提示「已保存到相册」；失败 → 「保存失败，请重试」
      │    └─ API 26–28 → ShareCardStore.needsSaf = true → UI 用 rememberLauncherForActivityResult(CreateDocument)
      │             写文件；成功「已保存到你选的位置」；取消无事；失败「保存失败，请重试」
      └─ 去分享：JournalApp.shareIntent(file) → Intent.createChooser → 系统分享面板（预览页保持打开）
```

- 不重复渲染：一次「生成预览」只 render 一次；「去分享」复用同一 `File`。
- 状态：`JournalApp` 增加 `sharePreview: File?`；关闭预览置 null；再次点「分享」重新走字段弹窗。
- 缓存：文件仍落 `cacheDir/share-card/<ts>.png`（既有行为，不新增清理）。

### 3.2 预览图加载 `ui/art/SharePreview.kt`

- `@Composable fun SharePreviewImage(file: File, modifier: Modifier = Modifier)`：`produceState<ImageBitmap?>(null, file.path)` 在 `Dispatchers.IO` 用 `BitmapFactory.decodeFile` + `asImageBitmap()`；`null` 时画 `surfaceAlt` 圆角占位 + `AppIcon` 图片占位（不崩）。
- 视图：`Image(bitmap, contentDescription = Copy.SHARE_PREVIEW_TITLE, contentScale = ContentScale.Fit)`；此处 `Image(` 位于 `ui/art/`，符合断言白名单。
- 解码 1080×1920 ARGB ≈ 8.3MB 临时内存，预览页关闭即回收（`produceState` 释放引用）；不做额外 inSampleSize（预览要清晰）。

### 3.3 保存层 `data/ShareCardStore.kt`

- `object ShareCardStore`：
  - `enum class SaveOutcome { SAVED_GALLERY, NEEDS_SAF, FAILED }`
  - `fun fileName(now: Long, zone: ZoneId = ZoneId.systemDefault()): String` → `"便便日记-${yyyyMMdd-HHmm}.png"`（纯 Kotlin，JVM 单测）。
  - `const val RELATIVE_DIR = "Pictures/便便日记"`（`Environment.DIRECTORY_PICTURES + "/便便日记"`）。
  - `fun saveToGallery(context: Context, file: File, now: Long, zone: ZoneId): SaveOutcome`：仅 API ≥ 29 走 `MediaStore.Images.Media.EXTERNAL_CONTENT_URI` + `ContentValues(DISPLAY_NAME, MIME_TYPE=image/png, RELATIVE_PATH=RELATIVE_DIR, IS_PENDING=1)` → `openOutputStream` 拷贝 → `IS_PENDING=0`；任一步失败删除插入行并返回 `FAILED`。API < 29 直接返回 `NEEDS_SAF`（不申请权限）。
  - `fun writeToUri(context: Context, resolver: ContentResolver, file: File, uri: Uri): Boolean`：SAF fallback 拷贝流（复用 `SafExporter` 的流拷贝方式，不改 `SafExporter`）。
- 权限：**不新增**。Manifest 权限断言仍为 `["android.permission.INTERNET", "android.permission.VIBRATE"]`。
- 埋点：**不新增事件**（`AnalyticsEventTest.whitelistHasExactlyEightEvents` 保持 8 个）；生成成功照旧记 `SHARE_CARD_EXPORTED`。

### 3.4 预览页 `ShareCardPreviewDialog`（放 `ui/ProfileScreen.kt` 同文件于 `ShareCardDialog` 下方，或新 `ui/SharePreviewDialog.kt`）

- 优先新建 `ui/SharePreviewDialog.kt`（与分享字段弹窗解耦，主文件单一）：`@Composable fun ShareCardPreviewDialog(file: File, onShare: () -> Unit, onDismiss: () -> Unit)`；内部自己处理保存状态（`rememberSaveable` 的 `saveMessage: String?`）与 API<29 的 `CreateDocument` launcher（`rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png"))`，默认文件名 `ShareCardStore.fileName(now)`）。
- 全屏：`Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false))`，`Surface(color = colors.bg, shape = RoundedCornerShape(0.dp))` 满屏，`windowInsetsPadding` + `navigationBarsPadding`。
- 顶部行：`IconButton(CLOSE, Copy.SHARE_PREVIEW_TITLE 关闭, onClick = onDismiss)` + 标题 `titleM`「分享预览」。
- 中部：`Box(weight(1f), contentAlignment = Center)` 内 `SharePreviewImage(file, Modifier.fillMaxWidth().aspectRatio(9f/16f).clip(PoopRadius.lgShape).border(PoopStroke.card, colors.outlineCard))`。
- 底部：提示文本（有 `saveMessage` 时显示 `bodyS`，`inkMuted`；失败用 `amberNotice`）→ `Row`：`SecondaryButton(Copy.SHARE_SAVE_IMAGE, onClick = …)` + `PrimaryButton(Copy.SHARE_GO_SHARE, leading = { PupuUi.Pencil(22.dp) }, onClick = onShare)`。
- 返回键等价关闭（`Dialog` 默认）；`onShare` 由 `JournalApp` 传入（起 chooser，不关预览）。
- 预览页不提供编辑字段入口（要改字段：关闭 → 再点分享）。

### 3.5 `JournalApp` 接线

- `fun shareCard(...)` 改为 `fun renderShareCard(record, spec, now): File?`：render 成功 → 记 `SHARE_CARD_EXPORTED` → 返回 file；不再起 chooser。
- 状态：`var sharePreview by remember { mutableStateOf<File?>(null) }`；`ShareCardDialog.onGenerate` → `shareTarget = null; sharePreview = renderShareCard(...)`；`sharePreview?.let { ShareCardPreviewDialog(file = it, onShare = { graph.shareFile(it) }, onDismiss = { sharePreview = null }) }`。
- `graph.shareFile(file): Intent` = `renderer.shareIntent(file)`（保留原方法，新增薄包装供 chooser）。
- 时间线记录卡 `onShare` 仍进字段弹窗，入口不变。

---

## 4. 兼容、边界与风险

- **固定文案**：`CopyComplianceTest.fixedCopyIsVerbatimAppendixB8` 断言 `HOME_EMPTY / STATS_EMPTY / TRASH_EMPTY` 等必须逐字不变 → 只作为 `title` 保留，IP 口吻只进新 `body` 字段。
- **埋点白名单**：`AnalyticsEventTest` 断言恰 8 个事件 → 不新增事件；保存行为不上报。
- **权限**：`smoke_static.py` 断言权限恰两条 → 不申请 `WRITE_EXTERNAL_STORAGE`；旧系统走 SAF。
- **依赖**：`app/build.gradle.kts` `dependencies` 仍 11 条条目；`MediaStore`、`ActivityResultContracts` 均来自既有依赖（androidx.activity 已在 Compose 模板里）。
- **静态断言**：`smoke_static.py` 位图白名单从 80 改成 90（新增 `UI_KEYS` 比对），`PUPU_EXPECTED` 与 `PupuArtMap` 常量清单、`RES_DRAWABLES` 三处逐名一致；新增一张未登记 webp 必须失败（反向验证后删除）。
- **深色**：UI 贴图不反色、不叠色罩；`pupu_ui_*` 自带墨线在 `bg`/`surface` 深色下均可辨（真机深色截图验证）。
- **小屏/大字体**：`PrimaryButton` 前导占 24dp+6dp，长文案仍 `maxLines = 2`；`AppCard` mascot 不参与 `Column` 测量，不改变卡片高度；空态 pose 96–120dp 与小屏（360dp 宽）无溢出。
- **不改的文件**：`domain/` 除 `Copy.kt` 外的文件（含 `ShareCardLayouts`/`Motion`/`Analytics`/`Render`）、`ui/design/Palette.kt`、`Contrast.kt`、`Metrics.kt`、`Tokens.kt`、`RecorderArt.kt`、`BubbleTrack.kt`、`PoopCanvas.kt`（除保存按钮前导不涉及）、`data/ShareCardRenderer.kt`（除非预览/保存需要新增方法，渲染逻辑不动）、`SafExporter.kt`、`AndroidManifest.xml`；`RecorderScreen.kt` / `ListRecorderScreen.kt` 只改保存键传参。
- **风险**：① 新生成 3 张（peek/pencil/badge）风格是否与设计稿一致——离线拼图 + 真机目检，不合格回批次 1 返工（≤3 轮）；② `image_gen(transparent=true)` 可能带底影/白边——用既有去背管线归一化；③ 预览全屏 Dialog 在系统字体放大时底部按钮挤压——底栏用 `Column` 自适应 + 图片 `weight(1f)`；④ 旧系统 SAF 流程无法真机覆盖（真机 Android 15）——列为「待人工确认」并在 `screenshots.md` 标注；⑤ `ShareCardPreviewDialog` 内 `Image(` 必须在 `ui/art/SharePreview.kt` 而非 `ui/SharePreviewDialog.kt`，避免触发 smoke 的 `ui/` 禁止位图 API 断言。

---

## 5. 不做（明确边界）

- 不重画记录器主体/表情/服饰/道具（沿用 80 张），不改 `PupuSprites.assemblePupuSprites`。
- 不新增第三套插画体系（不做页面顶部大 Banner、不做开屏插画、不做底部导航换图标）。
- 不改分享竖图渲染内容、尺寸、字段、脱敏与 `ShareCardLayouts`。
- 不做图片裁剪/滤镜/水印编辑，不做「长按保存」手势，不做分享到微信/小红书直达。
- 不新增埋点、权限、依赖、字体。