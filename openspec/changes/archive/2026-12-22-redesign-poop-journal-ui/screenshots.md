# 真机截图记录（redesign-poop-journal-ui）

- 设备：`adb -s 344e9023`（Xiaomi 12S Pro，Android 15 / API 35，1220×2712）
- 应用：`com.poopjournal.app`，debug APK（批次 2 结束时的构建：批次 1 设计系统 + 批次 2 记录器重做）
- 约定：不 `pm clear`、不撤回同意、不清空全部记录；深色用 `cmd uimode night yes/no` 切换并复原
- 批次 3 的 10 张在本文件末尾继续追加

| # | 文件 | 内容 | 设备 / 模式 | 结论 | 备注 |
|---|---|---|---|---|---|
| 01 | `/tmp/lashi_redesign_01.png` | 记录器 · 未选占位（首帧） | 344e9023 / 浅色 | 通过：虚线圆（dash 8/8）+ 居中「?」+ 圆内 3 个 `decorDot`，舞台底部「点一下气泡，它会变样」，4 枚组指示全未完成，保存键为描边态并写明「还差 形状、颜色、顺畅度」，顶栏为 ✕ 图标（语义「取消」）+ 标题 + 时间胶囊（tonal）+「简洁列表」 | 无 ● ○ 文本伪图标；保存键下方无大片空白（16dp + 导航栏 inset） |
| 02 | `/tmp/lashi_redesign_02.png` | 记录器 · 形状组（已选 硬球粒） | 344e9023 / 浅色 | 通过：选中气泡为实心橙底（`bubbleSelectedFill`）+ 2dp 描边 + Medium + 放大，未选气泡为白底 + 1.5dp `outlineStrong` 描边可辨；组指示「形状」为当前实心、「颜色」带 `CHECK`；主体 5 球簇（`ShapeGlyph.LUMPS`）带 3dp 墨色轮廓与左上高光；保存键文案随缺项更新 | 轨道 128/96/±12、热区 48dp、错落保持 |
| 03 | `/tmp/lashi_redesign_03.png` | 记录器 · 颜色组（已选 棕色） | 344e9023 / 浅色 | 通过：8 个颜色气泡按轨道排布，选中项实心橙；主体 tint 切到棕色（浅色板 `#A9683F`），面部墨色按 `inkFor(tint)` 取白系（对比 4.00:1）；组引导语「什么颜色？」 | 未选形状时占位、选后自动前进均正常 |
| 04 | `/tmp/lashi_redesign_04.png` | 记录器 · 顺畅度组 | 344e9023 / 浅色 | 通过：4 个顺畅度气泡（轻松/顺畅/费力/很费力），组指示「形状」「颜色」带 `CHECK`、「顺畅度」实心；保存键文案「还差 顺畅度」 | 顺畅度道具（汗滴/动线/星星）在未选顺畅度前不渲染，符合口径 |
| 05 | `/tmp/lashi_redesign_05.png` | 记录器 · 深色模式（形状组） | 344e9023 / 深色（`cmd uimode night yes`，测完已 `night no` 复原） | 通过：底色 `#15100C`、气泡 `bubbleRestFill` `#2C2218` + `outlineStrong` 立边可辨、选中气泡 `#FF8A4C`、主体 tint 走深色板（棕 `#C98A5E`）、状态栏与导航栏图标转浅 | 首次截图发现「左上高光」在白底填色之外溢出成游离弧线，已改为裁剪在主体轮廓内（`clipPath` + `PathOperation.Union`）并重拍 |
| 06 | `/tmp/lashi_redesign_06.png` | 简洁列表模式 | 344e9023 / 浅色 | 通过：`AppTopBar.Recorder`（无时间胶囊，右侧「可视化」）、每分区 `SectionHeader` + `StickerChip`（15sp 单行大字号，热区 ≥48dp，选中实心橙 + 2dp 描边 + Medium）、「其他选填」为 `ListRow`（56dp + CHEVRON）、52dp 保存键贴底 | 不渲染主体与占位；字段/校验/草稿/防重逻辑未改（`ListModeParityTest` 全绿） |
| 07 | `/tmp/lashi_redesign_07.png` | 时间线（有记录）· Tab 根页 | 344e9023 / 浅色 | 通过：`AppTopBar.Root("时间线")` + 日历图标按钮（无文字按钮堆，末尾「回收站」TextButton 已移除）；概览卡图形化（今日次数 `display` hero 数字 + RECORD 图标 / 本周次数 / 连续记录天数 / 距上次 `labelS`）；`RecordCard` = 形状缩略图形 36dp + 色点 + 只读胶囊（顺畅 / 未记录场景）+ 缺项小胶囊（补感受 / 补备注）+ 操作区 `QuietButton`（SHARE / TRASH 左右两端对齐）；「记一笔」`PrimaryButton` 固定在滚动区外、底栏之上；`BottomTabBar` 三项、选中态胶囊底 + 字重 + 文字色 | 旧版 4 个文字按钮与底部裸 TextButton 均不存在 |
| 08 | `/tmp/lashi_redesign_08.png` | 时间线（空态） | 344e9023 / 浅色 | 通过：概览卡「今天还没记」（`amberNotice`）+「还没有足够的数据」；`EmptyState(HOME_EMPTY)` + `Illustrations.Empty`；示例卡 `AppCard` + `SAMPLE_BADGE` 徽标 + `SAMPLE_HINT` + 「删除示例」文字按钮；示例卡不进统计（`Stats` 只吃 `SAVED`） | 空态由「删除唯一记录」触发，随后从回收站恢复原记录（原 id） |
| 09 | `/tmp/lashi_redesign_09.png` | 统计（有数据） | 344e9023 / 浅色 | 通过：`AppTopBar.Root("统计")`（无返回箭头）；概览 `AppCard`（`display` 数字）；形状分布 = 范围 `StickerChip`（近 7 天选中三重）+ `已填 1 条` + `StatBar`（光滑 · 1 · 100%）；场景 × 顺畅度 = `HeatCell` 网格（未记录场景 × 顺畅 = 1）+ `HeatLegend`「格子深浅 = 样本数」+ `SAMPLE_TOO_SMALL` 标注 | 页面无「正常率 / 异常率」字样；数值全部取自 `Stats` 返回值 |
| 10 | `/tmp/lashi_redesign_10.png` | 统计（空态） | 344e9023 / 浅色 | 通过：概览 0 / 今天还没记 / 还没有足够的数据；形状分布与场景 × 顺畅度两个分区各用缩小版 `EmptyState(STATS_EMPTY)`（插画 96dp） | 记录被删期间采集，随后恢复 |
| 11 | `/tmp/lashi_redesign_11.png` | 我的（Tab 根页） | 344e9023 / 浅色 | 通过：`AppTopBar.Root("我的")`（**无返回箭头**）；顶部数据卡（应用名 + 版本 + 「本地存储，不联网」）；4 个分组 `SectionHeader` + `AppCard` + `ListRow`（统计 / 日历 / 回收站；隐私政策 / 导出 JSON / 导出 CSV / 清空全部记录 / 撤回同意并清空本机数据；设置 / 记录方式当前值；添加桌面快捷方式）+ 关于 | 清空与撤回两项文字用 `danger` |
| 12 | `/tmp/lashi_redesign_12.png` | 设置（二级页） | 344e9023 / 浅色 | 通过：`AppTopBar.Sub`（返回箭头，语义 `Copy.BACK`）+ 底栏隐藏；记录方式 `ToggleRow`（副标题显示当前值「可视化」）、减弱动态、轻震动反馈、匿名统计三组 `ToggleRow`（开关 token 覆盖） | 匿名统计开启仍走 `STATS_CONFIRM_*` `AppDialog`（行为未改） |
| 13 | `/tmp/lashi_redesign_13.png` | 日历（二级页） | 344e9023 / 浅色 | 通过：`AppTopBar.Sub("日历")`；月份行两个 `IconButton(CHEVRON)`（语义「上个月」/「下个月」，左箭头用 rotate 复用）+ 居中 `titleM` 月份；星期表头；7 列网格格高 48dp（`CalendarGridMetrics.CELL_HEIGHT_DP`）；标记为日期下方 `decorDot` 圆点；底部「本月 1 天有记录」 | 点选日期筛选时间线并回根页（语义不变） |
| 14 | `/tmp/lashi_redesign_14.png` | 回收站（二级页，1 条） | 344e9023 / 浅色 | 通过：`AppTopBar.Sub("回收站")`；条目 `AppCard` = `ListRow`（形状缩略 32dp + `yyyy-MM-dd HH:mm` + 「形状 · 颜色 · 顺畅」）+ 底部「恢复」`SecondaryButton` 与「彻底删除」`QuietButton(danger)`；彻底删除出 `AppDialog` 二次确认（确认按钮 `danger`，见 `/tmp/purge_dialog.png`）；清空后为空态 `EmptyState(TRASH_EMPTY)` | 恢复/彻底删除行为未改；清理测试记录后空态文案为「回收站是空的」（不再借用 `STATS_EMPTY`） |
| 15 | `/tmp/lashi_redesign_15.png` | 关于（二级页） | 344e9023 / 浅色 | 通过：`AppTopBar.Sub("关于")`；缩小版插画 120dp；`DISCLAIMER` 原文逐字（`bodyL`）；`ListRow` 版本 1.0.0 / 联系方式「请通过应用商店页面反馈」 | 免责声明与旧版逐字一致 |
| 16 | `/tmp/lashi_redesign_16.png` | 深色 · 时间线 | 344e9023 / 深色（`cmd uimode night yes`，测完已 `night no` 复原） | 通过：底色 `#15100C`、卡片 `#221A14` + `outlineCard` 描边可辨、文字转浅、胶囊 `outlineStrong` 立边、主按钮 `#FF8A4C`、底栏选中胶囊 `primaryContainer` + `primaryText`、状态栏/导航栏图标转浅 | — |
| 17 | `/tmp/lashi_redesign_17.png` | 快捷方式入口 → 保存 → 时间线（高亮新卡片 + 底栏恢复） | 344e9023 / 浅色 | 通过：`am start -n com.poopjournal.app/com.poopjournal.MainActivity --es record_entry shortcut` 冷启动直接进记录器（栈 `[Timeline, Recorder]`，全屏无底栏）→ 选满必填后保存 → 回时间线根页，新卡片 `AppCard(highlighted = true)`（`primaryContainer` 底 + 2dp `primary` 描边）1.2s 后淡出，`BottomTabBar` 恢复显示 | 该记录为验证用，保存后已删除并彻底清理；设备最终仍为 1 条原始记录（14:12） |
