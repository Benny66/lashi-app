# 变更状态

mode: standard
档位: M
形态: Android App 界面与视觉重设计（Jetpack Compose；既有功能/数据/口径不变，只重做设计系统与页面呈现）
技术栈: Kotlin 2.0.21 + Jetpack Compose (Material 3) / AGP 8.7.3 / Gradle 8.13 / minSdk 26 / compileSdk 35 / JDK 21 (Android Studio JBR)
验收方式: ./gradlew assembleDebug + ./gradlew testDebugUnitTest + bash scripts/smoke.sh；真机 adb 截图人工确认视觉（设备可用时）+ 设计自检清单
闸门: 用户 2026-12-22 批准（「批准」），OQ-1/OQ-2/OQ-3 随批准转为已定口径
更新: 2026-12-22
