# 真机验收截图记录（pupu-ui-presence）

**总体结论：通过（含待人工确认）** — 10 张 UI 场景贴图与组件槽位（按钮前导图 / 卡片角标 / 分区圆徽 / 空态·错误态插画 / 同意页品牌插画 / 记录器保存键）在真机 `344e9023` 逐项通过；分享流程「预览 → 保存图片 / 去分享」通过（保存落系统相册并与预览文件逐字节一致）。随后 `pupu-ui-polish` 又按要求把标题圆徽升级为 11 张语义图标、把字段勾选弹窗改为直达预览，并在预览页内提供两个开关——本记录中相关条目已引用最新截图，旧截图保留在归档中。待人工确认项：① 7 形状 / 8 色调全量组合仅以离线拼图 + 真机代表项验证（`pupu-ip-artwork` 遗留）；② Android 8/9（API 26–28）系统「另存为」无真机可测；③ 分享竖图未继续走系统分享目标 App 发送。

- 设备：Xiaomi 12S Pro（`344e9023`，Android 15，1220×2712，density 480）
- 测试包：`com.poopjournal.app.iptest`（`/tmp/lashi-iptest` 并行副本，正式包 `com.poopjournal.app` 未动）
- 截图归档：`openspec/changes/pupu-ui-presence/screenshots/`（900 宽缩小版；原图 `/tmp/lashi_ui_*.png`、`/tmp/lashi_ui2_*.png`）
- 采集时间：2026-12-22 23:35–2026-12-23 00:16

## ① 时间线（空态 + 有记录）

- 文件：`screenshots/02_timeline_empty.png`、`screenshots/30_timeline_recorded.png`
- 设备：真机 `pm clear` 后同意进入空时间线；保存一条记录后复看
- 结论：通过
- 备注：概览卡右上角探头 `pupu_ui_peek`（与「本周次数/连续记录天数」留 40dp 间距不遮挡）；空态插画 `pupu_ui_write`「记下来」+ 副文案「噗噗在等你记下今天这一笔～」（主文案「拉完记一笔，只要 3 下」逐字不变）；示例卡右上角为语义图标 `example`（polish 后替换圆徽）；「记一笔」前导小铅笔；记录分组「今天」前为 `today` 抱日历图标（polish 后）。

## ② 记录器保存键三态 + 简洁列表

- 文件：`screenshots/09_recorder_missing.png`（缺项态）、`screenshots/10_recorder_ready.png`（就绪态「拉完了」）、`screenshots/28_recorder_simple_list.png`（简洁列表模式）
- 设备：真机 `344e9023`
- 结论：通过
- 备注：三态按钮均带小铅笔前导图且占位不塌陷；缺项态铅笔降透明度；简洁列表模式同样带前导图。

## ③ 统计（概览 + 空态）

- 文件：`screenshots/03_stats_empty.png`、`screenshots/04_stats_empty2.png`、`screenshots/31_stats_semantic_icons.png`（有记录时）
- 设备：真机 `344e9023`
- 结论：通过
- 备注：概览卡探头；三处空态分别为 `pupu_ui_pat` / `pupu_ui_sleep` / `pupu_ui_water` + 副文案；分区标题语义图标：概览=放大镜、形状分布=小饼图、场景×顺畅度=坐垫台灯、便后感受=爱心（polish 后）。

## ④ 我的 + 关于页

- 文件：`screenshots/05_profile.png`、`screenshots/32_profile_semantic_icons.png`、`screenshots/16_about_hero.png`
- 设备：真机 `344e9023`
- 结论：通过
- 备注：顶部品牌卡右上角 `pupu_ui_hero`；五个分组标题语义图标：记录与回顾=小本子、隐私与数据=盾牌、偏好=齿轮、桌面快捷方式=星星方块、关于=爱心牌（polish 后）；关于页顶部 `hero` 贴图，免责声明原文逐字不变。

## ⑤ 回收站空态

- 文件：`screenshots/06_trash_empty.png`
- 设备：真机 `344e9023`
- 结论：通过
- 备注：`pupu_ui_sleep` 呼呼睡 + 副文案「回收站空空的，噗噗睡得很香」；主标题「回收站是空的」不变。

## ⑥ 日历

- 文件：`screenshots/08_calendar_badge.png`（旧圆徽）、`screenshots/33_calendar_today_icon.png`（最新：月份左侧 `today` 抱日历图标）
- 设备：真机 `344e9023`
- 结论：通过
- 备注：polish 修正了首版圆徽在月份右侧的问题，现与月份文本同排居中、图标在左；日期格与热区未改。

## ⑦ 同意页品牌插画

- 文件：`screenshots/01_consent_brandart.png`（首版）、`screenshots/34_consent_centered.png`（最新：垂直居中）
- 设备：真机 `pm clear` 冷启动
- 结论：通过
- 备注：`PupuUi.BrandArt` = `hero` 贴图 + 同心两环 + 右下小盾 + 彩点星星；主按钮「同意并开始」前导小铅笔且禁用态降透明；两个勾选默认未勾选；polish 后整体垂直居中。

## ⑧ 深色模式

- 文件：`screenshots/21_dark_timeline.png`、`screenshots/22_dark_recorder.png`、`screenshots/29_dark_preview.png`、`screenshots/13_dark_timeline.png`、`screenshots/14_dark_stats.png`
- 设备：真机 `cmd uimode night yes` 截图后 `night no` 已还原
- 结论：通过
- 备注：UI 贴图与语义图标保持原色，深色背景轮廓/五官清晰；预览浮层深色下开关与按钮可读。

## ⑨ 分享入口（字段弹窗 → 直达预览）

- 文件：`screenshots/23_share_preview_direct.png`（最新：点「分享」直接进预览）
- 设备：真机 `344e9023`
- 结论：通过（方案已按用户要求由 `pupu-ui-polish` 调整：不再弹「分享竖图」字段弹窗，原「显示备注 / 显示自定义场景名」开关移入预览页）
- 备注：旧版字段弹窗截图 `/tmp/lashi_ui_12_share_dialog.png` 仅作过程记录，不再作为最终交互。

## ⑩ 分享预览页

- 文件：`screenshots/23_share_preview_direct.png`、`screenshots/24_share_preview_note_toggle.png`、`screenshots/13_share_preview.png`
- 设备：真机 `344e9023`
- 结论：通过
- 备注：全屏浮层（应用内，铺满根容器）——标题「分享预览」+ 关闭、9:16 圆角预览图、两行开关（显示备注 / 显示自定义场景名，默认关，切换即重渲染：文件 317775→322888 字节）、底部「保存图片」+「去分享」（小铅笔前导）；返回键等价关闭。

## ⑪ 保存图片 + 系统相册

- 文件：`screenshots/25_share_saved_gallery_hint.png`（提示「已保存到相册」）、`screenshots/26_share_saved_file.png`（相册文件 1080×1920 PNG）
- 设备：真机 `344e9023`；`adb shell ls "/sdcard/Pictures/便便日记/"` 输出 `便便日记-20261223-0012.png`（322888 字节 = 当次预览 PNG 同字节）
- 结论：通过
- 备注：Android 15 免权限直存 MediaStore `Pictures/便便日记/`；提示出现时按钮位置不跳动；未弹出任何权限框（Manifest 仍仅 INTERNET+VIBRATE）。

## ⑫ 去分享（系统分享面板）

- 文件：`screenshots/27_share_system_sheet.png`
- 设备：真机 `344e9023`；焦点切到 `com.android.intentresolver/.ChooserActivity`；返回键关闭面板后焦点回 `MainActivity` 且仍停留在预览页（开关状态保留）
- 结论：通过
- 备注：分享的是当前预览对应的最新 PNG（`FileProvider` URI，`image/png`）；未继续选择具体目标 App 发送（记为待人工确认）。

## 返工记录

- 实现期修复（当轮完成）：① Android res 不支持 `drawable-nodpi/` 子目录 → 全部贴图平铺 `drawable-nodpi/pupu_*.webp`；② `PupuSprites` 的 `const val FILTER` 编译错误 → 改 `private val`；③ `ShareCardPreviewDialog` 用 `Dialog` 在 MIUI 上底部裁切 → 改应用内全屏浮层（详见 `pupu-ui-polish/screenshots.md`）。真机验收返工轮次 0/3。