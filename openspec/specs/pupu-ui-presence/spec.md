# pupu-ui-presence Specification

## Purpose

TBD - created by archiving change pupu-ui-presence. Update Purpose after archive.

## Requirements

### Requirement: UI 场景贴图资源清单与命名

应用 SHALL 在 `app/src/main/res/drawable-nodpi/` 新增 10 张噗噗（Pupu）UI 场景贴图（平铺 `pupu_ui_<name>.webp`，768×768 px、透明底、ARGB WebP），命名 MUST 为下列清单且 MUST NOT 出现未登记文件：`pupu_ui_write`、`pupu_ui_water`、`pupu_ui_walk`、`pupu_ui_cheer`、`pupu_ui_pat`、`pupu_ui_sleep`、`pupu_ui_hero`、`pupu_ui_peek`、`pupu_ui_pencil`、`pupu_ui_badge`。连同既有 80 张分层贴图（`pupu_body_*` / `pupu_face_*` / `pupu_outfit_*` / `pupu_prop_*` / `pupu_marker_*`），`drawable-nodpi/` 下 `pupu_*.webp` 总数 MUST 恰为 90；`PupuArtMap.UI_KEYS`、`PupuSprites.RES_DRAWABLES` 与静态冒烟白名单 MUST 逐名一致。位图加载 API（`imageResource(` / `painterResource(` / `BitmapFactory` / `Image(`）MUST 仅出现在 `ui/art/`。

#### Scenario: 资源目录清单与命名完全匹配

- **WHEN** 列出 `app/src/main/res/drawable-nodpi/` 下全部 `pupu_*.webp` 并与 `PupuArtMap.allResourceKeys()`（90 个）比对
- **THEN** 文件总数等于 90，10 张 `pupu_ui_*.webp` 全部存在且文件名集合与 `UI_KEYS` 逐一相等，每张尺寸均为 768×768、透明底；`drawable-nodpi/` 下无子目录、无未登记文件

#### Scenario: 出现未登记的位图时静态冒烟失败

- **WHEN** 向 `drawable-nodpi/` 放入一张不在 90 张清单内的 `.webp` 并运行 `scripts/smoke_static.py`
- **THEN** 冒烟脚本以非 0 退出并报告文件名集合不一致（反向验证后删除该文件，冒烟恢复通过）

#### Scenario: 位图 API 越出 ui/art 时静态冒烟失败

- **WHEN** 在 `ui/` 下（`ui/art/` 之外）的 Kotlin 文件出现 `imageResource(`、`painterResource(`、`BitmapFactory` 或 `Image(`
- **THEN** 静态冒烟断言失败；仅在 `ui/art/` 内使用上述 API 时通过

### Requirement: 主按钮带 IP 前导图

`PrimaryButton` SHALL 支持可选 `leading: (@Composable () -> Unit)? = null` 槽位，在按钮文字左侧渲染调用方传入的 IP 小图（建议 22–24dp），按钮 52dp 高度、圆角、阴影与 `maxLines = 2` 文案规则 MUST 不变。以下主要 CTA MUST 传入 IP 前导图：时间线「记一笔」、记录器（可视化与简洁列表）底部保存键「拉完了」、同意页「同意并开始」、分享字段弹窗「生成预览」、分享预览页「去分享」。未传 `leading` 且未传 `icon` 的既有按钮渲染 MUST 与变更前一致；`loading` 或 `enabled = false` 时前导槽位 MUST 保留占位（不得导致按钮宽度/文字跳动），可见性可降透明度。

#### Scenario: 时间线「记一笔」显示 IP 小铅笔

- **WHEN** 打开时间线页面
- **THEN** 底部主按钮「记一笔」文字左侧显示橙色小铅笔贴图（`pupu_ui_pencil`，22–24dp），按钮高度仍为 52dp、文案「记一笔」居中可读

#### Scenario: 记录器保存键三态不塌陷

- **WHEN** 在记录器内依次处于缺项态（「拉完了 · 还差 颜色、顺畅度」）、可保存态（「拉完了」）、保存中态（「保存中…」）
- **THEN** 三种状态下按钮高度一致、前导小铅笔槽位始终占位、无文字横向跳动

#### Scenario: 未传 leading 的既有按钮外观不变

- **WHEN** 渲染未传 `leading` 与 `icon` 的 `PrimaryButton`（如保存设置/确认类按钮）
- **THEN** 按钮内仅文字居中，与变更前的组件渲染一致，既有单测全绿

### Requirement: 卡片与分区标题带 IP 角标

`AppCard` SHALL 支持可选 `mascot: (@Composable () -> Unit)? = null` 槽位，在卡片右上角（内边距 8dp）渲染 IP 角标，且 MUST NOT 拦截卡片点击（整卡点击行为不变）。`SectionHeader` SHALL 支持可选 `mascot` 槽位，在标题文字左侧渲染 20dp IP 圆徽。落点 MUST 为：时间线与统计的概览卡右上角显示 `pupu_ui_peek` 探头（右上角「本周次数 / 连续记录天数」文本 MUST 预留右侧间距避免与探头重叠）；时间线示例卡右上角与时间线日期分组标题、统计三个分区标题、我的四组分组标题显示 `pupu_ui_badge` 圆徽；我的顶部品牌卡右上角显示 `pupu_ui_hero`。未传 `mascot` 的卡片 MUST 与变更前一致。

#### Scenario: 概览卡显示探头且卡片点击仍生效

- **WHEN** 打开时间线，轻点概览卡以外的卡片区域与概览卡本身（若可点）
- **THEN** 概览卡右上角可见探头贴图，文字「本周次数」「连续记录天数」不被遮挡；卡片点击与滚动行为与变更前一致

#### Scenario: 分区标题显示圆徽

- **WHEN** 打开统计页或我的页
- **THEN** 统计的「形状分布 / 场景 × 顺畅度 / 便后感受」与我的页各分组标题左侧均显示 20dp 圆徽贴图，行高与左侧对齐不变

#### Scenario: 未传 mascot 的卡片不新增占位

- **WHEN** 渲染未传 `mascot` 的 `AppCard`（如设置分组卡）
- **THEN** 卡片尺寸、内边距与内容渲染与变更前一致，不出现空白角标位

### Requirement: 空态、错误态与品牌插画使用 IP 动作贴图

`EmptyState` SHALL 默认以 `ui/art/PupuUi` 的 `Pose(pose, size)` 渲染 IP 动作贴图（替代旧代码手绘 `Illustrations.Empty`），并 SHALL 支持 `pose: PupuUiPose = PupuUiPose.PAT` 参数。落点 MUST 为：时间线空态 `pupu_ui_write`、统计形状分布空态 `pupu_ui_pat`、统计场景矩阵空态 `pupu_ui_sleep`、统计便后感受空态 `pupu_ui_water`、回收站空态 `pupu_ui_sleep`。关于页顶部插画 MUST 使用 `pupu_ui_hero`；同意页品牌插画 MUST 使用 `pupu_ui_hero` 贴图并保留原有同心两环与右下小盾；`ErrorState` MUST 在原纸箱插画上叠加 `pupu_ui_peek` 探头。空态主标题 MUST 保留既有固定文案逐字不变（时间线「拉完记一笔，只要 3 下」、统计「还没有足够的数据」、回收站「回收站是空的」），只允许通过 `body` 追加 IP 口吻副文案（`Copy.IP_EMPTY_TIMELINE_BODY` / `Copy.IP_EMPTY_STATS_BODY` / `Copy.IP_EMPTY_TRASH_BODY`）；同意页的隐私摘要、三行卖点、双勾选与隐私政策入口 MUST 不变。

#### Scenario: 新用户时间线空态显示「记下来」动作

- **WHEN** 清空记录后进入时间线（无任何记录）
- **THEN** 空态区自上而下显示 `pupu_ui_write` 贴图、固定主标题「拉完记一笔，只要 3 下」、IP 副文案「噗噗在等你记下今天的第一笔～」、示例卡与「记一笔」主按钮

#### Scenario: 统计页三处空态使用不同动作贴图

- **WHEN** 统计页在近 7 天与近 30 天都无数据
- **THEN** 形状分布空态显示 `pupu_ui_pat`、场景 × 顺畅度空态显示 `pupu_ui_sleep`、便后感受空态显示 `pupu_ui_water`，三处主标题均为「还没有足够的数据」并附 IP 副文案

#### Scenario: 回收站空态与关于页 hero

- **WHEN** 打开回收站（无条目）与关于页
- **THEN** 回收站空态显示 `pupu_ui_sleep` 与主标题「回收站是空的」；关于页顶部插画为 `pupu_ui_hero`（非旧手绘 `Illustrations.Empty`），免责声明原文逐字不变

#### Scenario: 同意页品牌插画为 hero 贴图且行为不变

- **WHEN** 首次启动进入同意页
- **THEN** 顶部品牌插画区域显示 `pupu_ui_hero` 主角贴图并保留圆环与小盾；两个勾选框仍默认未勾选、主按钮「同意并开始」仍为禁用态且左侧带小铅笔贴图；双勾选后可点击；三行卖点与「查看隐私政策」入口文案逐字不变

#### Scenario: 错误态纸箱旁探头

- **WHEN** 数据库不可读进入 `ErrorState`
- **THEN** 纸箱与「?」插画右上叠加 `pupu_ui_peek` 探头贴图，「数据无法读取」标题与「清空并重新开始 / 保留」按钮行为不变

### Requirement: 其它页面装饰与 IP 贴图主题兼容

日历页月份切换行 SHALL 在月份文本左侧显示 `pupu_ui_badge` 圆徽，日期格布局与 ≥48dp 热区 MUST 不变。所有 `pupu_ui_*` 贴图在浅色与深色两套主题下 MUST 保持原色（不反色、不叠色罩），不得因主题切换丢失可见性；纯装饰用 `contentDescription = null`，不改变既有读屏标签与热区。

#### Scenario: 深色模式下 UI 贴图仍可辨

- **WHEN** 系统切到深色模式后打开时间线、统计与分享预览
- **THEN** 概览卡探头、分区圆徽、空态动作贴图与预览页图片均保持原色且轮廓/五官清晰可辨，无白边或看不见的暗块

#### Scenario: 日历月份行带圆徽

- **WHEN** 打开日历二级页
- **THEN** 月份文本左侧显示 20dp 圆徽，上/下月切换按钮的读屏标签「上个月」「下个月」与日期格热区不变

### Requirement: 组件扩展向后兼容

`Components.kt` 新增的 `leading` / `mascot` / `pose` 槽位 MUST 全部带默认值，既有不传参调用 MUST 保持原渲染；`Palette.kt` / `Contrast.kt` / `Metrics.kt` 仍为纯 Kotlin（无 `android.` 依赖）且 `ui/design/` 不得 `import android.`；不改动 token、间距、按钮/卡片尺寸与 `RecorderArt` 动效参数。

#### Scenario: 既有单测与设计 token 断言全绿

- **WHEN** 运行 `:app:testDebugUnitTest` 与 `bash scripts/smoke.sh`
- **THEN** 既有 34 个测试类（含 `DesignTokenTest`、`UiRulesTest`、`CopyComplianceTest`、`ForbiddenWordsTest`、`AnalyticsEventTest`）与 64+ 项静态断言全部通过，无新增依赖（`dependencies` 仍 11 条）
