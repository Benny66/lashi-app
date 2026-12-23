## 1. 待机生命感与换装演出

- [x] 1.1 新建 `app/src/main/java/com/poopjournal/ui/design/PupuLife.kt`（纯 Kotlin）：`IdleAction`、`SelectCue`、`PupuPose`、`cueOf(prev, next)` 判定、`idlePose(elapsedMs)`（呼吸 + 摇摆 + 每 7s 一次 0.9s 小动作，TILT/PEEK/STRETCH/WIGGLE 循环）、`cuePose(cue, elapsedMs)`（SHAPE 180° 旋入 + 压扁回弹 / COLOR 圆环 + 轻弹 / OUTFIT -34dp 掉落回弹 / PROP 弹出轻跳）、`poseAt(elapsedMs, cue, cueElapsedMs)`；新增 `app/src/test/java/com/poopjournal/PupuLifeTest.kt` 覆盖判定优先级、待机循环、四种演出包络与边界。
  验证：`./gradlew testDebugUnitTest --tests "*PupuLifeTest*"` 退出码 0。
- [x] 1.2 修改 `ui/PoopCanvas.kt`：把眨眼帧循环扩为单帧时钟（`withFrameNanos`），用 `rememberUpdatedState(spec)` 逐帧比较新旧 spec 触发/结束演出；把 `PupuPose` 的 `dxDp/dyDp/scaleX/scaleY/tiltDeg/spinDeg` 应用到主体（`rotate(rotationDeg + spinDeg + tiltDeg)`、`bodyCenter` 偏移、`drawCharacter` 内 `scale(scaleX, scaleY, pivot = center)` 包裹主体+眨眼、阴影固定在原中心、COLOR 演出画扩散圆环）；`still` 或占位态归零；`drawSharePoop` 保持默认无 pose。
  验证：`:app:compileDebugKotlin` 退出码 0；`PoopCanvas.kt` 不新增资源引用。
- [x] 1.3 修改 `ui/BubbleTrack.kt`：`StickerChip.onClick` 中先 `LocalHapticFeedback.current.performHapticFeedback(HapticFeedbackType.TextHandleMove)` 再 `onPick(option)`；不改点击选区与无障碍语义。
  验证：`:app:compileDebugKotlin` 退出码 0；静态断言通过。
- [x] 1.4 扩充 `scripts/smoke_static.py`：断言 `PupuLife.kt` 存在且含 `IdleAction`/`SelectCue`/`idlePose`/`cuePose`，`PoopCanvas.kt` 引用 `PupuLife` 且 `still` 归零，`BubbleTrack.kt` 使用 `HapticFeedbackType.TextHandleMove`，`pupu_*.webp` 仍 101 张、埋点仍 8 个；离线合成关键帧（待机歪头 / 伸懒腰 / 形状旋入中段 / 颜色圆环 / 服饰掉落 / 道具弹出）目检不越界、不遮挡气泡。
  验证：`python3 scripts/smoke_static.py` 退出码 0；合成帧目检通过。
- [x] 1.5 全量验证与收尾：`bash scripts/smoke.sh`；把四层证据与待人工确认项（真机动态观感：本机无 adb 设备）写入 `state.md`，勾选本文件任务，`node …/wbspec.cjs validate pupu-life` 通过。
  验证：`bash scripts/smoke.sh` 输出 `SMOKE OK`；`wbspec validate pupu-life` 输出「校验通过」。
