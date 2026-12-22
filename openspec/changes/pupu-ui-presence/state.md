# 变更状态

mode: standard
档位: M
形态: Android 原生 App（Jetpack Compose）
技术栈: Kotlin 2.x + Jetpack Compose（Material3）/ Gradle 8.13 / minSdk 26 / targetSdk 35；资源管线 Python3 + Pillow（本机 `/Users/shahao/miniconda/bin/python3`）；既有 `openspec/config.yaml` context 口径
验收方式: `:app:assembleDebug` + `:app:testDebugUnitTest` + `bash scripts/smoke.sh`（`scripts/smoke_static.py` 扩充断言 + `PupuArtMapTest` 更新 + 新增 `ShareCardStoreTest`）+ 真机 `344e9023` 12 类截图视觉对照 `docs/ip/01–05` 设计稿（结论写入 `screenshots.md`）
阶段: 实现完成，真机验收通过（含待人工确认）（2026-12-23）
场景数: 27
任务数: 19
批次数: 3
更新: 2026-12-22

## 验收结论

结论：**通过（含待人工确认）**

| 层 | 证据 | 结果 |
|---|---|---|
| 构建 | `:app:assembleDebug` 退出码 0（APK 含 10 张 `pupu_ui_*` 贴图） | 通过 |
| 逻辑 | `:app:testDebugUnitTest` 35 类 365 条全绿（`PupuArtMapTest` 含 UI 键断言、`ShareCardStoreTest` 4 条）；`bash scripts/smoke.sh` 输出 `SMOKE OK`（79 项静态断言）；`build_ui_assets.py --selfcheck` `TOTAL=101/101 OK`（后续 polish 追加 11 张图标后） | 通过 |
| 交互 | 真机 `344e9023`（`com.poopjournal.app.iptest`）：时间线空态/记录、记录器三态保存键与简洁列表、统计三空态、我的/关于、回收站空态、日历、同意页、分享预览 → 保存图片（相册 `Pictures/便便日记/便便日记-20261223-0012.png` 与预览同字节）→ 去分享（系统 ChooserActivity） | 通过 |
| 视觉 | 12 类真机截图 + 离线拼图对照 `docs/ip/01–05`，记录见 `screenshots.md`；返工 0 轮 | 通过（含待人工确认） |

待人工确认项：① 7 形状 / 8 色调全量组合仅以离线拼图 + 真机代表项验证；② Android 8/9（API 26–28）系统「另存为」流程无真机可测；③ 分享竖图未继续选择系统分享目标 App 发送。

备注：批 3 验收期间用户追加 4 点优化，另立变更 `pupu-ui-polish`（已实现并真机验证）：选填确认文案、分享直达预览（原字段弹窗移除、开关移入预览页）、11 张语义标题图标、同意页居中；本变更 ⑨ 的旧「字段弹窗」截图已被新交互取代，`screenshots.md` 已注明。