## Why

「记录排便」是健康打卡里门槛最低、但现有工具体验最差的一类：要么是备忘录手打，要么是带下拉框、日期滚轮与医学术语的长表单，单次记录 >30 秒，记两次就放弃。同时排便记录属于敏感个人信息，用户不愿注册账号、不愿把健康数据放到云上。

本期做一款 Android 端、纯本地、无账号的《便便日记》v1.0：用「中心可旋转主体 + 环绕悬浮气泡」的可视化记录器替代表单（必填 3 组、点 3 下即可保存），数据只在本机加密存储，零运行时权限，用户随时可导出、可清空。

## What Changes

- 新建单端 Android 应用工程（`app` 模块；Kotlin 2.0.21 + Jetpack Compose Material 3；minSdk 26、compileSdk/targetSdk 35、JDK 21）。
- 新增 7 项能力：可视化记录器、记录管理与回收站、本地统计、隐私与同意（含文案红线）、本地加密存储与数据生命周期、导出、桌面快捷方式与本地分享竖图。
- 新增本地加密数据库与 Keystore 密钥管理；`allowBackup=false`；权限仅声明 `INTERNET`（仅供匿名统计）与 `VIBRATE`。
- 新增可访问性与降级形态：简洁列表模式、减弱动态、字体 200%、帧率降级。
- 新增匿名统计开关（默认关闭、可插拔上报接口、端点未配置时不发任何请求、本地队列上限 200 条 / 7 天）。

## Capabilities

### New Capabilities

- `consent-and-privacy`: 首启隐私摘要与敏感个人信息单独同意、14 周岁年龄确认、撤回同意与数据清除、免责声明与文案红线（违禁词零命中）、匿名统计开关与本地队列
- `local-data-store`: 记录字段与取值约束、记录状态机（DRAFT/SAVED/TRASHED/PURGED）、回收站 7×24 小时、草稿单条覆盖、本地加密与备份禁用、清空全部数据与 `secure_delete`
- `visual-recorder`: 中心主体 + 环绕气泡记录器（形状/颜色/异常特征/顺畅度/便后感受/姿势/场景/时长/备注/发生时间）、保存拦截与幂等、5 分钟防重弹窗、旋转与动效降级、默认继承、草稿恢复、简洁列表模式与可访问性
- `record-timeline`: 时间线分组与空态引导、日历回看、编辑（version+1）、删除与 5 秒撤销、回收站恢复 / 彻底删除
- `local-insights`: 概览卡（今日/本周/距上次间隔/连续记录天数）、形状分布（7/30 天，最大余数法补齐 100%）、场景 × 顺畅度分布、统一统计口径与空态
- `data-export`: JSON（含 `schema_version`）与 CSV（UTF-8 BOM + 固定 12 列表头）导出，经系统文件选择器写入
- `share-card-and-shortcuts`: 桌面快捷方式（长按菜单「记一笔」+ 独立固定快捷方式）、本地生成 1080×1920 分享竖图（默认脱敏、无外链）

### Modified Capabilities

（无：本变更为新建应用，`openspec/specs/` 下暂无既有主规格）

## Impact

- 新增 Gradle 工程与 `app` 模块；`AndroidManifest.xml` 权限仅 `INTERNET`、`VIBRATE`，`android:allowBackup="false"`。
- 新增依赖：Kotlin 2.0.21、Compose BOM（Material 3）、`net.zetetic:sqlcipher-android`（或 design 中的等价退化方案）、`androidx.sqlite`、`junit`；不引入任何第三方统计 / 广告 SDK，不引入位图与外部字体资产。
- 不新增后端、账号体系、云同步与服务端接口；匿名统计只提供可插拔 `AnalyticsSink` 接口，端点未配置时不构建 HTTP 客户端。
- 影响 `openspec/specs/` 下新增 7 个能力主规格（归档时合并），并新增 `scripts/smoke.sh` 作为可重复执行的验收脚本。
- 无 AVD / 无真机环境：自动验收 = `./gradlew assembleDebug` + `./gradlew testDebugUnitTest` + `bash scripts/smoke.sh`；交互、视觉、手势、TalkBack、字体 200%、色弱、SAF、快捷方式 pin、帧率降级列为待人工确认。
