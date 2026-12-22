# 变更状态

mode: standard
档位: M
形态: Android App（Kotlin + Jetpack Compose，单端纯本地、无账号）
技术栈: Kotlin 2.0.21 + Jetpack Compose (Material 3) / AGP 8.7.3 / Gradle 8.13 / minSdk 26 / compileSdk 35 / JDK 21 (Android Studio JBR) / 手写 SQL + SQLCipher（退化等价编码）
验收方式: ./gradlew assembleDebug + ./gradlew testDebugUnitTest + bash scripts/smoke.sh；无 AVD 时交互/视觉列待人工确认
闸门: 用户 2026-12-22 批准（「批准」），OQ-1/OQ-2/OQ-3 随批准转为已定口径
验收: 通过（含待人工确认）｜assembleDebug 0｜testDebugUnitTest 311/311（26 类）｜smoke.sh 0（43 项静态断言）｜交互/视觉待人工确认（docs/人工确认清单-便便日记.md 21 条）
更新: 2026-12-22
