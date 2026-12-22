# 变更状态

mode: standard
档位: M
形态: Android 原生 App（Jetpack Compose）
技术栈: Kotlin 2.x + Jetpack Compose（Material3）/ Gradle 8.13 / minSdk 26 / targetSdk 35；资源管线 Python3 + Pillow（本机 `/Users/shahao/miniconda/bin/python3`）；既有 `openspec/config.yaml` context 口径
验收方式: `:app:assembleDebug` + `:app:testDebugUnitTest` + `bash scripts/smoke.sh`（`scripts/smoke_static.py` 改写断言 + 新增 `PupuArtMapTest`）+ 真机 `344e9023` 10 类截图视觉对照 `docs/ip/` 设计稿（结论写入 `screenshots.md`，视觉层记「通过（含待人工确认）」）
阶段: 实现完成，真机验收通过（含待人工确认），已归档前置（2026-12-22）
场景数: 17
任务数: 20
批次数: 3
更新: 2026-12-22

## 验收结论

结论：**通过（含待人工确认）**

| 层 | 证据 | 结果 |
|---|---|---|
| 构建 | `:app:assembleDebug` 退出码 0（APK 32.8MB，含 80 个 pupu 资源） | 通过 |
| 逻辑 | `:app:testDebugUnitTest` 34 类 359 条全绿（含新增 `PupuArtMapTest` 10 条）；`scripts/smoke_static.py` 64 项断言通过；`bash scripts/smoke.sh` 输出 `SMOKE OK`；`tools/ip_art/build_assets.py --selfcheck` 输出 `TOTAL=80/80 OK`（1.8M） | 通过 |
| 交互 | 真机 `344e9023`（`com.poopjournal.app.iptest`）逐项点选：占位首帧、形状/颜色轮盘、4 档顺畅度、5 档感受、4 项异常标记选填抽屉、简洁列表切换、保存后时间线、分享确认弹窗与生成 | 通过 |
| 视觉 | 10 类真机截图 + 3 张离线合成拼图，逐张对照 `docs/ip/06–10` 设计稿，记录见 `screenshots.md`；返工 0 轮 | 通过（含待人工确认） |

待人工确认项：
1. ② 7 形状：真机逐层点选仅「光滑」，其余 6 形状由 `tools/ip_art/preview_compose.py` 以同一批 80 张 WebP + `anchors.json` 合成对照。
2. ③ 8 色调：真机点选棕色 / 灰白·陶土 / 未选色淡态，其余 6 色为离线拼图对照。
3. 分享竖图验收以 `cache/share-card/<ts>.png` 产物为准（未继续走系统分享目标 App）。