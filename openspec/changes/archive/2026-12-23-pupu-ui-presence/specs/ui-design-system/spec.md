## MODIFIED Requirements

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