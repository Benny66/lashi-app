# 真机验收截图记录（pupu-ui-polish）

**总体结论：通过（含待人工确认）** — 用户 4 点优化全部在真机 `344e9023` 验证通过：① 选填面板底部按钮为「确认」；② 时间线点分享直接进入预览页（无「分享竖图」弹窗，原两个开关移入预览页、切换即时重渲染）；③ 11 张按标题语义设计的 IP 小图标分别落在时间线/统计/我的/日历/示例卡，标题不再复用统一圆徽；④ 同意页内容垂直居中（上下留白对称）。返工 0 轮（真机过程修了 3 个实现问题，见文末）。待人工确认项：Android 8/9（API 26–28）系统「另存为」流程无真机可测；小屏/大字体同意页滚动仅按代码布局保证。

- 设备：Xiaomi 12S Pro（`344e9023`，Android 15，1220×2712，density 480）
- 测试包：`com.poopjournal.app.iptest`（`/tmp/lashi-iptest` 并行副本；测试前 `pm clear` 仅清测试包）
- 截图归档：`openspec/changes/pupu-ui-polish/screenshots/`（显示宽度 900 等比缩小；原图 `/tmp/lashi_ui2_*.png`）
- 采集时间：2026-12-23 00:04–00:16

## 1. 选填面板底部按钮「确认」

- 文件：`screenshots/07_optional_confirm.png`
- 设备：真机打开记录器 → 点底部「姿势待选 · 场景待选」→ 上滑到面板底部
- 结论：通过
- 备注：底部按钮文案为「确认」（原「关闭」）；输入备注「hello_pupu」后点「确认」，面板收起、记录仍在记录器且选填保留（随后保存的记录卡片可见备注）。

## 2. 分享直接进预览页（无字段弹窗）

- 文件：`screenshots/08_preview_direct.png`（点记录卡「分享」后 2 秒抓取：直接是全屏「分享预览」浮层）
- 文件：`screenshots/09_preview_note_toggle.png`（预览页内打开「显示备注」→ 即时重渲染，卡片新增「备注」区块；`cache/share-card/` 文件 317775 → 322888 字节）
- 文件：`screenshots/10_saved_gallery.png`（点「保存图片」→ 按钮上方提示「已保存到相册」；按钮位置不跳动）
- 文件：`screenshots/10_saved_file.png`（相册文件 `Pictures/便便日记/便便日记-20261223-0012.png`，1080×1920 PNG，322888 字节，与当次预览文件同尺寸同字节）
- 文件：`screenshots/11_share_sheet.png`（点「去分享」→ 系统分享面板「分享图片」，焦点 `ChooserActivity`；返回键关闭面板后仍停留在分享预览页，开关状态保留）
- 设备：真机 `344e9023`
- 结论：通过
- 备注：预览页布局自上而下：标题「分享预览」+ 关闭 → 9:16 预览图 → 「显示备注」「显示自定义场景名」两开关（默认均关）→ 保存提示 → 「保存图片」「去分享」（带小铅笔前导）。原「分享竖图」字段弹窗已删除。

## 3. 按标题语义设计的 11 张 IP 小图标

- 文件：`screenshots/qa_icon_assets.png`（离线拼图：11 张 × 奶油/深色/白底 + 22px 实际尺寸行）
- 文件：`screenshots/02_timeline_empty_example_icon.png`（时间线空态 + 示例卡右上角 = 捧礼盒 `example`）
- 文件：`screenshots/30_timeline_recorded`（见 presence 归档 `30_timeline_recorded.png`：日期分组「今天」= 抱日历 `today`）
- 文件：`screenshots/03_stats_icons.png`、`screenshots/04_stats_icons2.png`（统计：概览=放大镜、形状分布=小饼图、场景×顺畅度=坐垫台灯、便后感受=爱心）
- 文件：`screenshots/05_profile_icons.png`（我的：记录与回顾=小本子+铅笔、隐私与数据=盾牌、偏好=齿轮、桌面快捷方式=星星方块、关于=爱心牌）
- 文件：`screenshots/06_calendar_today_icon.png`（日历月份行 = `today` 抱日历，位于月份文本左侧）
- 文件：`screenshots/16_about_hero.png`（关于页 hero 保留）
- 设备：真机 `344e9023`
- 结论：通过
- 备注：`pupu_ui_badge` 不再出现在任何标题前；22dp 下 11 张图标轮廓与手持物件均可辨（放大镜/饼图/日历/盾牌/齿轮/爱心/礼盒等）。

## 4. 同意页垂直居中

- 文件：`screenshots/01_consent_centered.png`
- 设备：真机 `pm clear com.poopjournal.app.iptest` 后冷启动进入同意页（1220×2712）
- 结论：通过
- 备注：插画上方留白与「查看隐私政策」下方留白目测对称（各约屏高 11%）；两个勾选框默认未勾选、主按钮禁用态带小铅笔前导图、三行卖点与隐私政策入口逐字不变（随后双勾选 → 「同意并开始」进入时间线，见 02）。

## 5. 深色模式（跨变更回归）

- 文件：`screenshots/13_dark_timeline.png`（概览卡探头 + 「今天」日历图标）
- 文件：`screenshots/14_dark_stats.png`（四个语义图标原色可辨）
- 文件：`screenshots/15_dark_preview.png`（深色预览浮层：两开关 + 按钮可读）
- 设备：真机 `cmd uimode night yes` → 截图 → `cmd uimode night no` 已还原浅色
- 结论：通过

## 6. 其它

- 文件：`screenshots/12_simple_list_save_button.png`（简洁列表模式保存键「拉完了 · 还差 …」带小铅笔前导，深色/浅色切换未影响）
- 文件：`screenshots/10_saved_file.png` 另见 `pupu-ui-presence/screenshots/26_share_saved_file.png`

## 返工记录（实现期问题，均当轮修复）

1. `ShareCardPreviewDialog` 初版用 `Dialog(usePlatformDefaultWidth=false)`：MIUI 上弹窗内容整体下移一个状态栏高度，底部按钮被裁切 → 改为应用内全屏浮层（铺满 `JournalApp` 根 `Box` + `systemBarsPadding`/`navigationBarsPadding`，`BackHandler` 优先关预览）。
2. 日历月份圆徽初版放在文本右侧 → 改为与月份文本同排居中的左侧 `today` 图标。
3. 静态冒烟检查中 `Copy.OPTIONAL_CONFIRM` 断言引用了尚未定义的变量顺序 → 调整后 79 项断言全过。