# 任务清单（redesign-poop-journal-ui）

> 3 批 / 24 条任务。每批主文件 1 个，**批内任务按依赖顺序**，每批结束必须 `:app:assembleDebug` + `testDebugUnitTest` 全绿。
> 通用命令前缀（下面写作 `GW`）：`JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew`
> 项目根：`/Users/bennywen/project/bennywen/lashi-app`。规格与设计见同目录 `proposal.md` / `design.md` / `specs/`。
> **禁令**：不引新依赖、不加位图/字体资源、不改 `domain/` 下除 `Copy.kt` 新增条目外的任何文件、不改既有测试断言、真机不 `pm clear` / 不撤回同意 / 不清空全部记录。

## 1. 批次 1 · 设计系统与通用组件（主文件 `ui/design/Tokens.kt`）

- [x] 1.1 新建 `ui/design/Palette.kt`、`ui/design/Contrast.kt`、`ui/design/Metrics.kt`（纯 Kotlin，**不得** `import android.` / `import androidx.`）：按 design.md D2 写浅/深两套色板 hex 常量（键集合两边一致）、8 个 `ColorTone` 的浅/深 tint、`inkFor(tint)`（返回两个候选墨色中对比度更高者）、WCAG 相对对比度函数与 37 对自检表数据（`ContrastPair(name, fg, bg, min)`）、`CalendarGridMetrics.CELL_HEIGHT_DP = 48f`。
  验证：`GW :app:compileDebugKotlin` 通过；`grep -n "import androidx\|import android" app/src/main/java/com/poopjournal/ui/design/{Palette,Contrast,Metrics}.kt` 无输出。
- [x] 1.2 新建 `ui/design/Tokens.kt`：`PoopColors`（浅/深实例，字段名与 Palette token 同名）、`PoopType`（9 档：display/titleL/titleM/titleS/bodyL/bodyM/bodyS/label/labelS，字号/行高/字重按 D3 表）、`PoopRadius`（6 档）、`PoopSpace`（8 档）、`PoopStroke`（5 档）、`PoopElevation`（4 档）、`PoopMotion`（7 档时长）、`LocalPoopColors` + `PoopTheme`；把 `ShapePalette` 从 `PoopCanvas.kt` 迁入并改为 `of(tone: ColorTone?, dark: Boolean)`；`Theme.kt` 的 `PoopJournalTheme` 改为委托 `PoopTheme`（签名不变），`AmberNotice`/`InkStrong`/`InkSoft`/`CardSurface` 保留为**新 token 的别名**并标 `@Deprecated`。
  验证：`GW :app:assembleDebug` 通过；`grep -rn "Color(0x" app/src/main/java/com/poopjournal/ui/ | grep -v "ui/design/Tokens.kt"` 无输出；既有单测 `GW testDebugUnitTest` 全绿。
- [x] 1.3 `domain/Copy.kt` 新增 11 条文案常量（`SCREEN_TIMELINE`/`BACK`/`PREV_MONTH`/`NEXT_MONTH`/`TIME_HOUR`/`TIME_MINUTE`/`DELETED_ONE`/`TRASH_EMPTY`/`CONSENT_POINT_LOCAL`/`CONSENT_POINT_OFFLINE`/`CONSENT_POINT_EXPORT`，取值见 design.md D9）并逐条登记进 `STRING_RESOURCES`；`res/values/strings.xml` 写入同名 `<string>`（**不得**多写未登记条目）。
  验证：`GW testDebugUnitTest --tests '*CopyComplianceTest*'` 通过（含 `stringsXmlMatchesCopyKtWordForWord`）；`python3 scripts/smoke_static.py` 通过（违禁词 0 命中）。
- [x] 1.4 新建 `ui/design/Icons.kt`：`enum class AppIcon`（24 项，含 `purpose: String`）+ `@Composable AppIconView(icon, size, tint, contentDescription?)`（Canvas 手绘 Path，24×24 视口、2dp 圆头描边、`when` 穷尽不写 `else`）+ `Illustrations`（`empty`/`error`/`consent` 三幅，尺寸与构图见 design.md D5）。
  验证：`GW :app:assembleDebug` 通过；`grep -n "else ->" app/src/main/java/com/poopjournal/ui/design/Icons.kt` 无输出；`grep -rn "painterResource(\|Image(" app/src/main/java/com/poopjournal/ui/` 无输出。
- [x] 1.5 新建 `ui/design/Components.kt`（A 组）：`AppTopBar`（`Root`/`Sub`/`Recorder` 三变体，含 `statusBarsPadding()`）、`BottomTabBar`（三 Tab，选中态胶囊底 + 字重 + 文字色三重，`Role.Tab`）、`AppButton` 家族（`PrimaryButton`/`SecondaryButton`/`QuietButton`/`IconButton`）、`StickerChip`（5 态 + 选中放大取 `Motion.params(tier).selectScale`）、`AppCard`、`SectionHeader`、`FilledCountLabel`。尺寸与颜色严格按 design.md D4 第 1–6 项。
  验证：`GW :app:assembleDebug` 通过；代码评审逐项核对 D4 表（圆角/描边/内边距/热区）。
- [x] 1.6 `ui/design/Components.kt`（B 组）：`ListRow`、`ToggleRow`、`CheckRow`、`AppDialog`、`AppSheet`、`UndoBar`、`EmptyState`、`ErrorState`、`LoadingState`（按 design.md D4 第 7–15 项；热区 ≥48dp，`AppDialog` 确认按钮用主按钮样式、`AppSheet` 最大半屏）。
  验证：`GW :app:assembleDebug` 通过；代码评审核对 D4 表。
- [x] 1.7 `ui/design/Components.kt`（C 组）：`StatBar`、`DonutRing`、`HeatCell`（含图例与 `SAMPLE_TOO_SMALL` 标注；格子填充**只按样本数**分档，不按 `ease`）。
  验证：`GW :app:assembleDebug` 通过；代码评审确认 HeatCell 的档位函数入参是 `count` 而非 `ease`。
- [x] 1.8 `MainActivity.kt` 调 `enableEdgeToEdge()` 并按 `isSystemInDarkTheme()` 分发深浅系统栏样式（浅色深图标 / 深色浅图标）；`res/values/themes.xml` 窗口底色改 `#FFFFF8EE`、`res/values-night/themes.xml` 改 `#FF15100C`；`scripts/smoke_static.py` 追加 6 条断言（design.md D11 的 1–6，含「`ui/design/` 三个纯 Kotlin 文件无 android/compose import」「`ui/` 无 `Color(0x`（除 Tokens.kt）」「无 `painterResource(`/`Image(`/`BitmapFactory`」「`app/build.gradle.kts` 依赖条目数不变」「新增文案常量与资源名同时存在」）。
  验证：`bash scripts/smoke.sh` 全绿（静态断言项数由 43 增至 49）。

## 2. 批次 2 · 记录器重做（主文件 `ui/RecorderScreen.kt`）

- [x] 2.1 重做 `ui/PoopCanvas.kt` 主体：贴纸轮廓 `PoopStroke.character` 3dp（`ink`）+ 左上 35° 高光 + 地面椭圆阴影 + 7 个形状按 design.md D6 的「记忆点/画法要点」改用 `cubicTo` 圆润轮廓（硬球粒 5 球簇、结块香肠带 4 凸起、裂纹 3 折线、光滑三层卷曲、软团扁双团、糊状宽摊 6 碎点、水样低水洼 3 飞溅）；面部墨色改 `Palette.inkFor(tint)`；tint 取 `ShapePalette.of(tone, dark)`；占位改引导态（虚线圆 + 3 彩点 +「?」+ 底部 `Copy.PLACEHOLDER_UNSELECTED` 文案 + 2dp/3s 浮动，`bubbleFloatEnabled` 为假时不动）；新增 `RecorderStage`（`weight(1f)` 居中 280dp + 同心 `decorRing` 大圆 + 12 个 `decorDot` + 地面阴影，全部 Canvas）。
  验证：`GW :app:assembleDebug` 通过；真机截 5（记录器首帧占位）确认虚线圈、?、文案与装饰可见且主体仍 132dp。
- [x] 2.2 `ui/PoopCanvas.kt` 表情与道具：9 个 `Expression` 按 design.md D6 表情表重画（含腮红/眉/汗滴/闭嘴线），5 个感受的台词改「舞台顶部小台词气泡」（未选感受不渲染）；`Effect` 9 项映射为道具几何（星星/汗滴/动线/上扬弧）；`REDUCED`/`DEGRADED` 档道具**静态呈现**（不位移不缩放但保留造型），时长仍取 `RenderSpec.durations` 与 `Motion.params(tier)`。
  验证：`GW testDebugUnitTest --tests '*RenderMappingTest*' --tests '*MotionParamsTest*'` 通过（未改断言）；真机截 4/6 确认 4 档顺畅度视觉不同。
- [x] 2.3 `ui/BubbleTrack.kt` 改为 `StickerChip` 贴纸气泡：未选 = `bubbleRestFill` + `outline`(1.5dp `outlineStrong`) + `e1`；选中 = `bubbleSelectedFill` + `emphasis`(2dp) + `label` Medium + `selectScale`；轨道几何（128/96/±12/280/132）、热区 48dp、错落、拦截轻摆 3 次 ±3dp（降级描边闪 1 次）**全部保留**；气泡文字 `maxLines` 随字体缩放（200% 时 2 行）且轨道纵向可滚。
  验证：`GW :app:assembleDebug` 通过；真机截 4 确认未选气泡描边可见（与底色可分）、选中气泡为实心橙底。
- [x] 2.4 `ui/RecorderScreen.kt` 布局重排：`AppTopBar.Recorder`（`✕` 语义 `Copy.CANCEL` + 标题 + 时间胶囊 + 模式切换）→ 步进组指示（`StickerChip` 变体，高 28dp/热区 48dp/已完成带 `CHECK`/当前实心/未完成空心/被拦截琥珀，字体 200% 时横向滚动）→ 组引导语 → `Box(weight(1f))` 包 `RecorderStage` → 快捷条（高 32dp 虚线胶囊 + 尾部 `CHEVRON`，外层 48dp 热区）→ 提示区 → 保存键贴底（52dp + `navigationBarsPadding()`）；删除 `"● "`/`"○ "` 文本伪图标。
  验证：`GW :app:assembleDebug` 通过；真机截 4（形状组）确认「保存键下方无大片空白」「组指示无 ● ○ 字符」。
- [x] 2.5 `ui/RecorderScreen.kt` 交互细节：保存键三态（可用 `primary`/未满描边 + 缺项文案/保存中 `primaryPressed` 且禁连点）、保存冲走 `saveFlushMs` 不变；选填面板改 `AppSheet`（≤半屏、`verticalScroll`、`StickerChip` 选项、非法自定义场景行内提示用 `amberNotice`）；时间选择器弹层改 `AppDialog` 且小时框 label = `Copy.TIME_HOUR`、分钟框 label = `Copy.TIME_MINUTE`（修 `RecorderScreen.kt:538/545` 误用）；草稿与防重弹层改 `AppDialog`（防重三按钮纵向排列）。
  验证：`GW :app:assembleDebug` 通过；`grep -n "Copy.STATS_OVERVIEW" app/src/main/java/com/poopjournal/ui/RecorderScreen.kt` 无输出；真机截 5（颜色组/顺畅度组）+ 点保存确认缺项文案与拦截提示。
- [x] 2.6 `ui/ListRecorderScreen.kt` 同步设计语言：`AppTopBar.Recorder`（无时间胶囊）+ `weight(1f)` 滚动区 + 52dp 保存键贴底；选项改 `StickerChip`（文字用 `bodyL` 以符合 B.9 单行大字号、热区 ≥48dp、选中态描边加粗 + 字重）；分区分组用 `SectionHeader`；选填面板同 2.5 的 `AppSheet`；**不渲染主体与动效**，字段/校验/草稿/防重逻辑一行不改。
  验证：`GW testDebugUnitTest --tests '*ListModeParityTest*'` 通过；真机截 9（简洁列表模式）。
- [x] 2.7 真机截图回归（记录器组）：`adb -s 344e9023 exec-out screencap -p > /tmp/lashi_redesign_NN.png` 覆盖「记录器·未选占位 / 形状组 / 颜色组 / 顺畅度组 / 深色·形状组 / 简洁列表模式」6 张，逐张核对 design.md D6 与 B.3 尺寸；把结论写入 `openspec/changes/redesign-poop-journal-ui/screenshots.md`（编号/文件/设备/结论/备注）。
  验证：`ls -l /tmp/lashi_redesign_*.png` 6 张存在；`screenshots.md` 有 6 行记录；`GW testDebugUnitTest` 全绿。

## 3. 批次 3 · 其余页面与导航接线（主文件 `ui/JournalApp.kt`）

- [x] 3.1 新建 `ui/Nav.kt`（纯 Kotlin：`Screen` 从 `JournalApp.kt:84-94` 原样迁入 + `AppTab`(3 项，图标与文案取 `AppIcon`/`Copy.SCREEN_TIMELINE|SCREEN_STATS|SCREEN_PROFILE`) + `UiState` + `UiRules`（`root`/`selectTab`/`push`/`pop`/`onBack`/`afterRecorderSaved`/`start`/`showsBottomBar`，语义按 design.md D8）；改 `JournalApp.kt` 使用 `UiState`：Tab 切换不叠栈、二级页用 `AppTopBar.Sub` 并隐藏底栏、记录器全屏无底栏、保存成功回时间线根页并置 `highlightId`、取消 `pop()`、`BackHandler` 按 `onBack` 三态、`entry=SHORTCUT` 启动栈为 `[Timeline, Recorder]`；宿主态接线（`undo` 传为浮层、`showRevoke`/`showClear`/`shareTarget` 弹层换 `AppDialog`、外层 `Surface` 换 `PoopColors.bg`）；**移除 `JournalApp.kt:418-422` 对时间线的外层 `verticalScroll` 包裹**（滚动下沉进页面内部，让顶栏与「记一笔」按钮固定）。
  验证：`GW :app:assembleDebug` 通过；`grep -n "import androidx" app/src/main/java/com/poopjournal/ui/Nav.kt` 无输出；真机截「快捷方式启动 → 保存 → 时间线高亮新卡片」并确认底栏恢复。
- [x] 3.2 `ui/TimelineScreen.kt` 上半：`AppTopBar.Root("时间线")` + 日历图标按钮（`AppIcon.CALENDAR`，`Copy.SCREEN_TIMELINE_CALENDAR`）；移除原 4 个文字按钮与页面末尾「回收站」`TextButton`，并同步精简入参（去掉 `onStats`/`onProfile`/`onTrash`，`JournalApp` 调用点一并改）；`OverviewCard` 图形化（`AppCard` + 今日次数 `display` hero 数字 + 本周次数/连续记录天数两列 + 距上次 `labelS` + 「今天还没记」`amberNotice` 中性提示 + 空态 `STATS_EMPTY`，四项数值全部来自入参 `Overview`）；日期筛选条（`${filterDate} · ${filtered.size}` + `AppIcon.CLOSE` 清除，替换 `TextButton(Copy.CLOSE)`）。
  验证：`GW :app:assembleDebug` 通过；真机确认顶栏无文字按钮堆、概览卡已图形化（截图 2/3 在 3.3 完成后一并采集）。
- [x] 3.3 `ui/TimelineScreen.kt` 下半：`RecordCard` 重做（`AppCard` + 中性提示条 `amberContainer` 可折叠 + 形状缩略图形 36dp + 色点 + 顺畅度/场景 `StickerChip` 只读态 + 感受表情与台词 + 缺项「补感受」「补备注」小胶囊点击走 `onEdit` + 操作区 `QuietButton`（`SHARE`/`TRASH` 图标 + 文案，左右两端对齐并各自拦截点击）；`SampleCard` 用 `AppCard` + `SAMPLE_BADGE` 徽标；空态用 `EmptyState(HOME_EMPTY)` + 示例卡；`UndoBar(DELETED_ONE, UNDO)` 浮在底栏之上（5 秒，`highlight` 1.2 秒高亮）；「记一笔」`PrimaryButton` 固定在滚动区外、底栏之上。为 3.8 的 `PresenterTest` 提供纯函数 `RecordCardModel.of(record)`。
  验证：`GW :app:assembleDebug` 通过；真机截 2（有记录）/3（空态）+ 删除一条确认撤销浮层位置不遮挡底栏，撤销后记录回原分组。
- [x] 3.4 `ui/ConsentScreen.kt` + `PolicyScreen`：同意页按 design.md D7 第 1 项重排（`Illustrations.consent` 200dp + `APP_NAME` + `CONSENT_SUMMARY` + 三行卖点（`DEVICE`/`OFFLINE`/`EXPORT` 图标 + 3 条新文案）+ 两个 `CheckRow` 默认未勾 + 禁用态 `PrimaryButton` + `QuietButton`「拒绝」+ `QuietButton`「查看隐私政策」）；`declined` 分支卡片换新组件但保持既有语义；`PolicyScreen` 改 `AppTopBar.Sub`（从同意页进入时不显示返回箭头，改为底部 `SecondaryButton(CLOSE)`）。**不得**改 `agree`/`decline` 分支与门控逻辑。
  验证：`GW :app:assembleDebug` 通过；`grep -n "onClick = onBack) { Text(Copy.CANCEL)" app/src/main/java/com/poopjournal/ui/ConsentScreen.kt` 无输出（政策页不再用「取消」当返回；同意页的 `declined` 分支与弹层里的 `Copy.CANCEL` 不在此模式内）；代码评审确认两个 `CheckRow` 初值为 false。
- [x] 3.5 `ui/StatsScreen.kt` 图形化：`AppTopBar.Root("统计")` + 概览 `AppCard`（`display` 数字）+ 三个分区各用 `SectionHeader` + `AppCard`；形状分布用范围 `StickerChip`（`RANGE_7D`/`RANGE_30D`）+ `StatBar` 列表（可加 `DonutRing`）；场景 × 顺畅度用 `HeatCell` 网格 + 图例「格子深浅 = 样本数」+ `SAMPLE_TOO_SMALL` 标注；便后感受用 `StatBar`（每行前置 `AppIcon.MOOD`）；每区顶部 `FilledCountLabel(filledLabel)`；空分区用缩小的 `EmptyState(STATS_EMPTY)`；**所有数字直接取 `Stats` 返回值，不重算**。提供纯函数 `StatsBarModel.of(share)` 与 `HeatCellModel.of(cell)` 供单测。
  验证：`GW :app:assembleDebug` 通过；真机截 10/11 确认三段都有图形、百分比与 `已填 N 条` 可见、无「正常率/异常率」字样。
- [x] 3.6 `ui/CalendarScreen.kt` + `ui/TrashScreen.kt`：日历改 `AppTopBar.Sub` + 月份行（两个 `IconButton(CHEVRON)`，语义 `PREV_MONTH`/`NEXT_MONTH`，居中 `titleM` 月份）+ 星期表头 + **格高 48dp** 网格（标记改为日期下方 `decorDot` 圆点，选中态三重）+ 底部「本月 N 天有记录」；回收站改 `AppTopBar.Sub` + 空态 `EmptyState(TRASH_EMPTY)` + 条目 `AppCard`/`ListRow`（形状缩略 + 时间 + 摘要）+ 底部「恢复」「彻底删除」（`danger` 文字）+ 彻底删除 `AppDialog` 二次确认（确认按钮 `danger`）。
  验证：`GW :app:assembleDebug` 通过；`grep -n "onClick = onBack) { Text(Copy.CANCEL)" app/src/main/java/com/poopjournal/ui/{CalendarScreen,TrashScreen}.kt` 无输出；真机截 14/15 并确认日期格高度。
- [x] 3.7 `ui/ProfileScreen.kt` + `ui/SettingsScreen.kt` + `ui/AboutScreen.kt`：`ProfileScreen` 改 Tab 根页顶栏 `AppTopBar.Root`（**无返回箭头**），改 4 个分组（`SectionHeader` + `AppCard` + `ListRow`，危险项用 `danger`）+ 顶部数据卡；`SettingsScreen`/`AboutScreen` 改 `AppTopBar.Sub`；设置页改 `ToggleRow` 分组（记录方式带副标题当前值、匿名统计弹层换 `AppDialog`，`STATS_CONFIRM_*` 文案不变）；关于页 `DISCLAIMER` 原文逐字保留 + `ListRow`（版本/联系方式）；`ShareCardDialog` 与 `ClearConfirmDialog` 改 `AppDialog`（`danger` 用于清空/撤回确认，`CLEAR_CHECK` 勾选逻辑不变）。
  验证：`GW :app:assembleDebug` 通过；`grep -n "onClick = onBack) { Text(Copy.CANCEL)" app/src/main/java/com/poopjournal/ui/{ProfileScreen,SettingsScreen,AboutScreen}.kt` 无输出（`ProfileScreen.kt` 里弹层自身的 `Copy.CANCEL` 属合法用法）；真机截 12/13/16。
- [x] 3.8 新增 5 个 JVM 单测类（`app/src/test/java/com/poopjournal/`）：`DesignTokenTest`（深浅键集合相等、37 对对比度全部达标、`inkFor` 16 组合 ≥3:1、token 档数 9/6/8/5/4/7、`CalendarGridMetrics.CELL_HEIGHT_DP >= 48f`、`TrackGeometry` 的 B.3 常量等于 design 值 132/280/128/96/12/32/52/28）、`AppIconRegistryTest`（`AppIcon.entries.size == 24`、名称集合与 D5 一致、`purpose` 非空）、`UiRulesTest`（切 Tab 不叠栈、`pop` 边界、`onBack` 三态、`afterRecorderSaved`、`start(SHORTCUT, id)`、`showsBottomBar`）、`PresenterTest`（`RecordCardModel`/`StatsBarModel`/`HeatCellModel` 映射与「不重算」约束）、`RecorderArtTest`（形状/表情/道具/占位画法映射 + 降级档静态标记）；随后跑全量 `GW testDebugUnitTest`。
  验证：`GW testDebugUnitTest` 全绿（既有 27 类 + 新增 5 类）。
- [x] 3.9 真机截图回归（其余 10 张）并收尾：覆盖「时间线空态 / 时间线有记录 / 统计有数据 / 统计空态 / 我的 / 设置 / 日历 / 回收站 / 关于 / 深色·时间线（`adb shell cmd uimode night yes` 测完 `night no` 复原）」；补写 3.1 的快捷方式截图，合计 17 项写入 `screenshots.md`；最后跑 `bash scripts/smoke.sh`。
  验证：`bash scripts/smoke.sh` 输出 `SMOKE OK`（静态断言 49 项全过）；`screenshots.md` 覆盖 17 项；逐项核对改动文件清单确认未改 `domain/` 业务文件、`Motion.kt`、`app/build.gradle.kts`、`.codebuddy/`（本项目非 git 仓库）。
