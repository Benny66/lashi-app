# pupu-ui-polish Specification

## Purpose

TBD - created by archiving change pupu-ui-polish. Update Purpose after archive.

## Requirements

### Requirement: 记录器选填面板底部按钮为「确认」

记录器（可视化与简洁列表共用）的「其他选填」底部面板（`AppSheet` + `OptionalPanel`）底部按钮文案 MUST 为「确认」（`Copy.OPTIONAL_CONFIRM`，双写 `strings.xml`），MUST NOT 再显示「关闭」；点击后 MUST 收起面板并保留已填的选填内容（与既有行为一致），MUST NOT 清空草稿或保存记录。`Copy.CLOSE` 仍可用于其它关闭入口（如预览页关闭按钮读屏标签）。

#### Scenario: 选填面板按钮显示确认且收起后保留选填

- **WHEN** 在记录器内点底部「姿势待选 · 场景待选」打开选填面板
- **THEN** 面板最底部按钮文案为「确认」（不是「关闭」）；勾选任一选填项后点「确认」，面板收起、已选项保留、记录器仍在当前步骤且未保存记录

### Requirement: 分区标题 IP 图标按语义设计

应用 SHALL 新增 11 张按标题语义设计的噗噗 IP 小图标（`res/drawable-nodpi/pupu_icon_<name>.webp`，768×768 透明底 ARGB WebP，平铺）：`today`（噗噗抱日历）、`overview`（放大镜）、`shape`（小饼图）、`scene`（小场景/坐垫）、`feeling`（爱心/笑脸）、`records`（小本子）、`privacy`（盾牌）、`prefs`（小齿轮）、`shortcut`（桌面小卡片）、`about`（爱心信息牌）、`example`（小礼盒/星星）。连同既有 80 张分层贴图与 10 张 UI 场景贴图，`drawable-nodpi/` 下 `pupu_*.webp` 总数 MUST 恰为 101；`PupuArtMap.ICON_KEYS`、`PupuSprites.RES_DRAWABLES` 与静态冒烟白名单 MUST 逐名一致。分区标题圆徽 MUST 按标题语义替换为对应图标且 MUST NOT 全部复用同一张 `pupu_ui_badge`：时间线日期分组与日历月份行用 `today`；统计 概览/形状分布/场景 × 顺畅度/便后感受 用 `overview/shape/scene/feeling`；我的 记录与回顾/隐私与数据/偏好/桌面快捷方式/关于 用 `records/privacy/prefs/shortcut/about`；示例卡右上角用 `example`。图标 MUST 保持原色（不随深浅主题反色）、纯装饰不暴露读屏语义、在 22dp 下可辨。

#### Scenario: 资源清单 101 张与三处清单一致

- **WHEN** 列出 `app/src/main/res/drawable-nodpi/pupu_*.webp` 并与 `PupuArtMap.allResourceKeys()`（101 个）比对
- **THEN** 文件总数等于 101，11 张 `pupu_icon_*.webp` 全部存在且为 768×768 透明底；`scripts/smoke_static.py`、`build_icon_assets.py --selfcheck`、`build_ui_assets.py --selfcheck` 均通过；放入一张未登记 `pupu_extra.webp` 时静态冒烟失败（验证后删除）

#### Scenario: 不同标题使用不同的 IP 图标

- **WHEN** 依次打开时间线（有记录）、统计页、我的页、日历页
- **THEN** 时间线日期分组图标为噗噗抱日历（`today`）；统计「概览 / 形状分布 / 场景 × 顺畅度 / 便后感受」四行图标两两不同；我的「记录与回顾 / 隐私与数据 / 偏好 / 桌面快捷方式 / 关于」五行图标两两不同；日历月份行与「今天」同为 `today` 图标；示例卡右上角为 `example` 图标；`pupu_ui_badge` 不再出现在任何标题前

#### Scenario: 深色模式下语义图标仍可辨

- **WHEN** 系统切到深色模式后打开统计页与我的页
- **THEN** 各分区标题前的图标保持原色，22dp 下轮廓与手持物件可辨，无白边

### Requirement: 同意页内容垂直居中

首启同意页（`ConsentScreen`）的内容在屏幕高度足够时 MUST 整体垂直居中（顶部插画以上与底部按钮以下的留白大致均分），MUST NOT 全部顶到上方；当内容高度超过视口（小屏 / 大字体）时 MUST 仍可滚动查看并点击到底部「查看隐私政策」入口，MUST NOT 裁切任何按钮。既有的插画、应用名、隐私摘要、三行卖点、两个默认未勾选的勾选框、「同意并开始」禁用逻辑、拒绝与隐私政策入口行为 MUST 不变。

#### Scenario: 常规屏上内容居中

- **WHEN** 首次安装启动进入同意页（1220×2712 真机）
- **THEN** 品牌插画上方留白与底部「查看隐私政策」下方留白目测大致对称（差值不超过屏高 5%），两勾选框仍默认未勾选、主按钮禁用态带小铅笔前导图

#### Scenario: 小屏或大字体下可滚动且不裁切

- **WHEN** 将系统字体调大或在小屏设备上打开同意页并向下滚动
- **THEN** 能滚动看到并点击「查看隐私政策」与「拒绝」，所有文案与按钮完整不裁切
