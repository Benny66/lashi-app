# 设计（redesign-poop-journal-ui）

> 本文件是实现与验收的**唯一契约**：实现者不需要读需求讨论记录，照本文件即可写代码；验收者照本文件即可逐条断言。凡标「**推断，待确认**」的条目为本次设计自行拟定、未经用户确认的口径，已给出备选与回退方案（见「未解问题」OQ-1 ~ OQ-3）。

## Context

**现状（已核对源码与真机截图，Xiaomi 12S Pro / API 35 / 1220×2712）**

| 症状 | 证据 |
|---|---|
| 设计 token 几乎不存在 | `ui/Theme.kt` 全文件 45 行，只有 1 个 `AmberNotice` + 3 个命名色 + 两个 `lightColorScheme`/`darkColorScheme`；没有 Typography / Shape / Dimens / Elevation。全仓 `fontSize = ` 硬编码 7 档（11–20sp，其中 12sp 出现 44 次）；硬编码 dp 13 档（0.5–52dp） |
| 系统栏压住内容 | 无 `enableEdgeToEdge()`、无 `WindowInsets`/`systemBarsPadding`/`Scaffold`；时间线截图可见状态栏图标与「便便日记」顶栏重叠 |
| 顶栏是文字按钮堆 | `TimelineScreen.kt:66-72` 一行 4 个元素（标题 + 日历 + 统计 + 我的 三个 `TextButton`）；`TimelineScreen.kt:137` 回收站是页面末尾裸 `TextButton` |
| 二级页无返回语义 | `CalendarScreen.kt:50`、`TrashScreen.kt:42`、`StatsScreen.kt:55`、`ProfileScreen.kt:61`、`ProfileScreen.kt:128`（`SettingsScreen`）、`ProfileScreen.kt:191`（`AboutScreen`）、`ConsentScreen.kt:117`（`PolicyScreen`）共 7 处用 `TextButton(Copy.CANCEL)`（"取消"）当返回键；标题是 Row 内左对齐 `Text` |
| 时间线信息被压平 | `OverviewCard` 是三列纯数字；`RecordCard:250-253` 把三个字段拼成「光滑 · 棕色 · 顺畅」一行纯文本；补感受/补备注是两行琥珀文字；操作区两个 `TextButton` 缩进不齐；一屏约 40% 空白 |
| 记录器「图形优先」未落地 | 气泡 `surface` 底 + 0.5dp/12% alpha 描边贴米白底（截图几乎看不见）；未选形状只有虚线圈 + 「?」；舞台 280dp 只占屏高约 22%；组指示是 `"● " + label` 文本伪图标（`RecorderScreen.kt:452`）；保存键下方约 40% 屏高纯空白 |
| 统计页零图形 | `StatsScreen.kt:85-134` 三段全是文本行；FR-21 占比与 FR-22 矩阵没有可视化 |
| 弹层/空态未 token 化 | `AlertDialog`/`ModalBottomSheet` 取 Material 默认圆角与配色；空态只有一行文字 |

**用户已确认的三项前提（硬前提，不得改写）**

1. 视觉风格 = **活泼图形优先**：高饱和配色、胖圆角、贴纸感气泡、更强动效，像小游戏——最贴 PRD 附录 B.1「先看到一只有表情的大便」。**同时守住底线**：对比度 ≥4.5:1、热区 ≥48dp、TalkBack、字体 200%、色弱不单靠颜色、减弱动态/低帧率降级、**不出现「正常 / 异常」判定与疗效、绝对化文案**。
2. 信息架构 = 新增**三 Tab 底栏**（时间线 / 统计 / 我的）；记录器全屏不显示底栏；二级页改为「返回箭头 + 标题」；允许改造 `JournalApp.kt` 的自研 `Screen` 栈与 `BackHandler`；允许修正现有文案误用。
3. 主题 = **跟随系统深浅色**，重做浅色 + 深色两套完整色板，不加手动开关开关项。

**冻结项**：功能、字段、校验、统计口径、存储与加密、导出与分享竖图版式、快捷方式语义、匿名统计白名单、D13 启动顺序、附录 B.3 固定尺寸、附录 B.6 动效参数表（`domain/Motion.kt` 不改）、附录 B.8 固定文案。

## Goals / Non-Goals

**Goals**

- 一套可单测的设计 token（浅/深双色板、9 档字阶、6 档圆角、8 档间距、5 档描边、4 档浮层、UI 级动效时长），页面零硬编码色值与字号。
- 一套共享组件库，把弹层、空态、错误态、列表行、统计图形全部 token 化。
- 三 Tab 壳层 + 三种顶栏 + 规则化回栈 + edge-to-edge insets。
- 记录器在 B.3/B.6 参数内做到「有角色感」：舞台装饰、贴纸气泡、步进胶囊、表情与道具、保存键贴底。
- 统计页四项内容图形化，数值一律来自 `Stats`，UI 零重算。
- 全部图形代码自绘，零位图、零字体、零新依赖；既有 27 个测试类与 43 项静态断言保持全绿。

**Non-Goals（本次明确不做）**

- 不做任何功能新增/删除：不加首页搜索、不加分组筛选（仅保留已有的按日期筛选）、不加提醒推送、不加拍照/语音、不加云同步/账号、不加导出新格式。
- 不改分享竖图版式（`ShareCardLayout.kt` 一行不改）、不改竖图配色。
- 不改 `domain/` 下任何业务文件（`Motion.kt`、`Stats.kt`、`Recorder.kt`、`Render.kt`、`Validate.kt`、`SaveGuard.kt`、`Portable.kt`、`Analytics.kt`、`Enums.kt`、`Model.kt`、`ForbiddenWords.kt` 一行不改）；`domain/Copy.kt` 只允许「新增 11 条文案 + 登记表条目」，不改既有条目取值。
- 不引第三方依赖：无图标库（不用 `material-icons-extended`）、无字体文件、无图片库、无图表库、无新 Compose 库（不引 `navigation-compose`）。
- 不做平板/折叠屏/横屏专属布局（Manifest 已竖屏锁定）。
- 不做动效编排新参数（B.6 参数表一字不改）。
- 不改 `AndroidManifest.xml`、`app/build.gradle.kts`、`gradle/libs.versions.toml`。
- 不动 `docs/PRD-便便日记-v1.0.md`、`openspec/specs/` 主规格、已归档变更、`.codebuddy/skills/openspec-*`。

## Decisions

### D1 设计方向怎么落地：三条不可退让的边界

「活泼图形优先」在实现上被翻译成三条可检查的规则，避免做成玩具又保住合规：

1. **一屏一主角**：每个页面的视觉中心只有一个（时间线 → 记录卡；记录器 → 中心主体；统计 → 分布图；同意页 → 品牌插画）。其余元素降噪（去框、去线、去多余文字按钮）。
2. **色彩只表达「选择」和「类别」，绝不表达「好坏」**：`primary` = 当前选中/主操作；8 个形状 tint = 形状类别本身；矩阵格深浅 = **样本数**（不是顺畅度好坏）。禁词表已禁「正常率/异常率」，矩阵也不允许按 `ease` 做冷热。
3. **图形必须自证**：任何图形块同时带文字标签 + 数值 + 描边（色弱与灰度下仍可读）。

### D2 色板 token（浅 / 深）与对比度自检

**实现位置**：`ui/design/Palette.kt`（纯 Kotlin `Long`/`Int` hex 常量，无 `android.*` 与 Compose import，可直接 JVM 单测）+ `ui/design/Contrast.kt`（纯 Kotlin 对比度函数与自检表）+ `ui/design/Metrics.kt`（纯 Kotlin 常量：`CalendarGridMetrics.CELL_HEIGHT_DP = 48f` 等可被单测断言的布局下限）+ `ui/design/Tokens.kt`（映射为 Compose `Color`，`ShapePalette` 迁到此处）。前三个文件**不得**出现 `import android.` 或 `import androidx.compose.`（smoke 断言）。

**色板表**（`Palette.light` / `Palette.dark`，token 名两边必须各有一个取值，单测断言键集合相等）

| token | 浅色 | 深色 | 用途 |
|---|---|---|---|
| `bg` | `#FFF8EE` | `#15100C` | 页面底 |
| `surface` | `#FFFFFF` | `#221A14` | 卡片 / 面板 / 底栏底 |
| `surfaceAlt` | `#FFF1DE` | `#2C2218` | 次级容器：输入框底、未选胶囊底、条形轨道、禁用按钮底 |
| `ink` | `#221812` | `#F6EDE2` | 主文字 / 主图标 |
| `inkMuted` | `#6B5B4E` | `#C4B4A4` | 次要文字 / 未选中图标 |
| `inkInverse` | `#FFFFFF` | `#1A130D` | 反色底上的文字（仅用于 `scrim` 上的弹层外文字） |
| `primary` | `#F2681F` | `#FF8A4C` | 主按钮底、选中气泡底、强调填充 |
| `primaryPressed` | `#FF8B3D` | `#E97B3C` | 主色按下态（按下即「变亮 + 下沉 1dp」，游戏化手感） |
| `onPrimary` | `#2A1500` | `#2A1500` | 主色底上的文字与图标 |
| `primaryContainer` | `#FFE2CC` | `#4A2A12` | 选中行底、高亮卡片底 |
| `onPrimaryContainer` | `#5A2600` | `#FFD9BE` | `primaryContainer` 上的文字 |
| `primaryText` | `#C24A12` | `#FFB27A` | 浅底上的强调文字（文字按钮、Tab 选中文字、条形数值） |
| `outlineCard` | `#C9B49B` | `#4A3D30` | 卡片 / 容器描边（装饰性，不承担语义边界） |
| `outlineStrong` | `#8A7562` | `#B39C86` | **语义边界**：气泡描边、输入框描边、开关轨道、条形外框、日期格边框 |
| `amberNotice` | `#8A6414` | `#F0C878` | 中性提示条文字/图标、久蹲提示、小样本标注、拦截提示 |
| `amberContainer` | `#FFF1CE` | `#3A2C0E` | 中性提示条底 |
| `danger` | `#B3261E` | `#FF8A80` | **仅**「彻底删除」二次确认的确认文字与图标（推断，待确认 OQ-3） |
| `bubbleRestFill` | `#FFFFFF` | `#2C2218` | 未选中气泡 / 胶囊底 |
| `bubbleSelectedFill` | `#F2681F` | `#FF8A4C` | 选中气泡 / 胶囊底（= `primary`） |
| `onBubbleSelected` | `#2A1500` | `#2A1500` | 选中气泡文字（= `onPrimary`） |
| `decorRing` | `#FFD9BE` | `#3A2C0E` | 记录器舞台大圆、装饰环（纯装饰，允许低对比） |
| `decorDot` | `#FFC94A` | `#E8BC4A` | 舞台彩点、星星道具 |
| `scrim` | `#000000` @45% | `#000000` @60% | 弹层遮罩 |
| `shadow` | `#7A5A3A` @18% | `#000000` @45% | 浮层阴影色 |
| `heat0..heat4` | `#FFFFFF` `#FFE2CC` `#FFC49B` `#FF9E64` `#F2681F` | `#2C2218` `#4A2A12` `#64381A` `#824A22` `#A05426` | 矩阵格按样本数分档（0 / 1 / 2 / 3–5 / ≥6） |
| `onHeat` | `#2A1500` | `#FFEFE0` | 矩阵格内样本数文字 |
| `series1..5` | `#D6427E` `#0E8A7C` `#7C5CE0` `#1B7FBF` `#B8730A` | `#FF8FA3` `#5FD3C4` `#B9A2FF` `#7CC7F0` `#F2C460` | 多系列图形与装饰（不做页面正文色） |
| `tintInk` 候选 | `#221812` / `#FFF1E3` | 同左 | 主体面部墨色候选，两个候选对 8 tint 取最大对比（见 D6） |

**对比度自检表（`ui/design/Contrast.kt` 内登记为数据，单测逐对断言；数值为 WCAG 相对对比度）**

| 浅色前景 / 背景 | 实测 | 要求 |
|---|---|---|
| `ink` / `bg` | 16.49 | ≥4.5 |
| `ink` / `surface` | 17.39 | ≥4.5 |
| `ink` / `surfaceAlt` | 15.64 | ≥4.5 |
| `inkMuted` / `bg` | 6.16 | ≥4.5 |
| `inkMuted` / `surface` | 6.50 | ≥4.5 |
| `inkMuted` / `surfaceAlt` | 5.85 | ≥4.5 |
| `onPrimary` / `primary` | 5.62 | ≥4.5 |
| `onPrimary` / `primaryPressed` | 7.47 | ≥4.5 |
| `primaryText` / `bg` | 4.65 | ≥4.5 |
| `primaryText` / `surface` | 4.90 | ≥4.5 |
| `onPrimaryContainer` / `primaryContainer` | 9.93 | ≥4.5 |
| `ink` / `primaryContainer` | 14.08 | ≥4.5 |
| `amberNotice` / `amberContainer` | 4.78 | ≥4.5 |
| `ink` / `bubbleRestFill` | 17.39 | ≥4.5 |
| `onBubbleSelected` / `bubbleSelectedFill` | 5.62 | ≥4.5 |
| `danger` / `surface` | 6.54 | ≥4.5 |
| `onHeat` / `heat4`（最差档） | 5.62 | ≥4.5 |
| `outlineStrong` / `surface` | 4.37 | ≥3 |
| `outlineStrong` / `bg` | 4.15 | ≥3 |

| 深色前景 / 背景 | 实测 | 要求 |
|---|---|---|
| `ink` / `bg` | 16.31 | ≥4.5 |
| `ink` / `surface` | 14.79 | ≥4.5 |
| `ink` / `surfaceAlt` | 13.44 | ≥4.5 |
| `inkMuted` / `bg` | 9.37 | ≥4.5 |
| `inkMuted` / `surface` | 8.49 | ≥4.5 |
| `inkMuted` / `surfaceAlt` | 7.72 | ≥4.5 |
| `onPrimary` / `primary` | 7.46 | ≥4.5 |
| `onPrimary` / `primaryPressed` | 6.11 | ≥4.5 |
| `primaryText` / `surface` | 9.71 | ≥4.5 |
| `primaryText` / `bg` | 10.71 | ≥4.5 |
| `onPrimaryContainer` / `primaryContainer` | 9.76 | ≥4.5 |
| `amberNotice` / `amberContainer` | 8.56 | ≥4.5 |
| `ink` / `bubbleRestFill` | 13.44 | ≥4.5 |
| `onBubbleSelected` / `bubbleSelectedFill` | 7.46 | ≥4.5 |
| `danger` / `surface` | 7.50 | ≥4.5 |
| `onHeat` / `heat4`（最差档） | 4.93 | ≥4.5 |
| `outlineStrong` / `surface` | 6.54 | ≥3 |
| `outlineStrong` / `bg` | 7.21 | ≥3 |

**8 个形状 tint（浅 / 深）与面部墨色选择**（`ShapePalette` 由 `PoopCanvas.kt` 迁至 `ui/design/Tokens.kt`，`ShapePalette.of(tone, dark)` 新签名；`PoopCanvas` 内不再写死色值）

| `ColorTone` | 浅色 tint | 选中的墨色 | 对比 | 深色 tint | 选中的墨色 | 对比 |
|---|---|---|---|---|---|---|
| `BROWN` 棕色 | `#A9683F` | `#FFF1E3` | 4.00 | `#C98A5E` | `#221812` | 6.03 |
| `DARK_BROWN` 深棕 | `#7A4B28` | `#FFF1E3` | 6.61 | `#A46B41` | `#FFF1E3` | 3.98 |
| `YELLOW` 黄色·黄褐 | `#D8A21E` | `#221812` | 7.54 | `#E8BC4A` | `#221812` | 9.71 |
| `GREEN` 绿色 | `#6F9A3C` | `#221812` | 5.27 | `#93BE5C` | `#221812` | 8.08 |
| `BLACK_TARRY` 黑色·柏油样 | `#3F3A36` | `#FFF1E3` | 10.13 | `#7D7770` | `#FFF1E3` | 3.99 |
| `RED` 红·暗红 | `#C0504A` | `#FFF1E3` | 4.22 | `#E07A72` | `#221812` | 5.96 |
| `PALE` 灰白·陶土色 | `#CBBFAF` | `#221812` | 9.62 | `#D9CDBD` | `#221812` | 11.11 |
| `OTHER` 其他 | `#9A8C7D` | `#221812` | 5.32 | `#B2A291` | `#221812` | 7.02 |

> 规则：`inkFor(tint) = if (contrast(#221812, tint) >= contrast(#FFF1E3, tint)) #221812 else #FFF1E3`。16 个组合的最小值 3.72（浅色 `RED` 取 `#221812` 时 3.72 < 4.22，故实际取 `#FFF1E3`；最小值出现在深色 `DARK_BROWN` 3.98 与浅色 `BROWN` 4.00）。**单测断言：16 个组合的最大对比度均 ≥ 3:1**。面部特征为图形元素而非文本，且关键信息另有文字标签，故按 3:1 验收。

**备选与否决**

- 备选 A：直接把 Compose `Color` 写进 `Tokens.kt` 并在单测里断言色值。**否决**：单测会加载 Compose 运行时类型，色值断言与对比度计算应脱离 UI 框架；且 hex 常量能同时被 `Palette` 与 `Contrast` 消费。
- 备选 B：弃用 Material3 主题，全部自绘控件。**否决**：`AlertDialog`、`ModalBottomSheet`、`Switch`、`Checkbox`、`OutlinedTextField` 仍读 `MaterialTheme`，弃用会带来大量自绘工作与无障碍风险。采用「`MaterialTheme.colorScheme` 由新色板派生 + 组件层覆盖 shape/排版/颜色」。
- 备选 C：深色只做亮度反转（不重选色）。**否决**：`BLACK_TARRY` 在深色底上不可辨（原 `#3A3A3A` 对 `#15100C` 仅 1.4:1），必须为两套主题各选一组 tint。

### D3 字阶 / 圆角 / 间距 / 描边 / 浮层 / 动效时长 token

**字阶（`PoopType`，9 档；`sp` / 行高 `sp` / 字重）**

| token | size / lineHeight | weight | 用途 |
|---|---|---|---|
| `display` | 32 / 38 | ExtraBold(800) | 概览卡 hero 数字、环形图中心数字 |
| `titleL` | 22 / 28 | Bold(700) | 同意页应用名、空态主文案 |
| `titleM` | 18 / 24 | Bold(700) | 卡片标题、统计分区标题 |
| `titleS` | 15 / 20 | Medium(500) | **顶栏标题（B.3 固定 15sp/500）**、记录器标题 |
| `bodyL` | 15 / 22 | Normal(400) | 主按钮文字、正文 |
| `bodyM` | 14 / 20 | Normal(400) | 列表行标题、弹层正文 |
| `bodyS` | 13 / 18 | Normal(400) | 说明文字、副标题 |
| `label` | 12 / 16 | Normal(400)，选中态 Medium(500) | **气泡与胶囊文字（B.3 固定 12sp）**、数值标签 |
| `labelS` | 11 / 14 | Medium(500) | 极小标注：徽标、图例、样本数 |

> 把原先 7 档散落字号（11/12/13/14/15/16/17/18/20sp）全部收敛到这 9 档：11→`labelS`、12→`label`、13→`bodyS`、14→`bodyM`、15→`bodyL`/`titleS`（标题用 `titleS`）、16→`titleS`、17/18→`titleM`、20→`titleL`、hero 数字→`display`。

**圆角（`PoopRadius`，6 档）**

| token | 值 | 用途 |
|---|---|---|
| `xs` | 8dp | 图例色块、小徽标 |
| `sm` | 12dp | 输入框、矩阵格、内嵌小块 |
| `md` | 16dp | 可选中行、次级卡片、撤销条 |
| `lg` | 24dp | 卡片（时间线记录卡、统计卡片、我的分组） |
| `xl` | 32dp | 底部面板顶部圆角、弹层 |
| `full` | 999dp（`RoundedCornerShape(percent = 50)`） | 气泡、胶囊、按钮、组指示、快捷条、Tab 指示 |

**间距（`PoopSpace`，8 档，不含 0）**：`xs1 = 4dp`、`xs2 = 8dp`、`sm = 12dp`、`md = 16dp`、`lg = 20dp`、`xl = 24dp`、`xxl = 32dp`、`tap = 48dp`。页面左右内边距统一 `md = 16dp`；分区之间 `xl = 24dp`；卡片内边距 `md = 16dp`；胶囊内边距横向 `10dp` / 纵向 `6dp`（B.3 固定 6×10dp）。

**描边（`PoopStroke`，5 档）**

| token | 值 | 用途 |
|---|---|---|
| `hairline` | 1dp | 列表行分隔线、顶栏底线 |
| `card` | 2dp | 卡片 / 容器外描边（`outlineCard`） |
| `outline` | 1.5dp | **语义边界**：未选气泡、输入框、开关轨道、条形外框（`outlineStrong`） |
| `emphasis` | 2dp | 选中气泡 / 选中胶囊 / 高亮卡片描边（`primary`） |
| `character` | 3dp | 记录器主体贴纸轮廓、150dp 以上大图形块描边 |

> **推断，待确认 OQ-1**：B.3 原文为「卡片底色 + 0.5dp 描边」、选中态「1dp 强调描边」。本设计把未选气泡描边由 0.5dp 提到 `outline`（1.5dp）、选中描边由 1dp 提到 `emphasis`（2dp），理由是真机截图中 0.5dp/12% alpha 描边在米白底上不可辨（D5 的核心问题）。B.3 的**尺寸类**参数（Ø132dp / 280dp / 12sp / 6×10dp / 999dp / 48dp / 32dp / 52dp）**逐项保留**。若否决：回退为 0.5dp / 1dp，改用「描边色由 12% alpha 提到 `outlineStrong` 全色 + `bubbleRestFill` 与 `bg` 的明度差」维持可辨，`PoopStroke.outline` 改为 0.5dp、`emphasis` 改为 1dp 即可，其余表不变。

**浮层（`PoopElevation`，4 档）**：`e0 = 0dp`（平铺）、`e1 = 2dp`（卡片、底栏）、`e2 = 6dp`（撤销条、底部面板）、`e3 = 12dp`（弹层、按下态主按钮）。阴影色取 `shadow` token；Compose 实现用 `Modifier.shadow(elevation, shape, clip = false)`，不给每层写死 `ambientColor`。

**UI 级动效时长（`PoopMotion`，仅用于**非**附录 B.6 项；B.6 项一律取 `Motion.params(tier)`，`Motion.kt` 不改、不新增参数）**

| token | 值 | 用途 |
|---|---|---|
| `press` | 90ms | 按钮/胶囊按下 scale 0.96 |
| `tab` | 200ms | 底栏选中指示与图标切换 |
| `route` | 220ms | 页面切换淡入 + 上移 8dp |
| `sheet` | 240ms | 底部面板进出 |
| `highlight` | 1200ms | 保存后新卡片高亮（FR 已定 1.2 秒） |
| `undo` | 5000ms | 撤销浮层停留（FR-19 已定 5 秒） |
| `placeholderFloat` | 3000ms | 记录器占位「?」上下浮动周期（B.7 已定 3s / 2dp） |

> 降级：这些时长全部通过 Compose `tween` 实现，会自动跟随系统「动画时长缩放」，缩放为 0 时瞬切；记录器内的 B.6 项按 `Motion.tierFor(...)` 落到 `REDUCED`/`DEGRADED` 参数组。**不新增 `MotionParams` 字段**（备选：把新时长写进 `Motion.kt` 参数表——否决：会破坏 B.6 表与 `MotionParamsTest` 的既有逐项断言，且这些时长不需要按 tier 分档）。

### D4 组件库规格（`ui/design/Components.kt`）

所有组件均为 `@Composable`，颜色/字号只从 `LocalPoopColors` / `PoopType` 取；对外暴露语义参数（`contentDescription` / `role` / `selected`）。

**1. `AppTopBar`（变体，高 56dp + `statusBarsPadding()`）**

| 变体 | 结构 | 规格 |
|---|---|---|
| `AppTopBar.Root(title, actions)` | 左标题 + 右 0–2 个图标按钮 | 标题 `titleS`/`ink`，距左 16dp；图标按钮 48×48dp 热区、图标 24dp、`ink`；无返回箭头；底部 `hairline` 分隔（仅内容滚动时显示） |
| `AppTopBar.Sub(title, onBack, actions)` | 返回箭头 + 标题 + 可选右侧动作 | 返回箭头 = `AppIcon.BACK`，热区 48×48dp，`contentDescription = Copy.BACK`（"返回"）；标题 `titleS`/`ink`，与箭头间距 4dp，**左对齐**（不做居中，重排下更稳定） |
| `AppTopBar.Recorder(...)` | `✕` + 标题 + 时间胶囊 + 模式切换 | `✕` = `AppIcon.CLOSE`，`contentDescription = Copy.CANCEL`（"取消"，文案不变）；标题 `titleS`（B.3 固定 15sp/500）；时间胶囊 = `StickerChip.Tonal`（`AppIcon.CLOCK` 16dp + `HH:mm` `label`，热区 48dp，点击开时间选择器）；右侧文字按钮 `label` + `primaryText`（`Copy.MODE_LIST` / `Copy.MODE_VISUAL`），热区 48dp |

**2. `BottomTabBar(selected, onSelect)`（高 64dp + `navigationBarsPadding()`）**

- 容器：`surface` 底 + 顶部 `hairline`（`outlineCard`）+ `e1` 阴影；三项等宽 `weight(1f)`，热区 ≥48dp（整列可点）。
- 每项：上 24dp 图标（`AppIcon.TIMELINE` / `CHART` / `USER`）+ 下 `labelS` 文字，垂直居中间距 2dp。
- **选中态三重变化**（不单靠颜色）：① 图标外套 48×32dp 的 `rFull` `primaryContainer` 胶囊底；② 图标与文字用 `primaryText`；③ 文字 `Medium(500)`；未选中：`inkMuted` + `Normal(400)`。
- 语义：`role = Role.Tab`、`selected`、`contentDescription = 标签文案`。
- 记录器全屏 / 二级页压栈时**不渲染**（不占位）。

> 备选：Material3 `NavigationBar`。**否决**：其高度、指示器形状（固定 64dp + 64×32 指示器）无法做「胖圆角胶囊 + 字重变化」，且选中色受 `colorScheme` 约束较多；自研 60 行可控且无依赖。

**3. `AppButton` 家族**

| 组件 | 高 | 形状 | 底 / 描边 / 文字 | 状态 |
|---|---|---|---|---|
| `PrimaryButton` | 52dp | `full` | `primary` / 无 / `onPrimary` `bodyL` | 按下 `primaryPressed` + scale 0.96 + 下沉 1dp；禁用 → `surfaceAlt` 底 + `card` 描边 + `inkMuted` 文字（5.85:1 浅 / 7.72:1 深）；`e1` |
| `SecondaryButton` | 52dp | `full` | `surface` 底 + `emphasis` 描边（`outlineStrong`）/ `ink` `bodyL` | 用于「恢复」（回收站）、「保留」（错误态）、政策页「关闭」等非破坏性次要动作；**不用于「拒绝」**（拒绝按用户确认弱化为 `QuietButton`） |
| `QuietButton` | 热区 48dp（文字基线内边距 8dp） | 无底无框 | 文字 `primaryText` `bodyL` | 用于「撤销」「取消」「查看隐私政策」；禁用 → `inkMuted` |
| `IconButton` | 48×48dp | — | 图标 24dp `ink` / `inkMuted` | 必须传 `contentDescription` |

**4. `StickerChip`（贴纸气泡 / 胶囊，气泡与选项共用）**

- 形状 `full`；文字 `label`（12sp，B.3）；内边距 6×10dp（B.3）；视觉高约 30–36dp；外层 `sizeIn(minWidth = 48.dp, minHeight = 48.dp)` 提供热区（B.3 + B.9）。
- 5 态：

| 态 | 填充 | 描边 | 文字 | 附加 |
|---|---|---|---|---|
| `Rest`（未选） | `bubbleRestFill` | `outline`（1.5dp `outlineStrong`） | `ink` `label` | `e1` 轻影 |
| `Selected` | `bubbleSelectedFill`（`primary`） | `emphasis`（2dp `primary`） | `onBubbleSelected` `label` + `Medium` | `scale = Motion.params(tier).selectScale`（1.08；降级档 1.0） |
| `Pressed` | 同当前态 | 同当前态 | 同当前态 | `scale 0.96`，`press` 90ms |
| `Disabled` | `surfaceAlt` | `card`（2dp `outlineCard`） | `inkMuted` | 不可点 |
| `Blocked`（拦截） | `amberContainer` | `emphasis` `amberNotice` | `amberNotice` | 闪烁 1 次（降级档）或随气泡轻摆（完整档，由 `BubbleTrack` 驱动） |

- 语义：复用 `A11y.bubbleSemantics(fieldName, label, selected)`（`contentDescription = "字段名，选项名，已选中/未选中"`、`selected`、`Role.RadioButton`）。
- **色弱**：`Selected` 相对 `Rest` 有 4 项差异（填充、描边加粗、字重、放大），不依赖色相。

**5. `AppCard(modifier, highlighted)`**：`surface` 底、`lg` 24dp 圆角、`card` 2dp `outlineCard` 描边、`e1`、内边距 16dp；`highlighted = true` → `primaryContainer` 底 + `emphasis` `primary` 描边（用于保存后 1.2 秒高亮，含 `highlight` 动画淡出）。

**6. `SectionHeader(title, trailing?)`**：`titleM` + 可选右侧 `labelS`/`inkMuted`（如「已填 N 条」；也单独提供 `FilledCountLabel(text)`）；上边距 24dp、下边距 8dp。

**7. `ListRow(icon, title, subtitle?, trailing, onClick)`**：最小高 56dp（含 48dp 热区）；左 24dp 图标（`inkMuted`，行内首项可 `primaryText`）+ 标题 `bodyM`/`ink` + 可选副标题 `bodyS`/`inkMuted`；尾部 `AppIcon.CHEVRON`（朝右）16dp（`inkMuted`）或 `Switch`；行间 `hairline` 分隔线（左缩进 = 16 + 24 + 12 = 52dp）；分组容器为 `AppCard` 且取消行内自带圆角。

**8. `ToggleRow(label, summary?, checked, onChange)`**：`ListRow` + Material `Switch`（`checkedTrackColor = primary`、`uncheckedTrackColor = surfaceAlt`、`uncheckedBorderColor = outlineStrong`，thumb `surface`）；整行可点，热区 ≥48dp。

**9. `CheckRow(text, checked, onChange)`**：自绘 24dp 方框（未勾 = `outlineStrong` 2dp 描边空框；勾选 = `primary` 填充 + `onPrimary` 的 `CHECK` 图标 16dp）+ 文字 `bodyM`；整行可点、热区 ≥48dp、`Role.Checkbox`。

**10. `AppDialog`（`AlertDialog` 包装）**：`shape = RoundedCornerShape(32.dp)`（`xl`）、`containerColor = surface`、`tonalElevation = 0dp`、`scrimColor = scrim`；标题 `titleM`；正文 `bodyM`/`inkMuted`；确认按钮用 `PrimaryButton` 样式（`danger` 仅用于彻底删除/清空/撤回），取消用 `QuietButton`；左右外边距 24dp，最大宽 320dp。

**10b. `AppTextField`（`OutlinedTextField` 包装）**：`shape = sm`(12dp)、`focusedBorderColor = primary`、`unfocusedBorderColor = outlineStrong`、`focusedContainerColor = surfaceAlt`、`unfocusedContainerColor = surfaceAlt`、`textStyle = bodyM`/`ink`、`label` 用 `label` 档、最小高 48dp；记录器选填面板与时间选择器的输入框必须用它，不得直接用 Material 默认配色。

**11. `AppSheet`（`ModalBottomSheet` 包装）**：顶部圆角 `xl` 32dp、`containerColor = surface`、自绘 dragHandle（40×4dp `rFull`、`outlineStrong` @60%）、内容 `verticalScroll` + 底部 `navigationBarsPadding()`、最大高度 = 屏高 50%（B.5「不超过半屏」）。

**12. `UndoBar(text, actionLabel, onAction)`（Snackbar 风格浮层）**：位于底栏之上 16dp、左右 16dp、高 56dp、`md` 16dp 圆角、`surface` 底 + `emphasis` 2dp `primary` 描边 + `e2`；文本 `bodyM`/`ink` + 右侧 `QuietButton`（"撤销"）；进入 200ms 淡入上移 8dp；`liveRegion = Polite`；存活 `undo` 5 秒。

**13. `EmptyState(art, title, body?, actionLabel?, onAction?)`**：插画 160dp（`Illustrations.empty`）+ `titleL` 主文案 + `bodyS` 副文案（可选）+ `PrimaryButton`（可选）。文字全部取自既有 `Copy`（如 `HOME_EMPTY`、`STATS_EMPTY`、`TRASH_EMPTY`）。

**14. `ErrorState`**：`Illustrations.error` 160dp + `DATA_UNREADABLE_TITLE`（`titleM`）+ `DATA_UNREADABLE`（`bodyM`/`inkMuted`）+ 两个按钮（`PrimaryButton` "清空并重新开始" / `SecondaryButton` "保留"）。

**15. `LoadingState`**：三颗 `decorDot` 圆点（直径 8dp，相位差 120ms，`tween` 上下 4dp）居中；仅 BOOT 阶段且 `LaunchedEffect` 延迟 300ms 后才显示，避免闪屏；不阻断交互。

**16. 统计图形组件**

| 组件 | 规格 |
|---|---|
| `StatBar`（横向条形） | 行高 32dp；左标签 `bodyS`/`ink` 固定宽 92dp（超出省略）；中 `Track`（`surfaceAlt` 底、高 12dp、`full`）内嵌 `Fill`（`full`，宽 = `percent / 100`，最小可见宽 4dp，填充色 = 该形状 tint 或 `primary`）；**整条 Track 带 1.5dp `outlineStrong` 外框**；右文字 `label`/`ink`「N · P%」（`N` = `count`，`P` = `percent`，均取自 `Stats`） |
| `DonutRing`（环形） | 直径 132dp、环宽 18dp、段间 2dp 间隙、段色取 `series1..5`（本页只用前 N 个）；中心 `display` 数字（总数）+ `labelS` 说明；无数据时不渲染环形 |
| `HeatCell`（矩阵格） | 网格：行 = 场景（含「未记录场景」），列 = 4 档顺畅度；格高 ≥44dp（含 12dp padding 后热区 ≥48dp 由外层保证，格子本身不可点）、`sm` 12dp 圆角、填充 `heat[档]`（档由 `count` 决定：0→`heat0`、1→`heat1`、2→`heat2`、3–5→`heat3`、≥6→`heat4`）；**每格带 `outline` 1.5dp 的 `outlineStrong` 描边**（低对比档如 `heat0`/`heat1` 仍可辨边界）；格内 `labelS`/`onHeat` 显示 `count`；`smallSample` 为真时在格下加 `labelS`/`amberNotice` 文案「样本较少，仅作参考」 |

> **矩阵不上色表达「顺畅度好坏」**（备选：按 `ease` 四级做冷热）。**否决**：那等于把顺畅度做成「好/不好」的色谱，与「不得出现正常/异常判定」的合规红线冲突，且 FR-22 要求的是**样本数**展示。改为按样本数分档，并在图例写明「格子深浅 = 样本数」。

### D5 自绘图标与插画（`ui/design/Icons.kt`）

**`enum class AppIcon`（24 个）+ `@Composable fun AppIconView(icon, size = 24.dp, tint, contentDescription?)`**，内部 `Canvas` 手写 `Path`：统一 24×24 视口、2dp 圆头描边（`StrokeCap.Round`、`StrokeJoin.Round`）、以 `(0,0)`–`(24,24)` 为坐标基准。`when (icon)` 必须穷尽枚举（不写 `else`），新增枚举成员会编译失败——这就是注册表完整性检查。

| # | 枚举 | 用途 | 画法 |
|---|---|---|---|
| 1 | `TIMELINE` | 底栏 Tab1、时间线标题 | 三条 12dp 横线 + 左侧 3 个 2dp 圆点 |
| 2 | `CHART` | 底栏 Tab2、统计 | 三根圆角柱（高 8 / 14 / 20dp）+ 底线 |
| 3 | `USER` | 底栏 Tab3、我的 | 圆头 + 半圆肩 |
| 4 | `RECORD` | 「记一笔」按钮前缀 | 胖便便轮廓 + 右下角 `+` |
| 5 | `CALENDAR` | 时间线顶栏入口、日历页 | 圆角方框 + 顶部两个挂环 + 一横分隔 |
| 6 | `TRASH` | 我的→回收站 | 梯形桶身 + 上盖横线 + 两条竖纹 |
| 7 | `SETTINGS` | 我的→设置 | 8 齿齿轮（8 个短矩形绕圆心）+ 中心圆 |
| 8 | `SHARE` | 记录卡「分享」 | 三个 3dp 圆点 + 两条连线（向上） |
| 9 | `BACK` | 二级页返回 | 左箭头：横线 + 两段 45° 斜线 |
| 10 | `CLOSE` | 记录器退出、弹层关闭 | 两条对角线（4dp 内缩） |
| 11 | `CHECK` | 勾选、已完成步进、图例 | 两段折线（左下短、右上长） |
| 12 | `PLUS` | 空态、新增 | 横竖各 12dp |
| 13 | `CHEVRON` | 列表行尾部箭头（默认右） | 60° 折线；向左/向下用 `rotate`/`scaleX` 复用，不新增枚举 |
| 14 | `CLOCK` | 记录器时间胶囊、距上次 | 圆 + 时针 6dp + 分针 4dp |
| 15 | `NOTE` | 补备注、备注字段 | 圆角纸张 + 两条横线 |
| 16 | `MOOD` | 补感受、感受字段 | 圆脸 + 两点眼 + 一段上弯嘴 |
| 17 | `INFO` | 关于、提示 | 圆 + 竖线 + 点 |
| 18 | `SHIELD` | 隐私政策、卖点「仅本机」 | 盾形（上宽下尖）+ 内部 `CHECK` |
| 19 | `EXPORT` | 导出 JSON/CSV、卖点「可导出」 | 箭头向上 + 底部托盘（U 形） |
| 20 | `DOC` | 政策页、数据说明 | 圆角纸张 + 折角 + 三横线 |
| 21 | `DEVICE` | 卖点「仅本机」 | 圆角手机 + 底部一条短线 |
| 22 | `OFFLINE` | 卖点「不联网」 | 云朵轮廓 + 斜线贯穿 |
| 23 | `STAR` | 轻松道具、装饰、示例徽标 | 五角星（10 点折线，内半径 0.45 外半径） |
| 24 | `DOT3` | 更多/装饰 | 三个 2dp 圆点横排 |

**插画（`Illustrations`，Canvas 自绘，`Path` + 调色板，无位图）**

| 名称 | 尺寸 | 构图 |
|---|---|---|
| `empty`（空态） | 160×160dp | 居中便便主角（`Shape.SMOOTH` 三层卷曲 + 笑脸）+ 右上 `decorRing` 大圆 + 三个 `decorDot` 彩点 + 左下 `STAR`；整体可用 `alpha 0.9` 淡出一层 `decorRing` 作底 |
| `error`（数据无法读取） | 160×160dp | 一个打开的圆角盒子（`outlineStrong` 2dp 描边 + `surfaceAlt` 填充）+ 盒子上方 `?` + 两侧 `decorDot` + 一道裂纹折线（`amberNotice`） |
| `consent`（同意页品牌） | 200×200dp | 便便主角（`Shape.SMOOTH` + 大眼 + 张嘴笑）+ 右下 `SHIELD` 小盾（`primaryContainer` 底）+ 环绕 4 个 `decorDot` 与 1 个 `STAR`；背景 `decorRing` 同心两环（外环 200dp、内环 150dp） |

> 备选：用 XML vector drawable 代替 Canvas。**否决**：vector 需放 `res/drawable/`，其颜色无法直接取 `LocalPoopColors` 的运行时 token（深浅色要靠 `tint` 只能染单色），而这些图标需要按主题取不同语义色；Canvas 直接读 token 且零资源文件。插画同理。

### D6 记录器艺术规范（在 B.3 / B.6 参数内）

**必须逐项保留的 B.3 硬尺寸（写在 `TrackGeometry` / 常量，不新增魔法数）**

| 项 | 值 | 位置 |
|---|---|---|
| 主体直径 | 132dp | `TrackGeometry.SUBJECT_DIAMETER_DP`（已有） |
| 舞台高 | 280dp | `TrackGeometry.STAGE_HEIGHT_DP`（已有） |
| 轨道 | 长半轴 128dp / 短半轴 96dp / 错落 ±12dp | `TrackGeometry`（已有） |
| 气泡文字 / 内边距 / 圆角 | 12sp / 6×10dp / 999dp | `StickerChip`（D4） |
| 热区 | ≥48dp，相邻不重叠 | `A11y.MIN_TOUCH` + `BubbleTrack` 的 `-44f/24f` 偏移（已有） |
| 快捷条 | 高 32dp | `TrackGeometry.QUICK_BAR_HEIGHT_DP = 32f` |
| 保存键 | 高 52dp、左右 16dp | `TrackGeometry.SAVE_BUTTON_HEIGHT_DP = 52f` |
| 组指示 | 高 28dp、间距 8dp | `TrackGeometry.GROUP_INDICATOR_HEIGHT_DP = 28f` |
| 主体旋转 | ±360° 拖拽、惯性 ×0.92、600ms 回 ±8° 内、切换形状 180° 过渡 | `Motion`（不改） |

**舞台（`RecorderStage`，铺满 `weight(1f)` 的区域，非固定 280dp 内容盒）**

- 结构：`Box(Modifier.weight(1f))` 内居中放一个 280dp 高的相对定位盒（主体与气泡在其中）；`weight(1f)` 保证「保存键贴底、无底部大片空白」。
- 背景装饰（全部 Canvas，`alpha` 固定）：① 中心同心大圆 `decorRing` @ 0.55（直径 232dp / 内环 184dp）；② 12 个 `decorDot`（直径 6–14dp 交替，沿半径 148dp 圆均匀分布，角度偏移 15°）；③ 地面椭圆阴影（宽 180dp × 高 18dp，`ink` @0.06）。装饰**不响应手势、不参与语义**。
- 主体绘制顺序（`PoopCanvas`）：① 地面阴影 → ② 主体填充 `tint` → ③ 贴纸轮廓 `character` 3dp（`ink`）→ ④ 左上 35° 高光（白色 @0.30 椭圆弧，宽 = 0.34 × side）→ ⑤ 表情（墨色 = `inkFor(tint)`，见 D2）→ ⑥ 异常特征点缀 → ⑦ 顺畅度道具。

**7 形状（轮廓要更圆润：全部用 `cubicTo`，禁止直线折角；参数以 `side` 为基准，`r = side * 0.30f`）**

| `Shape` | 记忆点 | 画法要点 |
|---|---|---|
| 1 硬球粒 | 一簇小球的颗粒感 | 5 颗球（半径 0.42r）绕中心半径 0.55r 分布，球间留 2dp 暗缝（`ink` @0.28 描边），最上球略小（0.36r） |
| 2 结块 | 凹凸的香肠形 | 香肠主体（`r × 0.72` 高）+ 上沿 4 个半圆凸起（半径 0.22r），凸起与主体同色无描边 |
| 3 裂纹 | 光滑体 + 表面裂纹 | 光滑椭圆（高 0.85r）+ 3 条短裂纹折线（`ink` @0.45，长 0.9r，微弯） |
| 4 光滑 | 三层卷曲、默认形态 | 三层同心弧（自下而上递减 0.22r），弧端为圆头 |
| 5 软团 | 扁平双团 | 左右两个扁椭圆（高 0.55r）重叠 0.1r，中点略凹 |
| 6 糊状 | 宽摊 + 碎点 | 宽扁椭圆（宽 1.1r） + 6 个半径 0.07r 的边缘碎点 |
| 7 水样 | 水洼 + 飞溅滴 | 低平水洼（宽 1.2r、高 0.4r）+ 右上 3 滴飞溅（半径 0.1r，逐滴变小） |

**8 色调**：只换 `tint`（表见 D2），不换位图；主体内部不加渐变（`Brush.linearGradient` 只用「同色 × 0.85」的一层压暗，避免写实）。

**5 表情（`Expression` × 9，墨色 = `inkFor(tint)`）**

| 表情 | 眼 | 嘴 | 附加 |
|---|---|---|---|
| `LAUGH` | 上弯月牙（两段弧，眼宽 0.16r） | 大张口弧（下开口，fill `ink` @0.85） | 双颊腮红（`tint` 加深 @0.35） |
| `GRIN` | 2 个圆点眼（半径 0.055r） | 上弯弧（sweep 120°） | 无 |
| `SMILE` | 2 个圆点眼 | 上弯弧（sweep 90°，更浅） | 无 |
| `SOFT_SMILE` | 2 个圆点眼（更小 0.045r） | 短横线（0.36r） | 无 |
| `CALM` | 2 个圆点眼 | 小圆点（半径 0.03r） | 无 |
| `TENSE` | 2 个圆点眼 + 上方 2 条短斜眉（内低外高） | 平直短横（0.36r） | 右侧一滴汗（`SWEAT_DROP_SMALL` 语义） |
| `UNEASY` | 2 个圆点眼（左右不等高，错 0.03r） | 波浪折线（3 段） | 无 |
| `FROWN` | 2 个圆点眼 + 2 条皱眉（内高外低） | 下弯弧（200°→140°） | 无 |
| `EYES_SHUT` | 2 条 0.16r 横线（闭眼） | 短横线 | 双侧 2 条「用力」短竖线 |

**便后感受 5 档**：表情 = `Render.expressionFor(feeling)`（不变）；台词 = `Copy.feelingLine`，渲染为**舞台顶部小台词气泡**（`StickerChip` 样式、`label`、底 `surface`、描边 `outline`；未选感受时不渲染——B.4 口径不变）。

**顺畅度 4 档（`Effect` × 9 → 视觉）**

| `Ease` | 表情默认 | 动作 / 道具（纹理映射到 `Effect` 列表，`Render.effectsFor` 不变） |
|---|---|---|
| 轻松 | `GRIN` | `FLOAT_UP`：主体上浮 6dp（`easeMs` 360ms `EASE_OUT`） + 底部 2 条上扬弧；`ELASTIC_SCALE`：3 颗 `STAR`（`decorDot`，半径 0.06r）绕主体 1.4r 分布，`scale 1 → 1.08 → 1` |
| 顺畅 | `SOFT_SMILE` | `LIGHT_BOUNCE`：底部 1 条弧 + 一次 4dp 回弹 |
| 费力 | `FROWN` | `TENSE`：主体两侧 2 条紧绷斜线 + 顶部 2 条压力线；`SWEAT_DROP_SMALL`：右侧 2 滴（半径 0.05r，`#96C4E8` @0.85）；`SHAKE_ONCE`：左右各 2 条动线 + 位移抖动 1 次 |
| 很费力 | `EYES_SHUT` | `TENSE` + `SWEAT_DROP_LARGE`（1 滴半径 0.09r）+ `SHAKE_THREE`（抖动 3 次）+ `VIBRATE_ONCE`（系统震动，可关） |

> 道具几何全部在 Canvas 内按 `side` 计算；**动效强度与时长一律取 `RenderSpec.durations` / `Motion.params(tier)`**，`REDUCED`/`DEGRADED` 档：所有道具**静态呈现**（不位移、不缩放），保留造型以维持辨识度（备选：降级时隐藏道具——否决：会让「费力/轻松」在降级档失去视觉差异，违反「色弱不单靠颜色」的同源原则）。

**未选形状占位（引导态升级）**：虚线圆（`dash 8/8`、`outline` 1.5dp、`ink` @0.55）+ 居中「?」（`display` 档字形，`ink` @0.6）+ 圆内 3 个 `decorDot` 小点（半径 3dp，绕中心 0.7r 三角分布）+ 舞台底部文案 `Copy.PLACEHOLDER_UNSELECTED`（"点一下气泡，它会变样"，`bodyS`/`inkMuted`）；上下浮动 2dp / 3s（`bubbleFloatEnabled` 为真才动，`placeholderFloat` 周期）。静态语义：`clearAndSetSemantics {}`（装饰）。

**气泡（`BubbleTrack`）**：改用 `StickerChip`（D4 的 5 态）；轨道几何、`±12dp` 错落、`热区 48dp`、`选中放大 1.08`、`拦截轻摆 3 次 ±3dp / 降级描边闪 1 次`（`Motion.params(tier)`）**全部不变**；`fieldName` 语义不变。气泡内文字 `maxLines = 1`，字体 200% 时允许 `maxLines = 2` 且轨道纵向 `verticalScroll`。

**步进组指示（替换「● ○」文本伪图标）**：4 枚 `StickerChip` 尺寸变体（高 28dp 视觉、热区 48dp、横向 padding 8dp、间距 8dp（B.3）），内容 = 状态图标 14dp + 字段名 `label`：

| 状态 | 图标 | 填充 / 描边 / 文字 |
|---|---|---|
| 已完成 (`GroupState.SELECTED`) | `AppIcon.CHECK` 14dp | `primaryContainer` / `emphasis` `primary` / `onPrimaryContainer` |
| 当前 (`current`) | 无（或 `CHECK` 若已完成） | `primary` / `emphasis` `primary` / `onPrimary` |
| 未完成 | 无（空心由描边表达） | `surfaceAlt` / `card` `outlineCard` / `inkMuted` |
| 被拦截 (`BLOCKED`) | 无 | `amberContainer` / `emphasis` `amberNotice` / `amberNotice` |

宽度预算（360dp 基准、左右各 16dp、共 328dp）：形状 58 + 颜色 58 + 顺畅度 70 + 便后感受 82 + 3×8 间距 = 292dp ≤ 328dp，不换行；字体 200% 时改为 `horizontalScroll` 一行可滑。

**快捷条**：高 32dp（B.3）、`full`、虚线描边（`dash 6/4`、`outline` 1.5dp `outlineStrong`）、底 `surfaceAlt`、文 `label`/`ink`（文案 `projection.quickBarText` 不变）、尾部 `CHEVRON`（向下）16dp；外层 48dp 热区；`A11y.quickBarAnnouncement` 语义不变。

**保存键**：高 52dp（B.3）、`full`、左右 16dp、贴底部安全区（`navigationBarsPadding`）：可用 = `primary` + `onPrimary` + 文案 `progressText`（"拉完了"）；未满 = `surfaceAlt` + `emphasis` `outlineStrong` + `ink` + 缺项文案（`Copy.saveIncomplete`）；保存中 = `primaryPressed` + `onPrimary` + "保存中…" + 禁止连点（`enabled = !state.saving`，行为不变）。保存成功冲走 320ms `EASE_IN`（`saveFlushMs`，参数不变）。

**记录器整体结构（消除底部空白）**

```
Column(fillMaxSize, statusBarPadding) {
  AppTopBar.Recorder                      // 56dp
  GroupIndicatorRow                       // 48dp 热区（视觉 28dp）
  Text(section.title)                     // 组引导语 bodyS/inkMuted, 20dp
  Box(Modifier.weight(1f)) {              // 舞台区：吃掉全部剩余高度
     RecorderStage(280dp, 装饰铺满)        // 中心主体 132dp + 气泡
  }
  QuickBar (48dp 热区 / 视觉 32dp)
  提示区（blockingMessage / timeError，amberNotice label）
  PrimaryButton(保存键, 52dp)              // 贴底
  Spacer(16dp)
}
```

### D7 页面布局与状态清单

> 所有页面：`Column(Modifier.fillMaxSize())` 外层，内容区 `verticalScroll`（除记录器用 `weight` 布局），左右 16dp；`AppTopBar` 负责 `statusBarsPadding()`；底部操作负责 `navigationBarsPadding()`。

**1 同意页（`ConsentScreen`）**

```
┌ status bar ────────────────┐
│  [consent 插画 200dp]       │
│  便便日记  (titleL)         │
│  本应用只在本机记录…(bodyS) │
│  ┌ 三行卖点（图标 20dp + label）
│  │ DEVICE  只存在这台手机里
│  │ OFFLINE 不联网、不上传、不共享
│  │ EXPORT  随时可导出、可删除
│  ☐ 我已阅读并同意…           │  ← CheckRow，默认未勾
│  ☐ 我已年满 14 周岁          │
│  [   同意并开始   ] PrimaryButton 52dp（未双勾禁用）
│       拒绝（QuietButton）
│     查看隐私政策（QuietButton）
└ navigation bar ────────────┘
```

状态：默认（两框未勾、主按钮禁用）／双勾选（主按钮可用）／已选一项（另一框仍空、主按钮禁用）／点击拒绝后（`declined = true` 的既有分支卡片：`CONSENT_SUMMARY` + 主按钮「查看隐私政策」+ 文字按钮「同意并开始」，语义沿用旧规格，只换成新组件）／`CONSENT_SUMMARY` 文本不变。**行为不变**：D13 门控、拒绝不建库。

**2 时间线（`TimelineScreen`，Tab 根页）**

```
┌ AppTopBar.Root("时间线") · CALENDAR 图标按钮 ┐
│ [AppCard 概览卡]                            │
│   ① 今日次数  hero 数字(display) + 便便小图标│
│   ② 本周次数 / ③ 连续记录天数  两列小数字    │
│   ④ 距上次 24 小时前（label/inkMuted）        │
│   · 今天还没记（amberNotice 中性提示，非红） │
│   · 还没有足够的数据（空态时）               │
│ [日期筛选条] 2026-12-20 · 3 条  [清除 ✕]     │（仅筛选时）
│ ── 今天 ──(SectionHeader)                   │
│ ┌ RecordCard ────────────────────────────┐ │
│ │ [中性提示条 amberContainer，可折叠]      │ │（仅 BLACK_TARRY/RED/PALE）
│ │ 10:20  [形状图形 36dp]  [● 棕色] [光滑]  │ │
│ │         [顺畅] [家里]                    │ │
│ │ [😄 畅快轻松]  台词：爽～                │ │
│ │ [补感受] [补备注]   （仅缺项时）          │ │
│ │ ─────────────────────────────           │ │
│ │  [SHARE 分享]      [TRASH 删除]          │ │ ← 图标+文字，两端对齐
│ └─────────────────────────────────────────┘ │
│ [空态：插画 + 拉完记一笔，只要 3 下 + 示例卡] │（仅空态）
│              [ RECORD 记一笔 ] PrimaryButton│ ← 固定在底栏上方（不参与滚动）
└ BottomTabBar ──────────────────────────────┘
   UndoBar（有 5s 撤销时，浮在底栏之上）
```

状态清单：① 空态（`empty`，含示例卡 + 「删除示例」文字按钮）② 有记录（分组 + `RecordCard`）③ 筛选态（筛选条 + 组内仅该日）④ 高亮新卡片 1.2s（`AppCard(highlighted = true)` → 淡出）⑤ 撤销浮层 5 秒 ⑥ 中性提示条折叠/展开（保留 `noticeExpanded` 语义，展开显示 `Copy.COLOR_NOTICE` 全文，折叠显示「这个颜色建议留意…」前 8 字 + `CHEVRON`）⑦ 卡片缺项（补感受/补备注为 `StickerChip` 小尺寸 `Tonal`，点击 → `onEdit`）⑧ 示例卡（`SAMPLE_BADGE` 用 `labelS`/`amberNotice` 徽标 + `SAMPLE_HINT`）。

> `RecordCard` 操作区：`QuietButton`（图标 16dp + `labelS`），左右两端对齐（`Spacer(weight(1f))`），消除 `TextButton` 默认内边距导致的不齐；卡片点击区仍为整卡 `onEdit`，操作区点击需 `clickable` 拦截冒泡（用独立 `Row` + 各自 `clickable`，不改 `onDelete`/`onShare` 语义）。
>
> D9：时间线末尾的「回收站」文字按钮**移除**（入口保留在「我的 → 回收站」，与归档设计 D-页面清单一致）；日历入口从文字按钮改为顶栏图标按钮。

**3 记录器（`RecorderScreen`）**：见 D6 结构图。状态清单：① 未选（占位 + 全空组指示 + 保存键描边态）② 必填缺 1–2 项（缺项组指示呼吸/空心 + 保存键写明缺项）③ 必填 3/3（保存键可用态）④ 保存中（"保存中…"、禁连点）⑤ 拦截（气泡轻摆 + `blockingMessage` amber + TalkBack 播报）⑥ 时间非法（`timeError` amber 行内提示）⑦ 草稿弹层（`AppDialog`）⑧ 防重三选一（`AppDialog`，三个按钮纵向排列避免横排挤压）⑨ 选填面板（`AppSheet`，≤半屏，`verticalScroll`）⑩ 降级档（无漂浮/无放大/描边闪烁）。

**4 简洁列表模式（`ListRecorderScreen`）**：`AppTopBar.Recorder`（无时间胶囊，保留 `MODE_VISUAL` 文字按钮）+ `weight(1f)` 滚动区 + 52dp 保存键贴底；每分组 `SectionHeader` + `FlowRow` 的 `StickerChip`（未选/选中两态，热区 ≥48dp，`label` 12sp → 列表模式用 `bodyL` 15sp 以符合 B.9「单行大字号选项」）；不渲染主体与占位。

**5 统计（`StatsScreen`，Tab 根页）**：`AppTopBar.Root("统计")` → `SectionHeader("概览")` + 概览 `AppCard`（`display` 数字 + 三列小卡）→ `SectionHeader("形状分布")` + 范围 `StickerChip.Tonal`（"近 7 天"/"近 30 天"，选中态三重变化）→ `AppCard`（`FilledCountLabel` + `StatBar` 列表 + 若有数据可加 `DonutRing`）→ `SectionHeader("场景 × 顺畅度")` + `AppCard`（`FilledCountLabel` + `HeatCell` 网格 + 图例「格子深浅 = 样本数」+ `SAMPLE_TOO_SMALL` 标注）→ `SectionHeader("便后感受")` + `AppCard`（`FilledCountLabel` + `StatBar` 列表，每行前加 `MOOD` 图标）。空态：该分区显示 `EmptyState` 精简版（`STATS_EMPTY` 文案 + 小插画 96dp）。

**6 日历（`CalendarScreen`，二级页）**：`AppTopBar.Sub("日历", onBack)` → 月份行（`CHEVRON` 左 / 月标题 `titleM` / `CHEVRON` 右，两个图标按钮热区 48dp，`contentDescription` = "上个月"/"下个月"）→ 星期表头（`labelS`/`inkMuted`，一~日）→ 7 列网格（格高 **48dp**、`sm` 圆角、`hairline`/`outlineCard` 描边；选中 = `primaryContainer` 底 + `emphasis` `primary` 描边 + `onPrimaryContainer` 文字；带标记 = 日期下方 4dp `decorDot` 圆点，**颜色之外的标记符号**；非本月格 `inkMuted` @0.5）→ 底部统计行 `labelS`「本月 N 天有记录」（`marks.size` 不变）。

**7 回收站（`TrashScreen`，二级页）**：`AppTopBar.Sub("回收站", onBack)` → 空态 `EmptyState`（`TRASH_EMPTY` + `empty` 插画 96dp）→ 条目 `AppCard`：`ListRow`（左 32dp 形状缩略图形 + 标题 `yyyy-MM-dd HH:mm` `bodyM` + 副标题「形状 · 颜色 · 顺畅」`bodyS`/`inkMuted`）→ 卡片底部 `SecondaryButton` 小尺寸（恢复）+ `QuietButton`（彻底删除，`danger` 文字）→ 彻底删除出 `AppDialog` 二次确认（确认按钮 `danger`）。

**8 我的（`ProfileScreen`，Tab 根页）**：`AppTopBar.Root("我的")` → 顶部数据卡（`AppCard`：应用名 + 版本 + 「本地存储，不联网」`bodyS`/`inkMuted`）→ 分组 1「记录与回顾」：`ListRow`（统计 / 日历 / 回收站）→ 分组 2「隐私与数据」：`ListRow`（隐私政策 / 导出 JSON / 导出 CSV / 清空全部记录 / 撤回同意并清空本机数据）→ 分组 3「偏好」：`ListRow`（设置 / 记录方式 = `Copy.MODE_LIST`/`MODE_VISUAL`）→ 分组 4「桌面快捷方式」：`ListRow`（添加桌面快捷方式）→ 关于 `ListRow`。危险项（清空/撤回）文字用 `danger`。

**9 设置（`SettingsScreen`，二级页）**：`AppTopBar.Sub("设置", onBack)` → 分组「记录方式」`ToggleRow`（`SETTINGS_RECORD_MODE`）+ 右侧值 `MODE_LIST`/`MODE_VISUAL` 副标题 → 分组「动效与反馈」`ToggleRow`（减弱动态）/`ToggleRow`（轻震动）→ 分组「隐私」`ToggleRow`（匿名统计，开启走既有 `STATS_CONFIRM_*` 弹层，换成 `AppDialog`）→ 每行下方可选 `bodyS`/`inkMuted` 说明。

**10 关于（`AboutScreen`，二级页）**：`AppTopBar.Sub("关于", onBack)` → `consent` 插画缩小版 120dp（或 `empty`）→ `AppCard` 内 `DISCLAIMER` 原文（`bodyL`，逐字不改）→ `ListRow`（版本 = `ABOUT_VERSION` + 值）/ `ListRow`（联系方式 = `ABOUT_CONTACT` + `ABOUT_CONTACT_VALUE`）。

**11 隐私政策（`PolicyScreen`）**：二级进入 → `AppTopBar.Sub("隐私政策", onBack)`；从同意页进入 → **无返回箭头**，底部 `SecondaryButton`「关闭」（`Copy.CLOSE`）；正文 `POLICY_TEXT` `bodyS`/`ink`，行高 1.6（用 `bodyS` 的 `lineHeight = 18sp`）；底部联系方式 `bodyS`/`inkMuted`。

**深色适配要点**：① `windowBackground` 与 `bg` 同步（`values-night/themes.xml` 的 `#FF121212` 改为 `#FF15100C`，浅色 `#FFFFFFFF` 改为 `#FFFFF8EE`）② 卡片靠 `outlineCard` + `e1` 阴影分层，深色下阴影几乎不可见，故卡片描边在深色用 `#4A3D30`（对 `bg` 1.33，可辨）③ 气泡用 `bubbleRestFill = #2C2218` 与 `surface = #221A14` 区分，靠 `outlineStrong` 描边立边 ④ 主体 tint 换深色组，否则 `BLACK_TARRY` 在深色底上消失 ⑤ 图表热力档整体降明度、`onHeat` 换浅色 ⑥ 系统栏图标在深色主题必须转浅（`enableEdgeToEdge` 的 `SystemBarStyle` 按 dark 分发）。

### D8 导航规格

**状态模型（纯 Kotlin，可 JVM 单测）**：新建 `ui/Nav.kt`（**不得** import `android.*` / `androidx.*`），把现有 `JournalApp.kt:84-94` 的 `Screen` sealed interface **原样迁入**该文件（同包，`JournalApp.kt` 删除原定义即可，其它引用零改动），并新增：

```kotlin
enum class AppTab(val icon: AppIcon, val label: String) {
    TIMELINE(AppIcon.TIMELINE, Copy.SCREEN_TIMELINE),
    STATS(AppIcon.CHART, Copy.SCREEN_STATS),
    PROFILE(AppIcon.USER, Copy.SCREEN_PROFILE),
}

/** 栈：第 0 项恒为该 Tab 的根页；栈深 > 1 时隐藏底栏。 */
data class UiState(val tab: AppTab = AppTab.TIMELINE, val stack: List<Screen> = listOf(Screen.Timeline))

object UiRules {
    fun root(tab: AppTab): Screen
    fun selectTab(state: UiState, tab: AppTab): UiState       // = UiState(tab, listOf(root(tab)))
    fun push(state: UiState, screen: Screen): UiState          // 只在当前 Tab 栈内压栈
    fun pop(state: UiState): UiState                           // size > 1 才弹；否则原样
    fun onBack(state: UiState): BackAction                    // Pop | SwitchToTimeline | Exit
    fun afterRecorderSaved(): UiState = UiState(AppTab.TIMELINE, listOf(Screen.Timeline))
    fun start(entry: EntryKind, recordId: String?): UiState
    val showsBottomBar: Boolean get() = stack.size == 1
}
```

**规则**

| 场景 | 行为 |
|---|---|
| 冷启动已同意 | `UiState(TIMELINE, [Timeline])`；底栏显示 |
| 切 Tab | `selectTab` → 该 Tab 根页、栈深 1；**不保留**上一 Tab 的子页（不叠栈） |
| 进入二级页（日历 / 回收站 / 设置 / 关于 / 政策） | `push`；顶栏切 `AppTopBar.Sub`；**底栏隐藏**（推断，待确认 OQ-2） |
| 进入记录器 | `push(Screen.Recorder(recordId, entry))`；全屏，无顶栏无底栏（记录器自带 `AppTopBar.Recorder`） |
| 记录器保存成功 | `afterRecorderSaved()` → 时间线根页 + `highlightId` 高亮 1.2s；Tab 回到 `TIMELINE`（含 `entry=SHORTCUT`） |
| 记录器取消 / `✕` / 防重「取消」 | `pop()` 回调用页（通常为时间线）；`undo = null` 语义不变 |
| `entry=SHORTCUT` 启动 | `start` → `UiState(TIMELINE, [Timeline, Recorder(recordId, SHORTCUT)])`（栈顶时间线的原有语义在保存后成立） |
| `BackHandler` | 栈深 > 1 → `Pop`；否则 `tab != TIMELINE` → `SwitchToTimeline`（消费事件）；否则不拦截（交系统退后台） |
| 日历点选日期 | `filterDate = date`，`stack = listOf(Screen.Timeline)`（回到时间线根页，语义不变） |
| 政策页（从我的/同意页） | 从同意页进入：不压栈，走 `ConsentHost` 内 `showPolicy` 布尔（不显示返回箭头）；从「我的」进入：`push(Screen.Policy)` + 返回箭头 |

**路由动画**：`push/pop` 用 `route` 220ms（新页淡入 + 上移 8dp）；Tab 切换用 `tab` 200ms；记录器进入用 220ms 上移 24dp（更「重」的转场以提示「进入操作」）。系统动画缩放为 0 时瞬切。

**TalkBack 焦点顺序**：见 `app-shell-navigation` 的需求；实现上底栏放在 `Scaffold` 之后的最后一个节点（自然顺序末尾），记录器主体 `clearAndSetSemantics {}`。

### D9 文案清单

**附录 B.8 固定文案（逐字不动，`CopyComplianceTest.fixedCopyIsVerbatimAppendixB8` 继续断言）**：`HOME_EMPTY`、`GUIDE_*`、`PLACEHOLDER_UNSELECTED`、`SAVE_IDLE`/`SAVE_SAVING`/`SAVE_SUCCESS`、`DRAFT_*`、`DUPLICATE_*`、`COLOR_NOTICE`、`LONG_SIT_HINT`、`DISCLAIMER`、`STATS_EMPTY`、`SAMPLE_TOO_SMALL`。

**新增 11 条**（必须双写：`Copy.kt` 常量 + `STRING_RESOURCES` 条目 + `strings.xml` 同名 `<string>`；`CopyComplianceTest.stringsXmlMatchesCopyKtWordForWord` 会强制键集合一致，漏登记或多登记都会失败）

| 常量 | 资源名 | 文案 | 用途 |
|---|---|---|---|
| `SCREEN_TIMELINE` | `screen_timeline` | `时间线` | 底栏 Tab1 标签、时间线顶栏标题 |
| `BACK` | `back` | `返回` | 二级页返回箭头 `contentDescription` |
| `PREV_MONTH` | `prev_month` | `上个月` | 日历上一月图标按钮 `contentDescription` |
| `NEXT_MONTH` | `next_month` | `下个月` | 日历下一月图标按钮 `contentDescription` |
| `TIME_HOUR` | `time_hour` | `时` | 时间选择器小时框 `label`（替换误用的 `TIME_PICK`） |
| `TIME_MINUTE` | `time_minute` | `分` | 时间选择器分钟框 `label`（替换 `RecorderScreen.kt:545` 误用的 `STATS_OVERVIEW`） |
| `DELETED_ONE` | `deleted_one` | `已删除这条记录` | 撤销浮层文案（右侧配 `UNDO` "撤销"） |
| `TRASH_EMPTY` | `trash_empty` | `回收站是空的` | 回收站空态（不再借用 `STATS_EMPTY`） |
| `CONSENT_POINT_LOCAL` | `consent_point_local` | `只存在这台手机里` | 同意页卖点 1 |
| `CONSENT_POINT_OFFLINE` | `consent_point_offline` | `不联网、不上传、不共享` | 同意页卖点 2 |
| `CONSENT_POINT_EXPORT` | `consent_point_export` | `随时可导出、可删除` | 同意页卖点 3 |

> 违禁词自检：11 条对 17 词表命中 0（无「治疗/根治/确诊/诊断/血便/正常率/异常率/用药/第一…」）；均不含「正常 / 异常」判定。`smoke_static.py` 的 `strings.xml 违禁词 0 命中` 断言会自动兜底。

**既有文案误用修正（只改引用处，不改文案取值）**

| 位置 | 现状 | 改为 |
|---|---|---|
| `CalendarScreen.kt:50`、`TrashScreen.kt:42`、`ProfileScreen.kt:128`（`SettingsScreen`）、`ProfileScreen.kt:191`（`AboutScreen`）、`ConsentScreen.kt:117`（`PolicyScreen`）**5 处** | `TextButton { Text(Copy.CANCEL) }` 当返回键 | 删除该 `TextButton`，改用 `AppTopBar.Sub(onBack = ...)`（返回箭头，语义 `Copy.BACK`） |
| `StatsScreen.kt:55`、`ProfileScreen.kt:61` **2 处** | 同上 | 这两页改为 Tab 根页，直接改用 `AppTopBar.Root`（无返回箭头）——**不再有返回键** |
| `RecorderScreen.kt:545` | 分钟框 `label = { Text(Copy.STATS_OVERVIEW) }`（"概览"） | `Text(Copy.TIME_MINUTE)`（"分"）；小时框 `RecorderScreen.kt:538` 的 `TIME_PICK` 同步改为 `Copy.TIME_HOUR`（"时"） |
| `RecorderScreen.kt:101` / `ListRecorderScreen.kt:82` | `Text(Copy.CANCEL)` 当退出 | 改为 `✕` 图标按钮，`contentDescription = Copy.CANCEL`（文案不变，形态变） |
| `CalendarScreen.kt:52,54` | 文本字符 `"‹"` / `"›"` 当按钮 | `IconButton(AppIcon.CHEVRON, rotate)`，语义 `PREV_MONTH` / `NEXT_MONTH` |

**注意**：`Copy.TIME_PICK`（"自选时间"）保留，用于时间选择器弹层标题/入口文案，不得删除；`Copy.CANCEL` 保留（记录器 `✕` 语义、弹层取消按钮、防重「取消」）。`STATS_OVERVIEW`（"概览"）保留（统计页分区标题）。

### D10 无障碍与对比度落实清单

| 项 | 落实方式 | 验证 |
|---|---|---|
| 热区 ≥48dp | 所有 `IconButton` 48×48dp；`StickerChip`/`QuickBar`/组指示/日历格用 `sizeIn(minWidth = 48.dp, minHeight = 48.dp)`（`A11y.touchTarget()`） | 代码评审 + 真机 TalkBack 焦框尺寸 |
| 日历格 ≥48dp | 格高 48dp（原 40dp） | 单测断言 `CalendarGridMetrics.CELL_HEIGHT_DP == 48f`（放进 `TrackGeometry` 同级的纯 Kotlin 常量） |
| 字体 200% | 气泡 `maxLines = 2` + 轨道 `verticalScroll`；组指示 `horizontalScroll`；列表行 `title`/`subtitle` 允许换行（`maxLines = Int.MAX_VALUE`）；保存键贴底不滚动 | 真机系统字体 200% 截图 |
| 色弱 | 选中态 4 重差异（填充/描边/字重/放大）；图表每块带文字数值与描边；日历标记用圆点符号；底栏选中用胶囊底 + 字重 | 灰度截图人工确认 |
| TalkBack | 气泡语义沿用 `A11y.bubbleSemantics`；读屏顺序见 D8；主体 `clearAndSetSemantics {}`；图标必有 `contentDescription` 或装饰语义 | 真机开关 TalkBack 走一遍 |
| 减弱动态 / 低帧率 | `Motion.tierFor` 判定不变；`BubbleTrack`/`PoopCanvas` 读 `Motion.params(tier)`；UI 级时长走 `tween`（随系统缩放） | 设置里打开「减弱动态」+ `MotionParamsTest` 既有断言 |
| 对比度 | D2 自检表 37 对，单测逐对断言 | `DesignTokenTest` |

### D11 测试与验收

**新增 JVM 单测（纯 Kotlin，不 touch Android 框架）**

| 测试类 | 断言内容 |
|---|---|
| `DesignTokenTest` | ① `Palette.light`/`Palette.dark` 键集合相等且每值非空；② `Contrast` 自检表 37 对全部达到阈值；③ `Palette.inkFor` 对 8 tint × 2 主题的最优对比度均 ≥3:1；④ 字阶/圆角/间距/描边/浮层/动效时长 token 数量与取值等于本文件表格（9/6/8/5/4/7）；⑤ `CalendarGridMetrics.CELL_HEIGHT_DP >= 48f`，`TrackGeometry` 的 B.3 常量等于 design 值（132 / 280 / 128 / 96 / 12 / 32 / 52 / 28） |
| `AppIconRegistryTest` | `AppIcon.entries.size == 24`、枚举名与 D5 表一致、无重复名、每个枚举都有 `AppIcon.purpose` 非空说明（用 `when` 强制穷尽，新增枚举会编译失败） |
| `UiRulesTest`（导航规则） | `selectTab` 不叠栈（栈深恒 1）；`push`/`pop` 边界（栈深 1 时 `pop` 不越界）；`onBack` 三种结果；`afterRecorderSaved` 落到时间线根页；`start(SHORTCUT, id)` 栈为 `[Timeline, Recorder]`；`showsBottomBar` 在记录器与二级页为 false |
| `PresenterTest`（展示映射） | ① `RecordCardModel.of(record)` 的输出字段（图形 key、色点索引、胶囊列表、表情、缺项入口）与 `PoopRecord` 一一对应，未填感受 → `needsFeeling = true`；② `StatsBarModel.of(share)` 的 `fraction` 与 `percent` 严格取自 `Stats`（不重算，四舍五入不发生）；③ `HeatCellModel.of(cell)` 的档位映射（0/1/2/3–5/≥6 → 0..4）与 `smallSample` 标注一致 |
| `RecorderArtTest`（画法映射） | `RenderSpec` → 画法 key 的映射表：7 形状各有一个 `ShapeGlyph`、4 顺畅度各自的道具列表非空、9 表情各有画法、未选形状 → `PLACEHOLDER`；`REDUCED`/`DEGRADED` 档道具列表按「静态」标记 |

> 设计要点：为了让上表**能**在 JVM 单测，页面展示逻辑必须下沉为纯函数（例如 `RecordCardModel`、`StatsBarModel`、`HeatCellModel`、`ui/design/Palette.kt` 与 `Contrast.kt` 全部不 import `android.*` 与 `androidx.compose.*`）。这是本设计的可测性前提，也是与 `domain/` 保持同风格的分层。

**既有测试（必须全绿，一行不改断言）**：27 个测试类（`MotionParamsTest`、`RenderMappingTest`、`CopyComplianceTest`、`ForbiddenWordsTest`、`StatsCalculatorTest`、`TimelineGroupingTest`、`ListModeParityTest`、`RecorderStateReducerTest`、`SaveGuardTest`、`InheritanceTest`、`ExportFormatTest`、`ShareCard*Test`、`SchemaSqlTest`、`StoreSqlMappingTest`、`InMemoryJournalStoreTest`、`FallbackCodecTest`、`ConsentGateTest`、`ConsentStateMachineTest`、`ClearVsRevokeTest`、`Analytics*Test`、`Record*Test`、`ValidationTest`、`PragmaExecutionTest`、`SafExportTmpTest`）。合计 312 项断言。

**`scripts/smoke_static.py` 新增断言（保持既有 43 项不动）**

1. `ui/` 下（除 `ui/design/` 与 `ui/design/Tokens.kt` 的 `ShapePalette`）不出现 `Color(0x`；
2. `ui/` 下不出现 `painterResource(`、`Image(`、`BitmapFactory`；
3. `ui/design/` 下不出现 `import android.`（token 与对比度层保持纯 Kotlin）；
4. `app/build.gradle.kts` 的 `dependencies` 条目数等于重设计前的 6 条（快照常量）；
5. `res/` 无位图/字体（**既有断言已覆盖**，保持）；
6. 新增文案 11 条的常量名出现在 `Copy.kt` 且 `screen_timeline`/`back`/`trash_empty`/`time_minute` 等键出现在 `strings.xml`（防止漏双写）。

**真机截图回归清单（adb 设备 `344e9023`，Xiaomi 12S Pro，API 35；**不得 `pm clear`**，当前设备已同意且有 1 条记录）**

| # | 截图 | 操作要点 |
|---|---|---|
| 1 | 同意页 | 需另测（设备已同意）：临时关掉门控不可行 → 以 `adb shell am start` 冷启动 + 复核已在同意页的机型/或审阅代码 + 截图记录标注「由首启路径代码保证」 |
| 2 | 时间线（有记录） | 直接冷启动 |
| 3 | 时间线（空态） | 需空态：在时间线删掉当前记录 → 空态 + 示例卡（**不要清库**；删除可在回收站恢复） |
| 4 | 记录器 · 形状组 | 时间线「记一笔」 |
| 5 | 记录器 · 颜色组 | 选形状后自动前进 |
| 6 | 记录器 · 顺畅度组 | 继续选颜色 |
| 7 | 记录器 · 未选占位 | 重新进入记录器首帧 |
| 8 | 记录器 · 深色 | `adb shell cmd uimode night yes` 后重复 4~7 |
| 9 | 简洁列表模式 | 设置 → 记录方式 |
| 10 | 统计（有数据） | 底栏 Tab2 |
| 11 | 统计（空态） | 记录被删后的情形，或看空分区 |
| 12 | 我的 | 底栏 Tab3 |
| 13 | 设置 | 我的 → 设置 |
| 14 | 日历 | 时间线顶栏日历图标 |
| 15 | 回收站 | 我的 → 回收站 |
| 16 | 关于 | 我的 → 关于 |
| 17 | 深色 · 时间线 | `cmd uimode night yes` 后回时间线；测完 `night no` 复原 |

截图落盘到 `/tmp/lashi_redesign_*.png`，并在 `openspec/changes/redesign-poop-journal-ui/` 下以 `screenshots.md` 记录「编号 / 文件 / 设备 / 结论 / 备注」（`validate` 不校验该文件，但验收要看证据）。**不要 `pm clear`**，也不要在真机上执行「撤回同意」或「清空全部记录」。

### D12 批次与文件分工（详见 `tasks.md`）

| 批次 | 主文件 | 范围 | 任务数 |
|---|---|---|---|
| 1 | `ui/design/Tokens.kt`（新建目录 `ui/design/`） | token 层、对比度自检、文案双写、图标与插画、组件库、`MainActivity` insets、smoke 断言 | 8 |
| 2 | `ui/RecorderScreen.kt` | `PoopCanvas` 主体与表情道具、`BubbleTrack` 贴纸气泡、记录器布局与保存键、列表模式、记录器截图 | 7 |
| 3 | `ui/JournalApp.kt` | 三 Tab 壳层与栈规则、时间线、同意/政策、统计、日历/回收站、我的/设置/关于、新增单测与全量截图 | 9 |

> 每批结束都必须 `./gradlew assembleDebug` + `testDebugUnitTest` 通过；`Theme.kt` 的 `AmberNotice`/`InkStrong`/`InkSoft`/`CardSurface` 在批次 1 就改为新 token 的别名并**保留到全部批次结束**，因此每批都能编译（不会出现「批次 1 改完、旧页面引用消失」的断点）。

## Risks / Trade-offs

| 风险 | 影响 | 缓解 |
|---|---|---|
| 观感风险：7 形状 × 8 色调 × 9 表情全靠 Path 手绘，可能「不像」 | 一次返工仍在同一文件内 | `RecorderArtTest` 先把映射钉住；形状用「记忆点」描述（D6 表）而非精确坐标，实现者可迭代控制点；真机截图逐组确认 |
| 批次 1 引入大量新文件但页面尚未使用 | 中途出现「新组件没人用」的空转 | 批次 1 只新增文件 + 改 `Theme.kt`/`MainActivity.kt`/`Copy.kt`/`strings.xml`/`smoke_static.py`，不改页面调用点，编译与现有测试全绿 |
| `Theme.kt` 别名长期不清理 | 死代码 | 别名标 `@Deprecated("迁到 PoopColors", ReplaceWith(...))`，批次 3 结束时 `ui/` 下不再引用它们（由 smoke 断言 1 的 `Color(0x` 检查与代码评审兜底） |
| 二级页隐藏底栏与用户预期不符（推断 OQ-2） | 需要改回去 | `UiRules.showsBottomBar` 集中一处判断，回退只改这一行 |
| 气泡描边加粗偏离 B.3 字面（推断 OQ-1） | PRD 对照被质疑 | 两处常量集中在 `PoopStroke`，回退改 2 个值 |
| 真机截图需人工且设备上有用户数据 | 误操作清数据 | 明令不 `pm clear`、不撤回同意、不清空全部记录；空态用「删一条 → 看空态 → 回收站恢复」 |
| 12sp 气泡文字 + 字体 200% 时溢出 | 文字被截断 | 字体 200% 时 `maxLines = 2` + 轨道纵向滚动；组指示横向滚动 |
| `strings.xml` 与 `Copy.kt` 漏一项 | `CopyComplianceTest` 直接红 | 新增文案集中在批次 1 一条任务里一次改完并立刻跑单测 |

## 未解问题（推断，待确认）

- **OQ-1（推断，待确认）**：**气泡描边与选中描边宽度**。B.3 字面是「0.5dp 描边」与「1dp 强调描边」；本设计取 1.5dp（`PoopStroke.outline`）与 2dp（`emphasis`），因为真机截图中 0.5dp/12% alpha 描边与 `surface` 底色几乎同色（探路 D5）。**回退方案**：`outline = 0.5dp`、`emphasis = 1dp`，改用「描边色由 12% alpha 提到 `outlineStrong` 全色」维持可辨，其余不变。影响面：`StickerChip`、`BubbleTrack` 两处常量。
- **OQ-2（推断，待确认）**：**二级页是否隐藏底栏**。本设计取「栈深 > 1 即隐藏底栏」（返回箭头已给出明确出路，避免二级页同时存在顶栏返回与底栏两个导航语汇）。**回退方案**：`UiRules.showsBottomBar` 改为 `stack.last() !is Screen.Recorder`（仅记录器隐藏）。影响面：`JournalApp` 一处判断 + 真机截图。
- **OQ-3（推断，待确认）**：**引入 `danger` 颜色 token 并只用于「彻底删除 / 清空 / 撤回」的确认层**。原实现全站只用琥珀中性色，无破坏性色。理由：这三种操作不可恢复，需要与琥珀（已专用于健康中性提示）区分。**回退方案**：删除 `danger` token，这三处确认按钮文字改用 `ink` + `emphasis` 描边，不影响健康字段与提示条（`danger` 从未用于任何健康数据或提示条）。影响面：`Palette.dark/light` 少 1 项 + 3 处弹层。
- 非推断、已定：**时间线移除页面末尾的「回收站」文字按钮**（入口保留在「我的 → 回收站」，与归档设计的页面清单一致）；日历入口保留在时间线顶栏但改为图标按钮。若用户希望时间线仍保留回收站入口，可在顶栏加第二个图标按钮（`AppIcon.TRASH`），`AppTopBar.Root` 已支持 0–2 个动作。

## 明确不做 / 不动清单

**不做**：任何功能/字段/校验/口径变更；手动主题开关；三 Tab 之外的导航（抽屉、侧栏、FAB）；图表库；动效参数表新字段；分享竖图版式与配色；平板/折叠屏/横屏布局；下拉选择控件（B.1 反模式）；红色警示图标（`danger` 仅用于不可恢复确认层，且不出现在健康字段或提示条上）。

**不动**：`domain/` 除 `Copy.kt` 新增条目外的全部文件（`Motion.kt`、`Stats.kt`、`Recorder.kt`、`Render.kt`、`Validate.kt`、`SaveGuard.kt`、`Portable.kt`、`Analytics.kt`、`Enums.kt`、`Model.kt`、`Inheritance.kt`、`Lifecycle.kt`、`Consent.kt`、`JournalStore.kt`、`ShareCard*.kt`、`ForbiddenWords.kt`）；`data/` 全部；`AndroidManifest.xml`；`app/build.gradle.kts` 与 `gradle/libs.versions.toml`；任何既有测试的断言；`docs/PRD-便便日记-v1.0.md`；`openspec/specs/**`（主规格）；`openspec/changes/archive/**`；`.codebuddy/skills/openspec-*`；`scripts/smoke.sh` 与 `scripts/smoke_static.py` 的既有断言（只追加）。
