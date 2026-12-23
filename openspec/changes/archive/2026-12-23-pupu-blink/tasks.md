## 1. 眨眼逻辑与接入

- [x] 1.1 新建 `app/src/main/java/com/poopjournal/ui/design/PupuBlink.kt`：纯 Kotlin 眨眼节拍 `blinkAmount(elapsedMs)`（3.6s 周期、约 160ms 单次闭合、每第 3 周期连眨，返回 0..1 且可在 JVM 单测）与眼位几何（按 `PupuAnchors` 的 FACE 槽换算两只眼中心/半径到 768 画布坐标）；新增 `app/src/test/java/com/poopjournal/ui/design/PupuBlinkTest.kt` 覆盖节拍、连眨、边界与两眼坐标。
  验证：`./gradlew testDebugUnitTest --tests "*PupuBlinkTest*"` 退出码 0。
- [x] 1.2 修改 `ui/PoopCanvas.kt`：`PoopCanvas` 在 `!still` 时用 `withFrameNanos` 驱动 `blink` 状态；`drawCharacter` 增加 `blink` 参数（默认 0），在 `drawPupuCharacter` 之后、表情为可闭眼且 `blink >= 0.5` 时，对两眼椭圆 `clipPath` 内重绘 `sprites.body`（`bodyAlpha < 1` 再叠 `bg` @ `1 - bodyAlpha`），并画 `faceInk` 圆头闭眼弧线；`drawSharePoop` 传 `blink = 0`、`still = true`。
  验证：`:app:compileDebugKotlin`（随 assembleDebug）退出码 0；代码中无新资源引用、无 `Expression.LAUGH`/`EYES_SHUT` 叠加路径。
- [x] 1.3 扩充 `scripts/smoke_static.py`：断言 `PupuBlink` 存在、`PoopCanvas.kt` 引用 `PupuBlink` 与 `drawBlink`（或等价闭眼绘制）、`still`/`isStaticArt` 守卫存在、`LAUGH` 与 `EYES_SHUT` 被排除、埋点仍 8 个、无新增 `pupu_*` drawable；并跑离线合成 3 帧（睁眼 / 闭眼 / 连眨）目检眼位补丁不遮嘴型与腮红。
  验证：`python3 scripts/smoke_static.py` 退出码 0；合成帧目检通过。
- [x] 1.4 全量验证并收尾：`bash scripts/smoke.sh`（assembleDebug + testDebugUnitTest + 静态断言）；把四层证据与待人工确认项（真机视觉：本机无 adb 设备）写入 `state.md`，勾选本文件任务，`node …/wbspec.cjs validate pupu-blink` 通过。
  验证：`bash scripts/smoke.sh` 输出 `SMOKE OK`；`wbspec validate pupu-blink` 输出「校验通过」。
