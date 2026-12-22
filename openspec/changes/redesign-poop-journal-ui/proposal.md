# redo: 对已交付的《便便日记》Android App 做纯 UI / 视觉重设计

## Why

用户对已交付版本的实际反馈是「页面、ui 毫无设计可言，要重新设计」。真机截图取证（Xiaomi 12S Pro，API 35，1220×2712）与代码走查一致确认这不是主观审美问题，而是四个可定位的缺陷：

1. **设计系统不存在**：`ui/Theme.kt` 仅 45 行、6 个色值，没有 Typography / Shape / Dimens / Elevation / Motion 层。全仓硬编码 7 档字号（11–20sp，12sp 单值出现 44 次）与 13 档 dp（0.5–52dp），任何视觉调整都是逐页面改魔法数。
2. **系统栏与内容重叠**：targetSdk 35 + API 35 强制 edge-to-edge，但工程里没有 `enableEdgeToEdge()`、没有 `Scaffold`/`WindowInsets`/`systemBarsPadding`，同意页、时间线、记录器的顶栏被状态栏压住（真机截图可见状态栏图标与顶栏文字重叠）。
3. **信息架构是「文字按钮堆」**：`TimelineScreen.kt:66-72` 的顶栏一行塞了「便便日记 + 日历 + 统计 + 我的」4 个文字按钮，回收站是页面末尾一个裸 `TextButton`（:137）；7 个二级页的标题是 Row 内左对齐 `Text`，返回键用 `Copy.CANCEL`（"取消"）冒充返回；记录的丰富字段在卡片里被压成「光滑 · 棕色 · 顺畅」一行纯文本（`RecordCard:250-253`）。
4. **可视化记录器的「图形优先」没有真正做到**：气泡是白底 0.5dp 描边贴在米白底上（几乎不可见），未选形状时只有虚线圈加一个「?」缺少角色感，组指示是「● ○」文本伪图标，舞台 280dp 只占屏高约 22%，保存键下方约 40% 屏高是纯空白。

需求侧已经冻结（功能、数据模型、业务规则、口径、合规红线全部不变），所以这次是**纯呈现层重设计**：用一套完整设计系统 + 图形化组件 + 新的壳层导航，把「先看到一只有表情的大便」这个已写在 PRD 附录 B.1 的设计目标真正做出来。

## What Changes

**新增（设计系统，`app/src/main/java/com/poopjournal/ui/design/`）**

- `Palette.kt` / `Contrast.kt`：浅色 + 深色两套完整色板（原始 hex 常量，纯 Kotlin，可直接 JVM 单测）+ WCAG 相对对比度纯函数与必须达标的对照表。
- `Tokens.kt`：色板 → Compose `Color` 的映射、9 档字阶、6 档圆角、8 档间距、5 档描边、4 档浮层阴影、UI 级动效时长；`PoopTheme`（替换现有 `PoopJournalTheme` 实现，签名不变）。`Theme.kt` 的 `AmberNotice` / `InkStrong` / `InkSoft` / `CardSurface` 保留为新 token 的别名，保证分批次迁移期间始终可编译。
- `Icons.kt`：24 枚自绘图标注册表（`AppIcon` 枚举 + Canvas/Path 绘制）+ 3 幅空态/错误/同意页插画。零新依赖、零位图、零字体文件。
- `Components.kt`：AppTopBar（主/二级）、BottomTabBar（时间线/统计/我的）、AppButton 家族、StickerChip（贴纸气泡/胶囊，5 态）、AppCard、SectionHeader、ListRow、ToggleRow、CheckRow、AppDialog、AppSheet、UndoBar、EmptyState / ErrorState / LoadingState、StatBar / DonutRing / HeatCell。

**改造（页面与壳层）**

- `MainActivity.kt`：`enableEdgeToEdge()` + 浅/深两套系统栏图标样式。
- `JournalApp.kt`：自研 `Screen` 栈升级为「三 Tab 根 + 可压栈二级页 + 记录器全屏」，Tab 切换不叠栈，记录器保存后回时间线并高亮新卡片（保持 FR-29 快捷方式语义），`BackHandler` 规则化。
- 10 个页面全部按新设计系统重排：同意页（品牌插画 + 三行卖点 + 双勾选）、时间线（图形化概览卡 + 图形化记录卡 + 空态 + 撤销浮层）、记录器（舞台构图/贴纸气泡/步进胶囊/保存键贴底）、简洁列表模式、统计（条形/环形/热力块）、日历、回收站、我的、设置、关于、隐私政策。
- `Copy.kt` + `res/values/strings.xml` 双写新增 11 条中性文案（"时间线"、"返回"、"上个月"、"下个月"、"时"、"分"、"已删除这条记录"、"回收站是空的" + 同意页三行卖点），并修正 `RecorderScreen.kt:545` 分钟框误用 `Copy.STATS_OVERVIEW`、7 处返回键误用 `Copy.CANCEL`（其中 5 处改为返回箭头，2 处随 Tab 化去掉返回键）。
- `scripts/smoke_static.py` 新增断言：`ui/design/` 之外不出现色值字面量、`ui/` 不出现 `painterResource(`/`Image(` 位图调用、依赖条目数不增。

**不改（硬约束）**

- 不改任何业务逻辑、字段集合、数据模型、加密与存储、统计口径、导出与分享竖图版式、快捷方式语义、匿名统计白名单、启动门控顺序（D13）。
- 不改附录 B.3 固定尺寸（主体 Ø132dp、舞台高 280dp、气泡 12sp/内边距 6×10dp/圆角 999dp、热区 ≥48dp、快捷条 32dp、保存键 52dp）与 B.6 动效参数表（`domain/Motion.kt` 一行不改）。
- 不改附录 B.8 固定文案；不出现「正常 / 异常」判定与疗效 / 绝对化文案。
- 不引任何新第三方依赖（无图标库、无字体、无图片库、无新 Compose 库）；`domain/` 保持纯 Kotlin 不 import `android.*`。

## Capabilities

### New Capabilities

- `ui-design-system`: 设计 token 单一来源（浅/深双色板、字阶、圆角、间距、描边、浮层、动效时长）、对比度自检、自绘图标注册表、共享组件库与统一弹层/空态、记录器艺术规范（B.3/B.6 参数内）、无障碍与降级、文案双写与中性口径。
- `app-shell-navigation`: 三 Tab 底栏（时间线/统计/我的）与根页、顶栏两种变体与返回语义、记录器全屏与回栈规则、edge-to-edge 下的系统栏 insets、读屏焦点顺序。
- `ui-page-redesign`: 各页面在新设计系统下的布局与状态清单（同意页、时间线、统计、日历、回收站、我的、设置、关于、政策、简洁列表模式）以及「视觉改造不改功能」的回归护栏。

### Modified Capabilities

无。既有 7 个主规格（`visual-recorder`、`record-timeline`、`local-insights`、`consent-and-privacy`、`local-data-store`、`data-export`、`share-card-and-shortcuts`）的**需求文本一字不改**——本次不新增、不删除、不修改任何功能需求；所有新增需求写入上面三个新能力，并在各自 `spec.md` 顶部标注「与旧规格的关系：旧 FR 不变，本能力只约束视觉与导航呈现」。

## Impact

- **代码**：`ui/` 全部 15 个文件（`Theme.kt`、`JournalApp.kt`、`RecorderScreen.kt`、`ListRecorderScreen.kt`、`PoopCanvas.kt`、`BubbleTrack.kt`、`TimelineScreen.kt`、`ConsentScreen.kt`、`StatsScreen.kt`、`CalendarScreen.kt`、`TrashScreen.kt`、`ProfileScreen.kt`、`TimelineState.kt`、`A11y.kt`、`RecorderViewModel.kt`）、`MainActivity.kt`、`domain/Copy.kt`（仅新增文案与登记表）、`res/values/strings.xml`、`scripts/smoke_static.py`，新增 `ui/design/` 5 个文件与 3 个单测文件。
- **不动**：`domain/` 其余文件（含 `Motion.kt`、`Stats.kt`、`Recorder.kt`、`Render.kt`、`ForbiddenWords.kt`）、`data/` 全部、`AndroidManifest.xml`（权限、`allowBackup=false`、备份规则）、`app/build.gradle.kts` 依赖、`docs/PRD-便便日记-v1.0.md`、`openspec/specs/` 主规格、已归档变更。
- **验收门槛**：`./gradlew assembleDebug`、`./gradlew testDebugUnitTest`（既有 27 个测试类 / 312 项断言必须保持全绿）、`bash scripts/smoke.sh`（43 项静态断言 + 新增断言）、真机截图回归 17 项。
- **风险**：真机视觉验收依赖人工；`res/` 零位图约束意味着所有图形必须代码自绘，观感风险集中在记录器主体与 7 个形状的路径质量上。
