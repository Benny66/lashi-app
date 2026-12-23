# 便便日记 · Lashi Diary

> 给每天的身体小事，找个可爱的去处。

一款**纯本地、无账号**的 Android 排便记录小工具。用「点气泡」代替填表格：中间一个会跟着选择变形的卡通主体，周围环绕形态气泡，点三下就记完一笔，顺手还能补一句感受。

![platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white)
![kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)
![compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202024.10.01-4285F4)
![version](https://img.shields.io/badge/version-v1.0.3%20(4)-F2681F)
![tests](https://img.shields.io/badge/unit%20tests-385%20passed-2E7D32)
![local only](https://img.shields.io/badge/data-local%20only-A9683F)

---

## 功能特性

| 模块 | 说明 |
|---|---|
| 可视化记录器 | 形状 7 档 / 颜色 8 档 / 顺畅度 4 档 / 便后感受 5 档，点选气泡后中心主体即时形变、变色、换表情；支持旋转手势与分组指示 |
| 噗噗生命感 | 待机时会呼吸、轻摆并定时眨眼，每约 7 秒做一个歪头 / 探头 / 伸懒腰 / 扭一扭的小动作；点选时分别触发形状旋入压扁回弹、颜色扩散圆环、服饰掉落回弹、道具弹出四种演出，并带轻触感反馈 |
| 顺手补填 | 姿势、场景沿用上次（默认继承）；时长、异常特征、备注（≤200 字）随时可补，不想选就不选 |
| 简洁列表模式 | 图形化记录器的可访问性降级形态，字段与校验完全一致，一键切换 |
| 时间线 | 按天分组、补备注、编辑、删除；回收站保留 7 天，可恢复或彻底删除 |
| 日历回看 | 月历视图，有记录的日期带标记，点开即可回看 |
| 本地统计 | 今日 / 本周次数、距上次间隔、连续记录天数、形状分布环图、场景 × 顺畅度交叉分布 |
| 分享竖图 | 本地生成一张竖版记录分享图，默认隐藏备注与自定义场景名，时间只显示上午 / 下午 |
| 数据导出 | 导出 JSON / CSV 到系统文件选择器（SAF），全程不需要存储权限 |
| 桌面入口 | 自适应图标（Android 13 支持单色主题图标）；长按图标或独立快捷方式直达「记一笔」 |
| 外观与可访问性 | 浅色 / 深色主题、TalkBack 语义、字体放大、色弱友好（选项均带文字）、「很费力」档轻震动反馈；减少动效档自动关闭噗噗动效 |

## 截图

<p align="center">
  <img src="docs/screenshots/recorder-shape-free.png" width="200" alt="记录页 · 形状">
  <img src="docs/screenshots/recorder-feeling.png" width="200" alt="记录页 · 便后感受">
  <img src="docs/screenshots/timeline.png" width="200" alt="时间线">
</p>
<p align="center">
  <img src="docs/screenshots/stats.png" width="200" alt="本地统计">
  <img src="docs/screenshots/calendar.png" width="200" alt="日历回看">
  <img src="docs/桌面图标真机.png" width="200" alt="真机桌面图标">
</p>
<p align="center">
  <img src="docs/screenshots/pupu-life-demo.gif" width="240" alt="噗噗待机与点选演出">
</p>
<p align="center"><sub>噗噗待机与点选演出（真机录屏）</sub></p>

## 隐私与安全

- **纯本地存储**：无账号体系、无云同步、无第三方统计或广告 SDK。
- **加密落库**：数据存于本机 SQLCipher 加密数据库；`allowBackup=false`，不参与系统云备份。
- **权限最小化**：Manifest 仅声明两条普通权限——`INTERNET`（仅当匿名统计开启且上报端点已配置时才使用，默认端点为「空」、不会发起任何请求）与 `VIBRATE`（「很费力」档轻震动）。不申请存储、定位、通知等运行时权限。
- **知情与撤回**：首次启动展示告知页并单独勾选同意，附年龄确认；随时可在「我的」里撤回同意或清空全部数据，撤回后不再处理任何记录。
- **中性提示**：异常颜色 / 特征只给中性提醒与「如有持续不适建议咨询医生」，不做任何诊断、疗效或用药建议。
- **匿名统计默认关闭**：仅用户显式开启且构建时注入端点后才上报事件白名单，不包含任何健康字段值。

## 技术栈

| 类别 | 选型 |
|---|---|
| 语言 | Kotlin 2.0.21（JVM 目标 21） |
| UI | Jetpack Compose（BOM `2024.10.01`）+ Material 3，自绘 Canvas 主体 |
| 数据库 | AndroidX SQLite + SQLCipher for Android 4.6.1 |
| 构建 | Android Gradle Plugin 8.7.3，Gradle Wrapper |
| SDK | compileSdk / targetSdk 35，minSdk 26（Android 8.0） |
| 测试 | JUnit 4（385 条单测，37 个测试类）+ Python 静态断言（87 项） |

## 架构与目录

单模块、三包分层：`domain`（纯 Kotlin 规则与模型，可脱离 Android 单测）→ `data`（存储 / 加密 / 导出 / 分享图 / 同意门）→ `ui`（Compose 界面与设计令牌）。

```
lashi-app/
├── app/src/main/java/com/poopjournal/
│   ├── MainActivity.kt              # 入口 Activity
│   ├── domain/                      # 模型、校验、保存守卫、统计、分享卡版式、合规词、匿名统计
│   ├── data/                        # SQLCipher 存储、Schema、Codec、SAF 导出、分享图渲染、同意门
│   └── ui/                          # Compose 界面：记录器、时间线、日历、统计、我的、回收站…
│       ├── art/                     # 噗噗 IP 贴图加载/叠层绘制（PupuSprites）、UI 场景贴图（PupuUi）、分享预览图（SharePreview）——唯一允许调用位图 API 的地方
│       ├── SharePreviewDialog.kt    # 分享预览页（预览图 + 保存图片 + 去分享）
│       ├── design/                  # 色板、字阶、圆角、描边、图标、PupuArtMap（贴图键/锚点/PupuUiPose）、PupuBlink / PupuLife（眨眼与待机/演出动效）、PoopCanvas
├── app/src/main/res/                # 字符串、主题、快捷方式、备份规则、自适应图标矢量、噗噗贴图 drawable-nodpi/pupu_*.webp（101 张 = 80 分层 + 10 UI 场景 + 11 语义图标）
├── app/src/test/java/com/poopjournal/   # 37 个测试类，385 条单测
├── scripts/
│   ├── smoke.sh                     # 一条命令：构建 + 单测 + 静态断言
│   ├── smoke_static.py              # 87 项静态断言（Manifest、图标、贴图清单、合规、动效等）
│   └── package.sh                   # 自动升版本 → 单测 → release 签名包 → 验签
├── docs/                            # PRD、icon 预览、宣传素材、打包记录、截图、IP 设计（docs/ip/）
├── tools/ip_art/                    # 噗噗 IP 贴图生产管线（build_assets.py 80 分层 / build_ui_assets.py 10 张 UI 场景 / build_icon_assets.py 11 张语义图标 / extract_faces.py / anchors.json / raw / raw_ui / raw_icon / preview）
├── openspec/                        # 规格驱动交付流水线产物（proposal / specs / design / tasks）
├── gradle/                          # 版本目录（libs.versions.toml）与 Wrapper
└── dist/                            # 本地打包输出（已忽略，不入库）
```

## 快速开始

**环境要求**：JDK 21（Android Studio 自带 JBR 即可）、Android SDK Platform 35、Python 3（仅静态断言脚本使用）。

```bash
# 1) 调试构建
./gradlew :app:assembleDebug          # 产物：app/build/outputs/apk/debug/app-debug.apk

# 2) 单元测试
./gradlew testDebugUnitTest

# 3) 一条命令跑完 构建 + 单测 + 静态断言
bash scripts/smoke.sh
```

`scripts/smoke.sh` 与 `scripts/package.sh` 默认使用 `/Applications/Android Studio.app/Contents/jbr/Contents/Home` 作为 `JAVA_HOME`，可通过环境变量覆盖。

## 打包发版

每一次打包都会自动升版本号（`app/build.gradle.kts` 的 `versionCode` 与 `versionName`）：

```bash
bash scripts/package.sh          # 默认 patch：1.0.2 → 1.0.3，versionCode +1
bash scripts/package.sh minor    # 1.1.0
bash scripts/package.sh major    # 2.0.0
```

脚本流程：升版本 → 跑全部单测 → 构建 release → `apksigner` 验签 → 输出 `dist/便便日记-v{版本}.apk`；任一步失败自动回滚版本号。

> **签名说明**：正式包使用本地 `keystore/lashi-release.jks` + `keystore.properties` 签名，二者已在 `.gitignore` 中，**不会也不应提交到仓库**。请自行妥善备份；丢失后已安装旧版本的设备无法覆盖升级。release 包与 debug 包签名不同，不能相互覆盖安装。

版本记录见 [docs/打包记录.md](docs/打包记录.md)，当前最新版本 **v1.0.3（versionCode 4）**。

## 文档

| 文档 | 说明 |
|---|---|
| [PRD-便便日记-v1.0.md](docs/PRD-便便日记-v1.0.md) | 产品需求文档：目标、范围、字段设计、交互规范、合规要求 |
| [桌面图标预览.png](docs/桌面图标预览.png) / [桌面图标真机.png](docs/桌面图标真机.png) | 自适应图标设计与 MIUI 桌面真机效果 |
| [宣传视频/](docs/宣传视频/) | 小红书「我的身体大小事」宣传视频、3:4 封面与发布文案 |
| [打包记录.md](docs/打包记录.md) | 版本台账、签名与打包说明 |
| [人工确认清单-便便日记.md](docs/人工确认清单-便便日记.md) | 真机走查与人工确认项 |
| [IP形象设计-噗噗.md](docs/IP形象设计-噗噗.md) / [docs/ip/](docs/ip/) | 噗噗 IP 设定、9 表情、7 形状、服饰/道具/配色设计稿与 App 贴图落地对照（第 10 节：10 张 UI 场景贴图、页面渗透点位、分享预览/保存流程） |
| [IP形象落地-技术方案探索.md](docs/IP形象落地-技术方案探索.md) | 记录页噗噗贴图化方案对比、已拍板口径与落地结果 |
| [tools/ip_art/](tools/ip_art/) | 80 张分层贴图 + 10 张 UI 场景贴图 + 11 张语义小图标的生成管线、锚点表 `anchors.json` 与离线合成预览 `preview/` |
| [openspec/](openspec/) | 规格驱动交付产物（变更提案、能力规格、设计决策、任务清单） |

## 合规与免责

- 本应用**仅作日常记录工具**，不提供诊断、治疗、用药或任何医疗建议；页面与分享图中均带「不构成医疗建议」提示。
- 数据仅保存在用户本机；匿名统计默认关闭，开启后也只上报不含健康字段的事件白名单。
- 仓库内容（含产品文案、图标、宣传素材）为作者原创，**未附带开源许可证**，默认保留所有权利；如需转载或商用请联系作者。

## 版本记录

| 版本 | versionCode | 日期 | 说明 |
|---|---|---|---|
| v1.0.3 | 4 | 2026-12-23 | 记录页噗噗活起来：眨眼、待机呼吸摇摆与小动作、点选换装演出、点选轻触感；分享图 UI 优化 |
| v1.0.2 | 3 | 2026-12-22 | 首个正式签名安装包：可视化记录器、时间线、日历、统计、分享竖图、导出、桌面图标 |
| v1.0.0 | 1 | 2026-12-22 | 初始版本（开发阶段） |

---

**作者**：[Benny66](https://github.com/Benny66) · [www.bennywen.xyz](https://www.bennywen.xyz)