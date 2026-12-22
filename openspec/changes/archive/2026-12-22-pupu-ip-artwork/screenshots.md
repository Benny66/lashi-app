# 真机验收截图记录（pupu-ip-artwork）

**总体结论：通过（含待人工确认）** — 记录器、简洁列表、时间线缩略图、分享竖图、深色模式均已切到 80 张贴图叠层；与 `docs/ip/` 设计稿逐一对照一致；返工 0 轮。待人工确认项：② 7 形状中仅「光滑」在真机逐层点选，其余 6 形状为离线合成拼图（同一管线产物 + 同一锚点表）验证；③ 8 色调中真机只点选了棕色/灰白·陶土/未选色淡态，其余 6 色为离线拼图验证。

- 设备：Xiaomi 12S Pro（`344e9023`，Android 15，1220×2712，density 480）
- 测试包：`com.poopjournal.app.iptest`（`/tmp/lashi-iptest` 并行副本，applicationId 与正式包 `com.poopjournal.app` 隔离，未卸旧包）
- 截图归档：`openspec/changes/pupu-ip-artwork/screenshots/`（按显示宽度 900 等比缩小；原图在 `/tmp/lashi_ip_*.png`）
- 采集时间：2026-12-22 22:50–22:59

## ① 占位首帧

- 文件：`screenshots/01_placeholder.png`
- 设备：真机 `344e9023`（未选形状/颜色）
- 结论：通过
- 备注：未选形状时仍为虚线圆 + 问号 + 7 个形状气泡（`drawPlaceholder` 保留）；不出现淡态贴图，入口与设计一致。
- 备注（交互）：录过草稿再进记录器会出现「上次的没记完，继续？」弹窗，点「丢弃」才回到占位首帧；这是既有交互，本变更未改。

## ② 7 形状

- 文件：`screenshots/qa_shapes_x_faces.png`（离线合成，7 形状 × 4 表情）；真机：`screenshots/02_pale_smooth.png`、`screenshots/03_brown.png`（光滑）
- 设备：真机仅「光滑」逐层点选；7 形状全量对照由 `tools/ip_art/preview_compose.py` 以与 App 相同的 80 张 WebP + `anchors.json` 合成
- 结论：通过（含待人工确认）
- 对照 `docs/ip/06-记录器换装-形状变身.png`：硬球粒/结块/裂纹/光滑/软团/糊状/水样 7 个轮廓、手脚（水样除外）、表情锚点均贴合；`pupu_body_<shape>_<tone>.webp` 无五官底图，脸层单独叠加。

## ③ 8 色调

- 文件：`screenshots/qa_tones.png`（离线合成，8 色调 × 光滑 × smile）；真机：`screenshots/02_pale_smooth.png`（未选色淡态）、`screenshots/03_brown.png`（棕色）、`screenshots/18_timeline_thumbs.png`（灰白·陶土）
- 设备：真机 3 态 + 离线 8 色拼图
- 结论：通过（含待人工确认）
- 对照 `docs/ip/09-颜色与异常贴纸.png` 的 8 色：棕色/深棕/黄·黄褐/绿/黑·柏油/红·暗红/灰白·陶土/其他 色相与明度层次一致，同形状 8 张 alpha 逐字节一致（`build_assets.py --selfcheck` 校验）。
- 说明：未选色用 `pupu_body_<shape>_pale.webp` 以 alpha 0.45 淡态显示，脸层/道具/嫩芽不淡。

## ④ 4 档顺畅度服饰

- 文件：`screenshots/04_easy.png`（轻松：皇冠 TOP + GRIN + 星星动效）
- 文件：`screenshots/05_smooth.png`（顺畅：围巾 NECK + SOFT_SMILE）
- 文件：`screenshots/06_effortful.png`（费力：白头带 BAND + FROWN + 汗滴）
- 文件：`screenshots/07_very_effortful.png`（很费力：橙头带+蓝结 BAND + 双手哑铃镜像 HAND_L/HAND_R + EYES_SHUT）
- 设备：真机 `344e9023`
- 结论：通过
- 对照 `docs/ip/07-顺畅度服饰.png`：皇冠落在卷尖、围巾绕颈、头带压额头、哑铃左右手各一（右手 `flipHorizontal` 镜像），锚点贴合无错位。

## ⑤ 5 档便后感受道具

- 文件：`screenshots/08_feeling_wheel.png`（感受选项轮盘）
- 文件：`screenshots/09_feeling_relieved.png`（畅快轻松：LAUGH + 身后彩虹 BACK）
- 文件：`screenshots/10_feeling_satisfied.png`（满足正常：SMILE + 右手大拇指 HAND_R）
- 文件：`screenshots/11_feeling_neutral.png`（没什么特别：CALM + 嫩芽 TOP）
- 文件：`screenshots/12_feeling_incomplete.png`（没拉干净：UNEASY + 纸卷 HAND_L2）
- 文件：`screenshots/13_feeling_unwell.png`（腹部仍不适或疲惫：TENSE + 退热贴 BROW + 暖水袋 BELLY）
- 设备：真机 `344e9023`（在「很费力」基础上逐档切换）
- 结论：通过
- 对照 `docs/ip/08-感受道具.png`：彩虹在身后不被主体遮挡（BACK 列表先画）、大拇指在右手、嫩芽在头顶卷尖、纸卷在左手、退热贴在额、暖水袋在腹前；5 档切换即时刷新。

## ⑥ 异常标记 4 项

- 文件：`screenshots/14_options_sheet.png`（选填抽屉）、`screenshots/15_sheet_markers.png`（异常特征 4 chip）
- 文件：`screenshots/16_markers.png`（4 项全选 + 很费力 + 腹部仍不适叠加）
- 设备：真机 `344e9023`
- 结论：通过
- 对照 `docs/ip/09-颜色与异常贴纸.png`：黏液泡泡 MARK_TL、血滴 MARK_TR、未消化谷粒 MARK_BL、油滴 MARK_BR 四角贴纸位置与图案一致，多标记叠加不互相遮挡主体五官；离线 `screenshots/qa_outfits_props_markers.png` 补齐单标记对照。

## ⑦ 深色模式

- 文件：`screenshots/21_dark_timeline.png`（深色时间线：棕色/灰白缩略图可辨）；`screenshots/22_dark_recorder.png`（深色记录器：光滑 + 未选色淡态 + 嫩芽）
- 设备：真机 `adb shell cmd uimode night yes` → 截图 → `cmd uimode night no` 已还原浅色
- 结论：通过
- 备注：深色下未选色淡态（alpha 0.45 的 pale 灰色主体）对比度偏低但轮廓、五官、嫩芽清晰可辨；贴图本身不随主题反色，与 `PoopCanvas(dark=…)` 既有背景/描边逻辑兼容。

## ⑧ 简洁列表模式

- 文件：`screenshots/17_simple_list.png`
- 设备：真机 `344e9023`（右上角「简洁列表」切换）
- 结论：通过
- 备注：简洁列表不绘制角色，仅 chip 选择；已选值（光滑/棕色/很费力/腹部仍不适或疲惫）与可视化模式双向同步；右上角文案切回「可视化」。

## ⑨ 时间线缩略图（保存后）

- 文件：`screenshots/18_timeline_thumbs.png`
- 设备：真机 `344e9023`（点「拉完了」保存 22:58 记录后回时间线）
- 结论：通过
- 备注：22:58 记录缩略图为棕色光滑主体贴图（`ShapeThumb` → `rememberPupuBodySprite`），22:50 记录为灰白·陶土 pale 变体；缩略图只画主体底图、不叠脸/服饰/道具（列表 64px 瓦片语义）。

## ⑩ 分享竖图

- 文件：`screenshots/19_share_chooser.png`（分享前确认弹窗：显示备注/自定义场景名开关）、`screenshots/20_share_card.png`（生成竖图，1080×1920）
- 设备：真机 `344e9023`，分享卡经 `cache/share-card/1797951486498.png` 原样取回
- 结论：通过
- 备注：分享竖图角色与记录器一致（光滑棕色主体 + 橙头带 + 双手哑铃 + 退热贴 + 暖水袋 + 四角 4 标记），`ShareCardRenderer` 走 `loadPupuSprites` 同一套装配；版式/字段（日期、下午、形状/颜色/顺畅度/便后感受/场景）一行未改。

## 返工记录

- 无（返工轮次 0/3）。
- 批次 1/2 期间发现并修复的非真机缺陷（已在 design/tasks 备注）：① Android res 不允许 `drawable-nodpi/pupu/` 嵌套子目录 → 80 张平铺为 `drawable-nodpi/pupu_*.webp`；② `PupuSprites.kt` 中 `const val FILTER` 编译失败 → 改 `private val`。