# 变更状态

mode: fast
档位: S（目标文件 2 个应用源文件 + 1 测试 + 冒烟脚本；无数据结构/迁移/鉴权权限）
形态: Android 原生 App（Jetpack Compose）— 可视化记录页中心主体「噗噗」
技术栈: Kotlin 2.0.21 + Jetpack Compose（Material3）/ AGP 8.7.3 / Gradle 8.13 / minSdk 26 / targetSdk 35
验收方式: `bash scripts/smoke.sh`（`:app:assembleDebug` + `:app:testDebugUnitTest` + `scripts/smoke_static.py`）+ 离线眨眼合成帧目检；真机视觉待人工确认（本机当前无 adb 设备）
阶段: 实现与验证完成（2026-12-23）
场景数: 3
任务数: 4（4/4）
批次数: 1
更新: 2026-12-23

## 口径
- 用户明说：记录页便便的眼睛可以眨眼睛动起来，更可爱。
- 推断（低风险，随规格走）：`PupuBlink` 3.6s 周期 / 160ms 单次闭合（sin 包络）/ 每第 3 周期连眨（间隔 300ms）；按 7 种可眨眼表情在脸贴图（768）中的实测眼位外接椭圆，经 FACE 锚点换算到主体画布；闭眼帧只在眼椭圆内重绘主体贴图皮肤 + `faceInk` 圆头弧线；`LAUGH` / `EYES_SHUT` 返回空不叠加；`isStaticArt(tier)` 时 `blink = 0f`；`drawSharePoop` 传 `blink = 0f`。
- 不做：眼球左右转动；不改嘴型/腮红/服饰/道具/记录字段；不新增贴图、埋点、文案与无障碍语义；不改简洁列表页。

## 验收结论

结论：**通过（含待人工确认）**

| 层 | 证据 | 结果 |
|---|---|---|
| 构建 | `bash scripts/smoke.sh`：`:app:assembleDebug` 退出码 0（`app-debug.apk` 33.9 MB） | 通过 |
| 逻辑 | `:app:testDebugUnitTest` 36 类 372 条全绿（新增 `PupuBlinkTest` 7 条：单眨包络/静默段/每第 3 周期连眨/0..1 边界/7 表情双眼坐标/`LAUGH`+`EYES_SHUT` 排除/锚点缩放）；`scripts/smoke_static.py` 83 项通过（+4 项眨眼断言、pupu_*.webp 仍 101 张、埋点仍 8 个） | 通过 |
| 交互 | 录制页真机眨眼未执行（`adb devices` 无设备） | 待人工确认 |
| 视觉 | 离线合成 9 表情「睁眼 / 闭眼」对照图 `offline_blink_check.png`：7 种可眨眼表情闭眼弧线落在原眼位，嘴型/腮红/眉毛/汗滴保留；`LAUGH` / `EYES_SHUT` 保持原样 | 通过（离线） |

待人工确认项：① 真机录入页实测眨眼观感（节拍 3.6s / 连眨、闭眼弧线粗细与颜色、淡态 `tint == null` 补丁是否自然）；② 未在有屏幕设备上目检动态流畅度。
