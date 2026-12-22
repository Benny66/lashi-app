## Context

**需求来源**：`docs/PRD-便便日记-v1.0.md`（v1.0，FR-01~FR-30 + 附录 B 可视化记录器规范 + 十/十一章字段与埋点表）。PRD 是需求真源，只读。

**形态**：Android 单端（API 26+）、手机竖屏、纯本地、无账号、无云同步、零运行时权限。本期不建后端。

**技术栈（`openspec/config.yaml` context）**：Kotlin 2.0.21 + Jetpack Compose (Material 3)、AGP 8.7.3、Gradle 8.13、minSdk 26、compileSdk/targetSdk 35、JDK 21（`/Applications/Android Studio.app/Contents/jbr/Contents/Home`）、`ANDROID_HOME=$HOME/Library/Android/sdk`。仓库只用 `google()` 与 `mavenCentral()`（`mavenCentral()` 在本机解析为 `repo.maven.apache.org`，已核验 200；`repo1.maven.org` 不可达，禁止写死）。

**本地缓存现状（已核验）**：AGP 8.7.3、Kotlin 2.0.21（含 `compose-compiler-gradle-plugin` 远端可达）、`androidx.sqlite:sqlite(-framework):2.4.0`、`androidx.lifecycle:lifecycle-viewmodel:2.6.2`、`androidx.room:2.6.1`（本设计不用）、`com.google.devtools.ksp:2.0.21-1.0.28`（本设计不用）。**`androidx.compose.*` 与 `net.zetetic:sqlcipher-android` 未缓存，首次构建需下载**（`dl.google.com` 与 `repo.maven.apache.org` 均已核验 200）。

**验收环境**：无 AVD、无真机。自动验收 = `./gradlew assembleDebug` + `./gradlew testDebugUnitTest` + `bash scripts/smoke.sh`；交互 / 视觉 / 手势 / TalkBack / 字体 200% / 色弱 / SAF / 快捷方式 pin / 帧率降级 只能列人工确认。

**已定口径（用户确认，不得改写）**

1. 纯本地、无账号、无云同步、零运行时权限（Manifest 仅 `INTERNET` + `VIBRATE`；导出走 SAF；不申请存储/相机/定位/通知）。
2. 便后感受混合 5 档；只本地生成分享竖图（不做活动页/流量券/外链/自动发布）；记录器为可视化记录器（中心可旋转主体 + 环绕悬浮气泡，点选即时变化）。
3. 匿名统计本期只做开关（默认关）+ 本地队列（≤7 天 / ≤200 条）+ 可插拔上报接口（未配置端点不发任何请求），不建服务端、不写死端点。
4. 图形与动效：Compose Canvas 代码矢量自绘（7 形状路径 + 8 色调 tint + 4 动作 + 5 表情），不引位图/外部设计资产。
5. 删除语义：软删进回收站 7×24h、删除可撤销 5 秒、清空需二次确认（不可撤销）；回收站不进统计 / 导出 / 继承。
6. 加密与备份：Keystore 派生密钥 + SQLCipher 或等价方案；`allowBackup=false`；清空执行 `secure_delete`；导出临时文件 24h 内清理。
7. 统计口径：分母 = 该项已填的非删除记录数；占比合计用最大余数法补齐 100%；样本数 <3 标注「样本较少，仅作参考」；未填场景归「未记录场景」；不做「正常率/异常率」；空数据显示「还没有足够的数据」。
8. 时间：分钟精度、不可晚于当前；系统时间被改不重排；默认继承仅姿势 + 场景（形状/颜色/顺畅度/感受禁止继承；回收站记录不作继承来源）。
9. 文案：附录 B.8 固定文案逐字使用；禁止「正常/异常」判定、疗效宣称、绝对化用语；异常颜色提示为琥珀中性、可折叠；免责声明固定。
10. 合规同意逻辑：首启隐私摘要 + 单独同意勾选（默认不勾）+ 年龄确认（年满 14 周岁）；拒绝则不初始化数据库、不写文件、仅可看政策与退出；撤回同意 → 二次确认 → 清空本地数据并停止处理。
11. 行为规则：FR-11 防重（5 分钟内再次保存弹窗三选一）、UUID 幂等、草稿单条覆盖；表情/动作优先级（感受覆盖表情、顺畅度控制动作/特效）；进度 = 必填已选组数 ÷ 3；简洁列表模式与可视化模式字段/校验/草稿/防重完全一致；系统减弱动态与低帧率降级。
12. 验收环境：自动 = 三条命令；交互/视觉/手势/TalkBack/字体 200%/色弱/SAF/快捷方式 pin/帧率降级 列人工确认。

## Goals / Non-Goals

**Goals:**

- 让「校验、继承、幂等、防重窗口、回收站到期与撤销、同意状态机、统计口径与最大余数法、CSV 表头 + BOM / JSON `schema_version`、文案违禁词扫描、动效参数降级、表情/动作优先级、状态 → 渲染映射」全部在 `./gradlew testDebugUnitTest` 内可验（纯 JVM，无 Android 依赖）。
- 构建可在本机一次通过：依赖坐标、仓库、版本、首次下载项全部写明；加密方案提供可退化等价路径，接口不变。
- 合规与文案红线可自动断言：固定文案逐字、违禁词零命中、Manifest 权限与 `allowBackup=false`。
- 任务按 3 个实现批次可交付，每批有主文件与验证命令。

**Non-Goals:**

- 不做后端、账号、云同步、多端；不做活动页 / 流量券 / 外链 / 二维码 / 自动发布到第三方平台。
- 不做提醒推送（不申请通知权限）、不做拍照 / 语音输入、不做定位或场景自动识别。
- 不接任何第三方广告 / 统计 SDK；不引 Robolectric / instrumentation 测试依赖（无设备环境）。
- 不做诊断、疗效、用药建议；不做平板 / 折叠屏专属布局（保证可用不崩溃即可）。
- 不使用位图或外部设计资产（`res/drawable*/` 不引入 png/jpg/webp/字体文件）。
- 不实现匿名统计服务端与真实上报端点；`HttpSink` 仅在显式配置端点后才实例化。

## Decisions

### D1 分层：纯 Kotlin 领域内核 + 端口适配 + 状态驱动 UI

- `domain/`：纯 Kotlin（禁止 `import android.*`），含模型、校验、状态机、统计、序列化、文案、渲染与动效映射。JVM 单测直接覆盖。
- `data/`：Android 适配层（`SqlSession` 两种实现、Keystore、SAF、Bitmap 渲染、队列文件）。
- `ui/`：Compose 页面，单向数据流：`Event → reducer(state, event, ctx) → State → renderSpec(state) → Canvas`。
- **备选**：MVVM + Room DAO 直连 UI。**否决理由**：DAO / Android API 把核心逻辑拖进 instrumentation 才能验，本环境无 AVD，等于没有逻辑验收；且 PRD 的核心风险点（防重、幂等、回收站、口径）全是纯逻辑。

### D2 导航：单 Activity + 自研 `Screen` 状态栈，不引 `navigation-compose`

- `JournalApp.kt` 持有 `Screen` 栈（`List<Screen>` + `mutableStateOf`），`BackHandler` 处理返回；记录器需要「从快捷方式进入并在保存后清栈到时间线」，自研栈实现更直接。
- **备选**：`androidx.navigation:navigation-compose:2.8.3`。**否决理由**：多一个未缓存依赖与版本对齐面；页面仅 10 个、参数只有 `recordId` 与 `entry`。

### D3 存储：手写 SQL + `SqlSession` 抽象，不用 Room / KSP

- `SqlSession { exec(sql); exec(sql, args); query(sql, args): List<Row>; transaction { } }`；实现 `FrameworkSession`（系统 SQLite）与 `SqlCipherSession`。
- `JournalStore` 接口在 `domain/`，实现：`InMemoryJournalStore`（单测）、`SqliteJournalStore`（运行时）。4 张表：`poop_record`、`draft`、`settings`、`audit_log`。
- 建表 SQL、语句常量、`Row ↔ 对象` 映射、参数顺序全部放在可用 JVM 单测断言的位置（`SchemaSqlTest`、`StoreSqlMappingTest`）。
- **备选 A**：Room 2.6.1 + KSP 2.0.21-1.0.28（两者本地已缓存）。**否决理由**：KSP 处理器 + SQLCipher 自定义 `SupportOpenHelperFactory` 两个构建变量叠加；本应用 SQL 量小（十余条语句），手写 SQL 更可控且可单测。
- **备选 B**：JSON 文件持久化。**否决理由**：5000 条记录的分页查询、`GROUP BY` 统计与单事务落盘不满足 PRD 性能与可靠性要求（NFR：保存为单事务写入）。

### D4 加密与密钥：SQLCipher 主方案 + 字段级退化等价方案

- **口令（DEK）**：首次需要数据库时生成随机 32 字节，用 Android Keystore 的 AES-256-GCM 密钥（alias `poopjournal.dek.v1`，`setUserAuthenticationRequired(false)`）加密后写入 `noBackupFilesDir/db.key`（格式：`[1B version][12B IV][ct]`）。Keystore 由 `KeyProvider` 接口封装，JVM 侧用 fake。
- **主方案**：`net.zetetic:sqlcipher-android:4.6.1`（`implementation`，Maven Central 已核验 pom 可达；其 runtime 依赖 `androidx.sqlite:sqlite:2.2.0` 由本地 2.4.0 升版解析）。使用前必须 `System.loadLibrary("sqlcipher")`；`SQLiteDatabase.openOrCreateDatabase(file, passphrase, null, null, false)`，passphrase = DEK 的 Base64。
- **退化等价方案（触发条件：该依赖无法解析，或 `loadLibrary("sqlcipher")` 抛错，或首次打开失败）**：改用系统 `SQLiteOpenHelper`，并对数据做两层处理：
  - (a) 自由文本 `note`、`scene_custom` 用 Keystore 派生的 AES-256-GCM 逐字段加密（`base64(12B IV || ct)`，AAD = `recordId:field`）；
  - (b) 全部枚举与受控数值字段（`shape`/`color`/`abnormal_markers`/`ease`/`duration`/`feeling`/`posture`/`stool`/`scene`/`status`）以「每设备随机盐 + HMAC-SHA256」令牌入库：`token(v) = base64(HMAC-SHA256(salt, canonical(v)))`。统计在令牌上 `GROUP BY`，展示/导出时以枚举全集反查令牌还原。盐随 `db.key` 同文件保存。
- 两条路径共用 `SqlSession` + `JournalStore` 语义 + 同一套单测；差异只在 `data/DbOpener.kt`、`data/Codec.kt`。启动探测结果写入 `settings.cipher_mode`（`SQLCIPHER` / `FALLBACK`），运行期不切换。
- 无法解密（密钥丢失 / 文件损坏）时：不得覆盖或删除原库；提示「数据无法读取」并提供「清空并重新开始」与「保留」两个选择。
- 其它安全项：Manifest `android:allowBackup="false"` + `dataExtractionRules`（API 31+）/`fullBackupContent` 关闭备份与设备迁移；日志只用白名单错误码与事件名，打印任何字段值即视为缺陷（单测用正则扫描 `Log` 调用参数名禁止 `note`/`sceneCustom`/`feeling` 等）。
- **两条清除路径必须区分（易错点）**：
  - **清空全部记录（保留库）**：`PRAGMA secure_delete=ON` → 事务内清空 `poop_record`/`draft`/`audit_log` → `VACUUM`。**不得删 `db.key`、不得删数据库文件**——密钥与库只要有一个被删，另一个就变成不可解密文件，下一次启动会落到 `Unreadable`，把「清空后重启为空态」变成「数据无法读取」。`settings` 行（同意状态、开关、`device_id`、`cipher_mode`）保留。
  - **撤回同意（破弃整库）**：`consent.revoke_in_progress` 落盘 → 清空数据 + `VACUUM` → `close()` → 删数据库文件 → 删 `db.key`（含 Keystore 条目）→ **最后**删同意门控标记。顺序不可调：门控标记若先删，中断后会以「未同意」重进，而旧库文件与旧密钥已对不上。完成后回到同意页；重新同意时新建库与新生 DEK。
- **验证**：`FallbackCodecTest`（令牌不可读、反查可逆、AES-GCM 往返、AAD 绑定）、`assembleDebug`、以及人工确认清单第 17 项（真机取 db 文件检索明文枚举名/备注）。

### D5 依赖与构建坐标

| 项 | 取值 |
|---|---|
| 插件 | `com.android.application` 8.7.3、`org.jetbrains.kotlin.android` 2.0.21、`org.jetbrains.kotlin.plugin.compose` 2.0.21 |
| 编译 | `compileSdk 35`、`targetSdk 35`、`minSdk 26`、`jvmTarget 21`、`buildFeatures { compose = true; buildConfig = true }`、`buildConfigField("String", "ANALYTICS_ENDPOINT", "\"\"")`（AGP 8 默认不生成 `BuildConfig`，不打开则 `BuildConfig.ANALYTICS_ENDPOINT` 无法编译） |
| Compose | `androidx.compose:compose-bom:2024.10.01`（platform），`ui`、`ui-graphics`、`foundation`、`material3` |
| 其它 AndroidX | `androidx.activity:activity-compose:1.9.3`、`androidx.core:core-ktx:1.13.1`、`androidx.lifecycle:lifecycle-viewmodel:2.6.2`（本地已缓存）、`androidx.sqlite:sqlite:2.4.0`（本地已缓存） |
| 加密 | `net.zetetic:sqlcipher-android:4.6.1`（首次下载；不可用即退化路径） |
| 测试 | `junit:junit:4.13.2` |
| 仓库 | `dependencyResolutionManagement`: `google()`、`mavenCentral()`；**禁止**出现 `repo1.maven.org` |

- 不引：Room、KSP、navigation-compose、Robolectric、任何统计/广告 SDK、任何图片/字体资产。
- 首次构建会下载 Compose 与 SQLCipher；批次 1 第 1 条任务以 `:app:assembleDebug` 先验证依赖解析，再写业务代码。

### D6 图形与动效：Compose Canvas 代码矢量 + 纯函数映射

- `ui/PoopCanvas.kt`：7 套 `Path`（硬球粒 = 多颗小圆球；结块 = 凹凸香肠；裂纹 = 光滑体 + 裂纹线；光滑 = 三层卷曲；软团 = 扁平双团；糊状 = 宽摊 + 碎点；水样 = 水洼 + 飞溅滴）+ 虚线轮廓占位 + 居中「?」。
- 8 色调常量（卡通化、去写实）：`BROWN #8B5E3C`、`DARK_BROWN #6B4A2F`、`YELLOW #C9A227`、`GREEN #7C8F4B`、`BLACK_TARRY #3A3A3A`、`RED #B4534B`、`PALE #CFC7BC`、`OTHER #9A8C7D`。只换 tint，不换位图。
- 4 动作（`Ease`）+ 5 表情（`Feeling`）+ 伴生特效：轻松 = 上浮弹性；顺畅 = 轻回弹；费力 = 紧绷 + 2 滴汗 + 轻抖 1 次；很费力 = 抖动 3 次 + 大冷汗滴（可触发一次轻震动，可关）。表情默认映射：轻松 → 笑、顺畅 → 微笑、费力 → 皱眉、很费力 → 紧闭眼。
- **优先级（已定口径）**：`expression = feeling ?: ease.defaultExpression`；`action / effects = ease`；两者互不覆盖；未选便后感受时不显示台词，选了才显示该感受的固定台词。
- `domain/Render.kt` 的 `renderSpec(state): RenderSpec` 是纯函数，字段：`placeholder`、`shapeKey`、`tint`、`action`、`expression`、`effects[]`、`captionKey?`、`durations`。UI 只按 `RenderSpec` 画，UI 内不得出现 `if (feeling == …)` 之类的业务分支。
- 动效参数表（`domain/Motion.kt`，附录 B.6）：形状形变 280ms easeOutBack、颜色 240ms linear、顺畅度 360ms ease-out、气泡漂浮 Y ±4dp / 4.0~5.2s 随机相位、旋转惯性每帧 ×0.92、选中反馈 140ms 放大 1.08 + 描边、保存冲走 320ms ease-in、拦截抖动 240ms 内 3 次 ±3dp。降级列（`REDUCED` / `DEGRADED`）：120ms 交叉淡入 / 直接切换 / 关闭漂浮 / 仅拖拽无惯性 / 直接切描边 / 直接返回 / 描边闪烁 1 次。
- 降级来源：系统「移除动态效果」（`Settings.Global.ANIMATOR_DURATION_SCALE == 0` 或 `MotionMode` 覆盖）+ 帧率监测（`MotionFrameMonitor`：帧耗时环形缓冲，连续 2 秒 <30fps → `DEGRADED`，只提示一次）。
- 布局常数（附录 B.3，360dp 基准）：主体直径 132dp、舞台高约 280dp、椭圆轨道长半轴 128dp / 短半轴 96dp、错落 ±12dp、气泡热区 ≥48dp、保存键高 52dp。

### D7 状态机与 reducer

- `RecorderState` / `RecorderEvent` / `reducer`（`domain/Recorder.kt`）；`ctx` 注入 `now`、`lastSavedAt`、`idGenerator`（可注入，便于测 5 分钟窗口与幂等）。
- 列表模式与可视化模式消费**同一个** `RecorderState` 与 `reducer`，只有渲染层不同 → 天然满足「字段/校验/草稿/防重完全一致」（对应 `visual-recorder` 最后一条场景）。
- 手势：拖拽产生 `RotateBy(deltaDeg)`；惯性与回弹由 `Motion.stepRotation(angle, velocity)` 逐帧纯函数推进（每帧 ×0.92，|velocity| 低于阈值且回正即可停），回正目标 ±8°，600ms 上限。
- `JournalState` 由 `JournalStore` 注入后计算派生值（概览卡、分布、回收站计数）。

### D8 统计口径实现

- `domain/Stats.kt`：`denominator(records, field)` = 该项已填的非删除记录数；`shareWithLargestRemainder(counts, total)` = 先取整数下限，余数按小数部分降序补 1，平手按枚举序升序（结果稳定可测）。
- 时间窗：`LAST_7D` / `LAST_30D` 以本地时区自然日含当天计算；连续记录天数按自然日累加、断档清零、不红字。
- 常量 `MIN_SAMPLE = 3`；未填场景归 `UNRECORDED_SCENE`（展示「未记录场景」）；空数据显示 `stats_empty` 文案；命名只用描述性（「费力占比」）。
- 分布集合：形状分布（近 7 / 30 天）、场景 × 顺畅度（近 30 天）、便后感受分布（近 30 天），三者共用 `denominator` 与同一套展示规则（`已填 N 条` / 空态 / 样本标注），页面不得自行计算。
- 页面标注「已填 N 条」由 `Stats` 直接返回，避免 UI 自行计算。

### D9 导出与分享竖图

- `domain/CsvJson.kt`：CSV 以 `\uFEFF` 开头、RFC 4180 转义（逗号/引号/换行）、固定 12 列表头、仅 `SAVED`、按 `occurred_at` 升序；JSON 手写序列化，顶层 `schema_version: 1` + `records[]` 全字段。字段名与取值一律用「字段表」的代码名与枚举代码。
- `data/SafExporter.kt`：`ACTION_CREATE_DOCUMENT`（`application/json` / `text/csv`）→ 先写 `cacheDir/export/<ts>.tmp` 再拷贝到 `contentResolver.openOutputStream(uri)`；`finally` 删 tmp；取消或异常 → 提示「导出未完成」；启动时清理 `cacheDir/export`、`cacheDir/share-card` 下超过 24 小时的任何文件。
- 竖图：`domain/ShareCardLayout.kt`（纯函数：画布 1080×1920、可见字段集合、时刻文案「上午 / 下午」、备注缩略 3 行、安全区与字号）+ `data/ShareCardRenderer.kt`（Canvas → `Bitmap.ARGB_8888` → PNG → `cacheDir/share-card/<ts>.png`）→ `FileProvider`（authority `${applicationId}.fileprovider`，仅 `cache-path`）+ `ACTION_SEND`（`image/png`）。不含链接、二维码、活动与流量券信息；不自动发布。
- 默认可见字段：日期、形状图形、颜色、顺畅度、便后感受、场景；默认隐藏：备注、自定义场景名、分钟级时刻。

### D10 匿名统计

- `domain/Analytics.kt`：`AnalyticsEvent` 枚举（仅 8 个白名单事件）+ 每事件的允许属性键集合；模型里**不存在**可携带健康字段的字段，从类型上杜绝误上报。
- `AnalyticsSink { fun emit(event) }`；装配规则：`BuildConfig.ANALYTICS_ENDPOINT.isBlank()` → `NoopSink`（此刻不入队、不建 HTTP 客户端、不发起任何请求）；非空才建 `HttpSink`（`HttpURLConnection` POST，超时静默丢弃，不重试弹窗）。端点只从 `buildConfigField` 注入，默认空字符串，**不得写死到源码或资源**（对应已定口径 3）。
- `data/AnalyticsQueue.kt`：JSONL 文件 `filesDir/analytics-queue.jsonl`，上限 200 条、7 天，超限丢最旧；关闭开关 → 清空文件 + 重新生成 `device_id`。
- 通用属性仅 `device_id`（UUID v4，可重置）、`app_version`、`event_time`（日期粒度）。

### D11 文案与合规

- `domain/Copy.kt` 与 `res/values/strings.xml` 双写并由 `CopyComplianceTest` 断言两份逐字一致（防漏改）；固定文案以附录 B.8 为唯一来源。
- 违禁词表：`治疗`、`根治`、`治好`、`痊愈`、`确诊`、`诊断`、`血便`、`疗效`、`最有效`、`第一`、`顶级`、`国家级`、`正常率`、`异常率`、`正常便`、`异常便`、`用药`。
- 句级白名单（整句豁免，不是子串豁免）：免责声明整句、异常颜色中性提示整句、`SATISFIED` 选项标签「满足正常」。
- `ForbiddenWords.scan(texts): List<Hit>`；单测双向断言：白名单句 0 命中、注入句「这个颜色说明你有血便，可以根治」命中 ≥2。
- 提示条样式固定：琥珀中性、可折叠、无红色警示图标。

### D12 测试与验收分层

- 自动：`./gradlew assembleDebug`（构建）→ `./gradlew testDebugUnitTest`（JVM 单测）→ `bash scripts/smoke.sh`（构建 + 单测 + 静态断言，一条命令可重复执行）。
- 单测文件（`app/src/test/java/com/poopjournal/…`）：`RecordModelTest`、`ValidationTest`、`RecordLifecycleTest`、`SaveGuardTest`、`InheritanceTest`、`ConsentStateMachineTest`、`ConsentGateTest`、`ClearVsRevokeTest`、`StatsCalculatorTest`、`ExportFormatTest`、`ShareCardSpecTest`、`ShareCardLayoutTest`、`CopyComplianceTest`、`ForbiddenWordsTest`、`RenderMappingTest`、`MotionParamsTest`、`RecorderStateReducerTest`、`ListModeParityTest`、`TimelineGroupingTest`、`AnalyticsEventTest`、`AnalyticsQueueTest`、`SchemaSqlTest`、`StoreSqlMappingTest`、`InMemoryJournalStoreTest`、`FallbackCodecTest`。
- `scripts/smoke.sh` 静态断言：Manifest 权限白名单、`allowBackup="false"`、无禁用权限、`strings.xml` + `Copy.kt` 违禁词 0 命中且扫描器自检命中 >0、CSV 表头 12 列逐字、`schema_version == 1`、`res/drawable*` 无位图/字体、`settings.gradle.kts` 不含 `repo1.maven.org`、`app/build.gradle.kts` 含 `buildConfig = true` 且 `ANALYTICS_ENDPOINT` 默认空、`data/` 下无写死的上报 URL。
- 人工确认：见下「人工确认清单」，不把未跑真机的项声称通过。

### D13 同意门控标记与启动顺序

**问题**：`consent_state` 存在加密库的 `settings` 表里，但「未同意不得建库、不得写任何文件」要求在**开库之前**就知道当前是否已同意——只靠库内状态会死锁（要么首启就建库，要么永远读不到已同意）。

**决策**：新增库外门控标记 `filesDir/consent.gate`（明文、单行 `AGREED v1`，不含任何健康信息）。写入时机 = 用户点击「同意并开始」且同意状态落盘成功之后（此刻用户已同意，写文件合法）；撤回同意时按 D4 顺序**最后**删除；「清空全部记录」保留。

**启动顺序（固定，3.5 照此接线）**

1. 冷启动、`consent.gate` 不存在 → 只渲染同意页：**不得**调用 `DbOpener.open`、不得创建数据库/草稿/设置任何文件、不得请求任何权限。
2. `consent.gate` 存在 → `DbOpener.open(context, keyProvider)`：返回 `Unreadable` → 展示「数据无法读取」并给「清空并重新开始」与「保留」两个选择（不得覆盖或删除原库）。
3. 打开成功 → `prefs.resumeAction()`：`CONTINUE_REVOKE` → 续做撤回并停留在撤回流程；`CONTINUE_CLEAR` → 续做清空；都无 → `Consent.canEnterApp(state)` 判定进入首页；库内 `consent_state` 为 `PENDING`/`UNKNOWN` 时以库为准展示同意页（不销毁库）。
4. 进门后 `store.sweepCache(cacheDir, now)` 清理超过 24 小时的 `cacheDir/export` 与 `cacheDir/share-card`。

**备选**：门控放 SharedPreferences 或 `noBackupFilesDir`。**否决理由**：SharedPreferences 语义等价但难以在无设备环境做静态断言；`noBackupFilesDir` 与密钥同目录，撤回删密钥时会一并受影响，生命周期应解耦。

**验证**：`ConsentGateTest`（无门控不建库、同意后写门控、撤回后门控最后删除）、`ClearVsRevokeTest`（清空后 `db.key` 与库文件仍在、可重开为空态；撤回后库文件、`db.key`、门控均不存在）。

## 目录与文件布局

```
settings.gradle.kts / build.gradle.kts / gradle.properties / gradle/libs.versions.toml
app/build.gradle.kts
app/src/main/AndroidManifest.xml
app/src/main/res/xml/file_paths.xml, data_extraction_rules.xml, backup_rules.xml
app/src/main/res/values/strings.xml, themes.xml
app/src/main/java/com/poopjournal/
  MainActivity.kt
  domain/  Model.kt Enums.kt Validate.kt Lifecycle.kt SaveGuard.kt Inheritance.kt Consent.kt
           Stats.kt Portable.kt Copy.kt ForbiddenWords.kt Render.kt Motion.kt Recorder.kt
           Analytics.kt ShareCardSpec.kt ShareCardLayout.kt JournalStore.kt Sql.kt
  data/    SqlSession.kt Schema.kt DbOpener.kt Keys.kt Codec.kt SqliteJournalStore.kt
           InMemoryJournalStore.kt PrefsStore.kt AnalyticsQueue.kt SafExporter.kt ShareCardRenderer.kt
  ui/      JournalApp.kt Theme.kt RecorderScreen.kt RecorderViewModel.kt PoopCanvas.kt BubbleTrack.kt
           ListRecorderScreen.kt TimelineScreen.kt TimelineState.kt CalendarScreen.kt TrashScreen.kt
           StatsScreen.kt ConsentScreen.kt PolicyScreen.kt ProfileScreen.kt SettingsScreen.kt
           AboutScreen.kt A11y.kt
app/src/test/java/com/poopjournal/**/*Test.kt（见 D12）
scripts/smoke.sh
docs/人工确认清单-便便日记.md   （由 tasks.md 的 3.7 生成）
```

## 页面与导航清单

| Screen | 入口 | 参数 | 说明 |
|---|---|---|---|
| `ConsentScreen` | 冷启动且 `consent_state != AGREED` | — | 隐私摘要 + 两个默认未勾选的勾选框 + 「同意并开始」/「拒绝」 |
| `PolicyScreen` | ConsentScreen / 我的 → 隐私 | — | 隐私政策全文、联系方式、退出 |
| `TimelineScreen`（首页） | 冷启动已同意；保存成功/取消后返回 | — | 概览卡 + 时间线 + 「记一笔」大按钮；空态引导；卡片含「分享」入口 |
| `CalendarScreen` | TimelineScreen 顶栏 | — | 月历标记 + 点选日期筛选 |
| `RecorderScreen` | 首页「记一笔」、桌面快捷方式、卡片编辑、防重弹窗「改上一条」 | `recordId?`、`entry: home / shortcut / edit` | 可视化记录器；顶部时间球进入 `timePicker`；`ListRecorderScreen` 为其降级渲染 |
| `TrashScreen` | 我的 → 回收站 | — | 恢复 / 彻底删除（二次确认） |
| `StatsScreen` | 首页概览卡、我的 | — | 概览卡 + 形状分布（7/30 天）+ 场景 × 顺畅度 + 便后感受分布 |
| `ProfileScreen` | 首页顶栏 | — | 隐私、设置、数据（导出 / 清空）、回收站、统计、关于 |
| `SettingsScreen` | 我的 → 设置 | — | 记录方式（可视化 / 简洁列表）、减弱动态覆盖、震动开关、匿名统计开关（单独确认） |
| `AboutScreen` | 我的 → 关于 | — | 免责声明原文、版本、联系方式 |

弹层（非页面）：`draftDialog`、`duplicateDialog`（三选一）、`optionalPanel`（姿势/脚凳/场景/异常特征/时长/备注，由默认快捷条打开）、`timePicker`（由记录页顶部时间球打开，可选今天更早 / 昨天 / 自选）、`shareCardDialog`（由时间线卡片「分享」入口打开：字段勾选 + 预览）、`clearConfirmDialog`（含必须勾选的确认框）、`revokeConfirmDialog`、`exportSheet`（JSON / CSV）。

回栈规则：从 `entry=shortcut` 进入时栈为 `[Timeline, Recorder]`，保存成功 pop 到 `Timeline` 并高亮新卡片；`entry=home` 与 `edit` 同理。

## 状态机

### 记录对象（`RecordStatus`）

| 状态 | 进入事件 | 允许操作 | 迁出条件 |
|---|---|---|---|
| `DRAFT`（草稿，未成为记录） | 记录页有任意选择且未保存（失焦 / 退出 / 被杀落盘） | 继续编辑、丢弃 | 保存成功 → `SAVED`；丢弃或被新草稿覆盖 → 草稿删除 |
| `SAVED` | 首次保存成功（单事务写入） | 查看、编辑、补填、删除、导出、参与统计、作为继承来源 | 编辑 → `SAVED`（`version+1`、`updated_at` 更新）；删除 → `TRASHED` |
| `TRASHED` | 用户删除（软删，写 `deleted_at`） | 恢复、彻底删除 | 恢复 → `SAVED`（原 `id`、原 `occurred_at`）；满 7×24h 或手动彻底删除 → `PURGED` |
| `PURGED` | 到期清理或手动彻底删除 | 无 | 不可逆 |

### 记录器焦点组（`FocusGroup`）

| 状态 | 定义 | 行为 |
|---|---|---|
| `UNSET` | 该必填组未选 | 顶部指示空心；保存键描边态并写明缺项 |
| `SELECTED` | 该组已选 1 项（异常特征可多选） | 指示实心；自动前进到下一个未完成必填组（最后一次不循环） |
| `SKIPPED` | 选填组未选 | 不进进度分母；保存后卡片显示「补感受」等入口 |
| `BLOCKED` | 必填未满点保存 | 焦点跳到第一个未完成必填组 + 气泡轻摆 240ms + 提示「还差：…」，不写库 |
| `SAVING` / `SAVED` | 保存中 / 保存完成 | 「保存中…」禁点；成功后冲走 320ms、回时间线高亮 1.2 秒 |

组顺序固定：`shape → color → ease → feeling`（`feeling` 为选填，不参与进度分母）；进度 = 已选必填组数 ÷ 3。

### 同意（`ConsentState`）

| 状态 | 事件 | 行为 | 迁出 |
|---|---|---|---|
| `UNKNOWN` | 冷启动 | 展示同意页 | 双勾选 + 确认 → `AGREED`；拒绝 → `PENDING`（仅政策页） |
| `PENDING` | 未同意 / 已拒绝 | 不初始化数据库、不写文件、不弹权限 | 回同意页双勾选 + 确认 → `AGREED` |
| `AGREED` | 同意并开始 | 正常使用；统计默认关 | 设置 → 撤回同意 → 二次确认 → `REVOKING` |
| `REVOKING` | 撤回清空中（含中断续做） | 停留在撤回页；不得进入时间线/记录器 | 清空完成 → `PENDING` |

## 字段表

### `poop_record`

| 列 | 代码名 | SQL 类型 | 取值 / 约束 |
|---|---|---|---|
| 主键 | `id` | TEXT | UUID v4，主键兼幂等键 |
| 发生时间 | `occurred_at` | INTEGER | epoch ms，分钟精度，`<= now` |
| 形状 | `shape` | INTEGER | 1 硬球粒 / 2 结块 / 3 裂纹 / 4 光滑 / 5 软团 / 6 糊状 / 7 水样 |
| 颜色 | `color` | TEXT | `BROWN`/`DARK_BROWN`/`YELLOW`/`GREEN`/`BLACK_TARRY`/`RED`/`PALE`/`OTHER` |
| 异常特征 | `abnormal_markers` | TEXT | 逗号分隔集合：`MUCUS`/`BLOOD`/`UNDIGESTED`/`OILY`/`NONE`（`NONE` 互斥，空 = 未记录） |
| 顺畅度 | `ease` | INTEGER | 1 轻松 / 2 顺畅 / 3 费力 / 4 很费力 |
| 时长 | `duration` | TEXT | `LT3`/`3TO10`/`GT10`（空 = 未填） |
| 便后感受 | `feeling` | TEXT | `RELIEVED`/`SATISFIED`/`NEUTRAL`/`INCOMPLETE`/`UNWELL`（空 = 未填） |
| 姿势 | `posture` | TEXT | `SQUAT`/`SIT`（空 = 未填） |
| 脚凳 | `stool` | INTEGER | 0 不用 / 1 用；仅 `posture=SIT` 有效，否则写入前归一化为 NULL |
| 场景 | `scene` | TEXT | `HOME`/`COMPANY`/`PUBLIC`/`FRIEND`/`OUTDOOR`/`OTHER`（空 = 未填） |
| 自定义场景 | `scene_custom` | TEXT | ≤10 字；仅 `scene=OTHER` 可非空 |
| 备注 | `note` | TEXT | ≤200 字（超出截断） |
| 状态 | `status` | TEXT | `SAVED`/`TRASHED` |
| 删除时间 | `deleted_at` | INTEGER | `status=TRASHED` 时非空 |
| 创建 / 更新 | `created_at` / `updated_at` | INTEGER | epoch ms |
| 版本 | `version` | INTEGER | 起始 1，每次编辑 +1 |
| 结构版本 | `schema_version` | INTEGER | 当前 1 |

### `draft`（单行，`id = 1`）

`shape`、`color`、`abnormal_markers`、`ease`、`duration`、`feeling`、`posture`、`stool`、`scene`、`scene_custom`、`note`、`occurred_at`、`updated_at`。新草稿 `REPLACE` 覆盖（保证恒 ≤1 条）。

### `settings`（单行，`id = 1`）

`consent_state`（`UNKNOWN`/`PENDING`/`AGREED`/`REVOKING`）、`consent_at`、`age_confirmed`、`stats_enabled`（默认 0）、`device_id`、`list_mode`（默认 0）、`vibrate_enabled`（默认 1）、`motion_override`（`AUTO`/`REDUCED`）、`cipher_mode`（`SQLCIPHER`/`FALLBACK`）、`clear_in_progress`、`revoke_in_progress`、`last_saved_at`、`custom_scene_history`（JSON，≤5 项）、`schema_version`。

### `audit_log`

`id`、`action`（`CLEAR`/`EXPORT`/`REVOKE`/`PURGE`）、`at`。不含任何业务字段；保留 30 天；清空 / 撤回时一并删除。

## 埋点白名单事件（仅 `stats_enabled=1` 且端点已配置时）

| 事件名 | 触发时机 | 允许属性 |
|---|---|---|
| `rec_page_view` | 记录器曝光 | `entry`（shortcut / home / edit）、`mode`（visual / list） |
| `rec_save_result` | 点保存结算 | `result`（success / blocked）、`missing_count`（0~3）、`elapsed_bucket`（≤5s / 5–10s / 10–20s / >20s） |
| `rec_draft_restore` | 草稿恢复弹窗出现 | `action`（continue / discard） |
| `rec_group_switch` | 切换焦点组 | `group`（shape / color / ease / feeling / optional） |
| `mode_switch` | 切换记录方式 | `to`（list / visual） |
| `export_done` | 导出完成 | `format`（json / csv）、`count_bucket`（1–50 / 51–500 / >500） |
| `share_card_exported` | 分享竖图生成 | `visible_fields_count` |
| `consent_action` | 同意页操作 | `action`（agree / decline）、`age_confirmed` |

通用属性仅：`device_id`（UUID v4，可重置、关闭即换新）、`app_version`、`event_time`（仅日期粒度）。**禁止**采集：任何字段值（`shape`/`color`/`abnormal_markers`/`ease`/`duration`/`feeling`/`posture`/`stool`/`scene`/`scene_custom`/`note`）、`occurred_at` 原值、位置、IMEI/OAID/MAC/Android ID、崩溃堆栈中的业务字段。

## 文案清单（附录 B.8 逐字）

| 场景 | 文案 |
|---|---|
| 首页空态 | 拉完记一笔，只要 3 下 |
| 组引导语 | 今天是什么形状？／什么颜色？／拉得顺不顺？／拉完什么感觉？（可后补） |
| 未选占位 | 点一下气泡，它会变样 |
| 保存键 | 拉完了 · 还差 颜色、顺畅度（未满时按缺项拼接）／保存中… |
| 保存成功 | 记下了 |
| 草稿 | 上次的没记完，继续？[继续] [丢弃] |
| 重复保存 | 刚刚记过一笔，还要再记一条吗？[再记一笔] [改上一条] [取消] |
| 异常颜色提示 | 这个颜色建议留意。偶尔一次可能和饮食有关；若持续出现，建议咨询医生。 |
| 久蹲提示 | 蹲了 10 分钟以上，起来活动一下更好。 |
| 免责声明 | 本应用仅用于个人记录，不提供诊断或治疗建议。身体不适请及时就医。 |
| 统计空态 | 还没有足够的数据 |
| 样本过少 | 样本较少，仅作参考 |

补充（本期实现新增，进 `Copy.kt` + `strings.xml`，全部中性、无判定词）：`今天还没记`、`还差：<缺项>`（缺项按 `颜色、顺畅度` 顺序拼接）、`不能晚于现在`、`最多 200 字`、`写个地方名，最多 10 个字`、`导出未完成`、`已简化动画，可在设置中切换列表模式`、`已填 N 条`、`未记录场景`、`数据无法读取`。

违禁词表与句级白名单见 D11。**注意**：免责声明含「诊断」「治疗」、选项标签含「满足正常」，必须靠整句白名单豁免，不能靠删除违禁词躲避。

## 人工确认清单（无 AVD / 无真机环境，待人工逐条确认）

1. 首启同意：未勾选时按钮禁用；双勾选后进入时间线；拒绝后应用私有目录无数据库/草稿/设置文件。
2. 撤回同意与清空：二次确认后回到同意页；清空过程中杀进程，重启后继续清空且不进可用界面。
3. 记录器首屏视觉（360dp 基准）：主体直径 132dp、焦点组气泡沿椭圆轨道错落、4 枚组指示、保存键 52dp 与进度文案。
4. 动效：形状 280ms、颜色 240ms、顺畅度 360ms、选中 140ms 放大 1.08 + 描边、保存冲走 320ms、气泡漂浮 4.0~5.2s。
5. 手势：拖拽主体 ±360° 旋转、松手 600ms 内回正 ±8°、切换形状 180° 过渡、旋转不改字段、不切焦点组。
6. 系统「移除动态效果」开启后：仅一次性淡入、无漂浮、无震动。
7. 低帧率降级：连续 2 秒 <30fps 自动降级并只提示一次。
8. 「很费力」轻震动生效，且在设置内关闭后不再震动。
9. TalkBack：气泡播报「形状，光滑，未选中」并可双击选中；拦截时播报缺项；快捷条播报当前姿势与场景。
10. 系统字体 200%：气泡可换行、页面可滚动、保存键固定可见、文字不截断不重叠。
11. 色弱：选中态不单靠颜色（描边 + 字重 + 放大三重变化）；颜色选项均带文字。
12. 触控热区：气泡 ≥48dp 且相邻不重叠；右上角模式切换 48dp。
13. SAF 导出：系统文件选择器可另存、可取消；取消或写入失败提示「导出未完成」且 `cacheDir` 无残留；CSV 用表格软件打开中文不乱码；JSON 可读。
14. 导出一致性：人工抽查导出文件与界面字段逐项一致（形状/颜色/异常特征/顺畅度/时长/感受/姿势/脚凳/场景/自定义场景/备注）。
15. 桌面快捷方式：长按图标出现「记一笔」；独立快捷方式可 pin 到桌面；两者均直达记录器；保存后返回栈顶层为时间线。
16. 分享竖图：1080×1920 PNG；默认无备注、无自定义场景、时刻为「上午/下午」；勾选「显示备注」后含备注（≤3 行）；无二维码/链接/活动信息；仅经系统分享面板交付。
17. 数据库加密：真机取 `databases/` 文件检索明文枚举名与备注文本，均不可见；`cipher_mode` 与预期一致；`loadLibrary("sqlcipher")` 失败时走退化路径且功能不降级。
18. 回收站：删除后 5 秒内撤销恢复原 id；超时后进回收站；满 7×24h 启动自动清理；清空与撤回后重启仍为空（清空后重启应直接进时间线空态并保留隐私同意与设置，**不得**出现「数据无法读取」；撤回后重启应回到同意页，重新同意后可正常记录）。
19. 生命周期：记录中杀进程 → 草稿恢复弹窗可继续/丢弃；切后台恢复动效停在稳定态。
20. 时间：系统时间调快/调回后，已保存记录不重排；补记昨天后日历与分组正确。

## Risks / Trade-offs

| 风险 | 影响 | 缓解 |
|---|---|---|
| Compose 全家桶与 SQLCipher 未在本地缓存，首次构建需下载 | 离线或网络受限时构建失败 | 批次 1 首条任务先跑 `:app:assembleDebug` 验证依赖解析；仓库只用 `google()` + `mavenCentral()`（均已核验 200）；不写死 `repo1.maven.org` |
| SQLCipher native 库加载失败 / 依赖不可解析 | 加密不可用 | 退化等价方案（Keystore AES-GCM 字段加密 + 枚举令牌化），`SqlSession`/`JournalStore` 接口不变；`cipher_mode` 记录实际路径 |
| 无 AVD / 无真机 | 交互、视觉、手势、无障碍、SAF、快捷方式无法自动验 | 逻辑全部下沉到纯 JVM；三条自动命令 + 20 条人工确认清单；不声称未跑项通过 |
| 违禁词误伤固定文案（免责声明含「诊断/治疗」、「满足正常」含「正常」） | 冒烟脚本假阳性 | 句级白名单 + 单测双向断言（白名单 0 命中 + 注入句必命中） |
| 批次 3 承载全部 UI 页面（主文件 `RecorderScreen.kt` + 同批新建页面文件） | 单批工作量偏大 | M 档限定 3 批；若要求「每批严格单文件」，建议升 L 拆为 5 批（记录器 / 列表模式 / 时间线与日历 / 统计与设置 / 导出与竖图） |
| 图形与动效观感（7 形状 × 8 色调 × 4 动作 × 5 表情）由代码自绘 | 观感风险与返工 | 状态 → 渲染映射先行且可单测；路径细节可迭代，v1.0 达标线为可辨认、圆润、去写实 |
| 「5 分钟防重」与「幂等」边界易写错 | 产生重复记录或丢记录 | `SaveGuard` 纯函数 + 注入时钟；单测覆盖窗口 4:59 / 5:01 与连点 5 次 |
| 分享竖图缺少设计模板 | 版式需自拟 | 代码内置中性版式（白底、居中主体、无 logo、无外链），参数集中在 `ShareCardLayout`，模板到位后只改参数表 |
| 权限与备份被误加 | 合规红线 | `scripts/smoke.sh` 静态断言 + Manifest 评审；`allowBackup=false` 与备份规则文件同时在断言内 |

## 未解问题

- **OQ-1（推断，待确认）**：防重弹窗「改上一条」的写入语义。推断为「不新增记录，转入上一条 `SAVED` 记录的编辑态，保存后更新该条（`version+1`）」，依据是 B.8 三选一选项字面与 FR-18 的编辑能力。若否决：改为「用当前输入覆盖上一条记录」或直接去掉该选项，影响 `SaveGuard` 与 `recorder` 的防重分支。
- **OQ-2（推断，待确认）**：应用标识。暂用 `applicationId` / `namespace` = `com.poopjournal.app`，应用名「便便日记」（PRD 标注为暂定名，正式命名待定）。若变更：影响 Manifest、`FileProvider` authority、快捷方式 ID、导出文件名。
- **OQ-3（推断，待确认）**：匿名统计的本地与传输形态。推断为「队列文件 `filesDir/analytics-queue.jsonl`（JSONL，每行一个事件）+ `BuildConfig.ANALYTICS_ENDPOINT` 控制装配 + 配置非空时 `HttpSink` 逐行 POST JSON」。依据是已定口径 3（可插拔接口、未配置端点不发请求、队列 200 条 / 7 天）。若否决：只替换 `AnalyticsSink` 实现与队列序列化，不影响领域口径与统计页。
- 依赖项（非推断）：分享竖图的视觉模板与安全区规范未由设计产出，本期以 `ShareCardLayout` 代码版式占位；图形卡通尺度需人工确认（清单第 3 项）。

## 明确不做 / 不动清单

**不做**：后端与账号、云同步、活动页 / 流量券 / 外链 / 二维码 / 自动发布、提醒推送、拍照与语音、定位、第三方统计或广告 SDK、平板与折叠屏专属布局、诊断与疗效宣称、跨端（iOS / Web / 小程序）。

**不动**：`docs/PRD-便便日记-v1.0.md`（需求真源，只读）、`openspec/AGENTS.md`、`openspec/config.yaml`、`openspec/changes/archive/**`（已归档变更）、`.workbuddy/**`、`.codebuddy/skills/openspec-*`（上游会覆盖）；不修改本变更目录之外的任何 `openspec/` 文件。不提交 `local.properties`、不上传任何密钥或签名文件。
