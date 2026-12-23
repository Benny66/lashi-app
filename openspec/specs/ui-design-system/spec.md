# ui-design-system Specification

## Purpose

TBD - created by archiving change redesign-poop-journal-ui. Update Purpose after archive.

## Requirements

### Requirement: 设计 token 单一来源与浅深双色板

应用 SHALL 以 `app/src/main/java/com/poopjournal/ui/design/` 下的 token 定义为界面颜色的唯一来源，SHALL 提供浅色与深色两套完整色板并跟随系统深浅色（`isSystemInDarkTheme()`），MUST NOT 新增手动主题开关。每个颜色 token MUST 在浅色与深色各有一个取值；除 `ui/design/` 内部的 token 定义与 `PoopCanvas`/`ShapePalette` 的色调表外，`ui/` 下 MUST NOT 出现 `Color(0x…` 字面量。

#### Scenario: 深浅色切换后全页无硬编码颜色

- **WHEN** 系统切换深色模式后重新进入应用界面
- **THEN** 所有页面底色、文字、描边、按钮、气泡、卡片均取自 token；对 `ui/`（除 `ui/design/`）检索 `Color(0x` 命中数为 0；状态栏与导航栏图标在浅色主题下为深色、深色主题下为浅色；无任何页面提供手动主题切换开关

#### Scenario: 对比度自检表全部达标

- **WHEN** 对 `ui/design/Contrast.kt` 中登记的每一对前景/背景执行 WCAG 相对对比度计算
- **THEN** 正文类（`ink` 与 `inkMuted` 在 `bg` / `surface` / `surfaceAlt` 上）均 ≥ 4.5:1；主按钮（`onPrimary` 在 `primary` 与 `primaryPressed` 上）均 ≥ 4.5:1；胶囊与气泡文字（`ink` 在 `bubbleRestFill` 上、`onPrimary` 在 `bubbleSelectedFill` 上）均 ≥ 4.5:1；语义边界描边（`outlineStrong` 对 `bg` / `surface`）≥ 3:1；自检表任一项不达标即单测失败

### Requirement: 字阶与尺寸 token

应用 SHALL 提供 9 档字阶（`display` / `titleL` / `titleM` / `titleS` / `bodyL` / `bodyM` / `bodyS` / `label` / `labelS`）、6 档圆角、8 档间距与 5 档描边 token；页面与组件 MUST NOT 直接书写 `fontSize =` 的 sp 字面量与散落 dp 字面量（附录 B.3 固定尺寸、48dp 热区下限与 `TrackGeometry` 常量除外，且这些常量 MUST 集中在 `TrackGeometry`、`A11y` 或 token 定义中）。字体 MUST 使用系统字体，MUST NOT 引入字体文件。

#### Scenario: 页面内不再出现散落字号

- **WHEN** 对 `ui/` 下除 `ui/design/`、`TrackGeometry`、`A11y` 之外的文件检索 `fontSize =` 后的数字字面量
- **THEN** 匹配数为 0，所有文字均通过字阶 token 取值；`app/src/main/res/` 下不存在 `.ttf` / `.otf` / `.woff` / `.woff2` 文件

### Requirement: 自绘图标注册表

应用 SHALL 提供代码自绘的图标注册表（`AppIcon` 枚举 + 绘制函数），MUST NOT 引入图标库依赖，MUST NOT 使用位图或矢量资源文件作为图标。每个图标 MUST 为 24×24 视口、2dp 圆头描边的代码矢量，并 MUST 以 `contentDescription` 或显式装饰语义（`clearAndSetSemantics`）向读屏暴露。资源目录 `app/src/main/res/` 下 MUST 只允许桌面图标（矢量 XML）、`drawable-nodpi/pupu_*.webp` 平铺贴图（90 张：80 张分层贴图 + 10 张 UI 场景贴图）与 fonts 为 0；位图加载 API MUST 仅出现在 `ui/art/`。

#### Scenario: 图标全部来自代码且注册表完整

- **WHEN** 执行图标注册表单测与 `scripts/smoke_static.py`
- **THEN** `AppIcon` 的每个枚举值都有对应绘制分支（`when` 穷尽、无 `else` 兜底）；`app/src/main/res/` 下除桌面图标矢量 XML 与 `drawable-nodpi/pupu_*.webp`（恰 90 张，平铺）外不存在 `.png` / `.jpg` / `.jpeg` / `.webp` / `.gif` / `.bmp` 或矢量 drawable 文件；`ui/art/` 之外不出现 `painterResource(`、`imageResource(`、`BitmapFactory` 与 `Image(` 调用；`app/build.gradle.kts` 的依赖条目数与重设计前一致

### Requirement: 共享组件库与统一弹层/空态

应用 SHALL 通过 `ui/design/Components.kt` 的共享组件呈现全部页面（顶栏、底栏、按钮家族、贴纸胶囊、卡片、分区标题、列表行、开关行、勾选行、文本输入、弹层、底部面板、撤销条、空态/错误态/加载态、统计图形块）；弹层、空态与错误态 MUST 使用同一套 token，插画部分 MUST 使用 `ui/art/PupuUi` 的噗噗 IP 贴图（空态/错误态/品牌插画/按钮前导图/卡片角标/分区圆徽），其余装饰图形仍自绘；按钮 `leading`、卡片 `mascot`、分区标题 `mascot` 槽位 MUST 为可选参数且默认不改变既有渲染；不得绕开组件直接使用 Material 组件默认配色、默认圆角与默认字阶（`AlertDialog`、`ModalBottomSheet`、`Switch`、`OutlinedTextField` 必须经 `AppDialog`、`AppSheet`、`ToggleRow`、`AppTextField` 的 token 覆盖后使用）。分享预览页为应用内全屏弹层，同样 MUST 使用该组件库与 token。

#### Scenario: 二次确认弹层与撤销条样式统一

- **WHEN** 触发「彻底删除」二次确认弹层，随后在时间线删除一条记录触发撤销条
- **THEN** 两者均使用统一的圆角、面板色与按钮层级 token（确认 = 主按钮样式，取消 = 文字按钮样式），遮罩使用 `scrim` token；撤销条以浮层出现在底部导航之上、不遮挡底栏，带 `liveRegion` 播报，5 秒后自动消失

#### Scenario: 空态与错误态插画来自 IP 贴图而非旧手绘

- **WHEN** 打开新用户时间线空态、统计空态或数据库不可读错误态
- **THEN** 空态插画为 `ui/art/PupuUi` 的 `pupu_ui_write` / `pupu_ui_pat` / `pupu_ui_sleep` / `pupu_ui_water` 贴图，错误态为纸箱插画 + `pupu_ui_peek` 探头；旧 `Illustrations.Empty` 不再出现在任何页面空态；组件仍为 `EmptyState` / `ErrorState` 的 token 版式

### Requirement: 记录器艺术规范与视觉映射

记录器 SHALL 在附录 B.3 固定尺寸（主体直径 132dp、舞台高 280dp、气泡文字 12sp / 内边距 6×10dp / 圆角 999dp、热区 ≥48dp、快捷条 32dp、保存键 52dp）与 B.6 动效参数表（`domain/Motion.kt` 不新增、不修改任何参数）不变的前提下，按 `RenderSpec` 呈现 7 形状 × 8 色调 × 4 顺畅度 × 5 表情。8 个色调 MUST 在浅色与深色各有一组 tint，且「8 tint × 2 主题取对比更高墨色 ≥ 3:1」的单测断言 MUST 保留。角色主体、表情、顺畅度服饰与便后感受道具 MUST 由 `res/drawable-nodpi/pupu_*.webp` 的分层贴图绘制（平铺于 `drawable-nodpi/`）（规范见 `pupu-ip-artwork` 规格「噗噗分层贴图资源清单与命名」「记录器按 RenderSpec 用贴图叠层绘制噗噗」）；舞台装饰、占位引导态、顺畅度动效与异常标记可按现状保留代码绘制。记录器 MUST NOT 再用 Canvas 手绘几何路径近似角色主体与五官。

#### Scenario: 未选形状时展示引导态占位

- **WHEN** 进入记录器且未选中任何形状
- **THEN** 舞台中心显示虚线轮廓占位与居中「?」，并在舞台底部显示文案「点一下气泡，它会变样」；顶部 4 枚步进胶囊全部为未完成态；保存键为描边态且文案写明缺项；画面上不存在下拉框与「Bristol」字样

#### Scenario: 8 色调在深浅两套下的面部墨色对比度达标

- **WHEN** 对 8 个 `ColorTone` 在浅色与深色两套下的 tint 分别计算两个候选墨色的对比度并取最大值
- **THEN** 16 个组合的最大对比度均 ≥ 3:1；主体外轮廓描边与舞台背景的对比度 ≥ 3:1

#### Scenario: 已选形状与颜色时主体为设计稿同款贴图

- **WHEN** 在记录器内选择「光滑」与「棕色」
- **THEN** 舞台中心主体显示 768×768 的 `pupu_body_smooth_brown.webp` 贴图与对应表情层贴图，而非 Canvas 手绘椭圆与线条

### Requirement: 无障碍与动效降级

所有可点元素热区 MUST ≥ 48dp（含日历日期格、组指示胶囊、快捷条、图标按钮与底栏 Tab）；选中态 MUST 同时具备填充变化、描边加粗与字重或放大中的至少两项，MUST NOT 只靠颜色区分；系统字体放大至 200% 时 MUST 可换行、可滚动、不截断、不重叠，且保存键与顶栏操作仍可达。系统开启「移除动态效果」或帧率降级时，记录器 MUST 落到 `Motion.params(REDUCED / DEGRADED)` 对应的静态呈现；其余页面的过渡时长 MUST 随系统动画时长缩放自动归零。

#### Scenario: 日历日期格热区不小于 48dp

- **WHEN** 打开日历页并测量任一日期格的可点区域
- **THEN** 每个日期格的可点高度 ≥ 48dp，相邻日期格热区不重叠，选中日期与带标记日期在描边、填充与标记符号上各有一项非颜色差异

#### Scenario: 系统移除动态效果后记录器无漂浮无震动

- **WHEN** 系统开启「移除动态效果」后进入记录器并依次选中形状、颜色与顺畅度
- **THEN** 气泡不漂浮、选中态不放大、拦截反馈改为描边闪烁 1 次；形状 / 颜色 / 顺畅度 / 必填进度与降级前一致，且不触发震动

### Requirement: 文案双写与中性口径

新增或修正的界面文案 MUST 在 `domain/Copy.kt` 与 `app/src/main/res/values/strings.xml` 双写并由单测断言逐字一致（`Copy.STRING_RESOURCES` 的键集合必须与 `strings.xml` 完全相等，不得有未登记条目）；新增文案 MUST 为中性描述，MUST NOT 含违禁词表任一词，MUST NOT 出现「正常 / 异常」判定命名与疗效、绝对化表述；附录 B.8 的固定文案 MUST 逐字不变。

#### Scenario: 新增文案双写一致且违禁词零命中

- **WHEN** 运行 `CopyComplianceTest` 与 `scripts/smoke_static.py`
- **THEN** `Copy.STRING_RESOURCES` 每个键的取值与 `strings.xml` 逐字一致且无多余条目；17 个违禁词在 `strings.xml` 与 `domain/Copy.kt` 的命中数均为 0，扫描器自检注入句命中数 > 0；附录 B.8 固定文案的逐字断言全部通过
