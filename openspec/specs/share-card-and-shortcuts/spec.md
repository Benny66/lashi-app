# share-card-and-shortcuts Specification

## Purpose

TBD - created by archiving change build-poop-journal-android. Update Purpose after archive.

## Requirements

### Requirement: 桌面快捷方式

应用 MUST 通过 `ShortcutManager` 声明静态快捷方式，使长按桌面图标出现「记一笔」；并 MUST 提供可固定到桌面的独立快捷方式（`requestPinShortcut`），点击后直达记录器而不经过首页。从任意快捷方式进入并保存成功后，返回栈顶层 MUST 为时间线（MUST NOT 停留在记录器）。

#### Scenario: 从快捷方式直达记录器并在保存后回到时间线

- **WHEN** 用户长按应用图标点「记一笔」（或点击已固定的独立快捷方式）并完成一次保存
- **THEN** 进入即为记录器（不出现首页），保存成功后返回栈顶层为时间线，返回键不再回到记录器

### Requirement: 本地分享竖图

分享竖图 MUST 在设备本地生成：尺寸 1080×1920 PNG，默认展示日期、形状图形、颜色、顺畅度、便后感受、场景；默认隐藏备注、自定义场景名与分钟级时刻（时刻 MUST 显示为「上午 / 下午」）。生成前 MUST 弹出字段勾选弹窗，可勾选显示备注（备注 MUST 缩略为最多 3 行）；用户取消时 MUST NOT 生成任何文件。生成结果 MUST NOT 含外链、二维码、活动信息或流量券信息，且 MUST 仅经系统分享面板交付，MUST NOT 自动发布到任何平台。

#### Scenario: 默认脱敏生成且勾选后才显示备注

- **WHEN** 一条记录含备注与自定义场景名，用户打开分享竖图弹窗
- **THEN** 直接生成时图片尺寸为 1080×1920、不含备注与自定义场景文字、时刻显示为「上午 / 下午」、无二维码与外链；勾选「显示备注」后生成的图片包含备注（最多 3 行缩略）；在弹窗点击取消时不产生任何图片文件
