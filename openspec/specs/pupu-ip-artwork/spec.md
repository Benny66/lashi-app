# pupu-ip-artwork Specification

## Purpose

TBD - created by archiving change pupu-ip-artwork. Update Purpose after archive.

## Requirements

### Requirement: 噗噗分层贴图资源清单与命名

应用 SHALL 在 `app/src/main/res/drawable-nodpi/` 提供噗噗（Pupu）IP 的全套分层贴图（平铺为 `pupu_*.webp`；Android res 不支持嵌套子目录），共 80 张 `.webp`，命名 MUST 为全小写 snake 且符合下列清单，MUST NOT 出现未登记文件：主体 56 张 `pupu_body_<shape>_<tone>.webp`（7 形状 `lumps/lumpy/cracked/smooth/soft_blob/mushy/watery` × 8 色调 `brown/dark_brown/yellow/green/black_tarry/red/pale/other`）、表情 9 张 `pupu_face_<expr>.webp`（`laugh/grin/smile/soft_smile/calm/tense/uneasy/frown/eyes_shut`）、顺畅度服饰 5 张 `pupu_outfit_easy.webp` / `pupu_outfit_smooth.webp` / `pupu_outfit_effortful.webp` / `pupu_outfit_hot_headband.webp` / `pupu_outfit_dumbbell.webp`、感受道具 6 张 `pupu_prop_relieved_rainbow.webp` / `pupu_prop_satisfied_thumb.webp` / `pupu_prop_neutral_sprout.webp` / `pupu_prop_incomplete_tissue.webp` / `pupu_prop_unwell_patch.webp` / `pupu_prop_unwell_bag.webp`、异常标记 4 张 `pupu_marker_mucus.webp` / `pupu_marker_blood.webp` / `pupu_marker_undigested.webp` / `pupu_marker_oily.webp`。每张 MUST 为 768×768 px、透明底、ARGB 的 WebP；同一形状的 8 张主体 MUST 几何一致（alpha 通道逐字节相同），主体层 MUST NOT 含五官、嫩芽或服饰。

#### Scenario: 资源目录清单与命名完全匹配

- **WHEN** 列出 `app/src/main/res/drawable-nodpi/` 下全部 `pupu_*.webp` 文件并与规范清单比对
- **THEN** 文件总数等于 80，文件名集合与清单逐一相等，扩展名全部为 `.webp`，无多余文件

#### Scenario: 同一形状的 8 张主体几何一致且均为标准画布

- **WHEN** 逐张读取 80 张图的尺寸与 `pupu_body_smooth_brown.webp` 等 8 张同形状主体的 alpha 通道
- **THEN** 每张尺寸均为 768×768，透明底存在，同一形状 8 张的 alpha 通道完全相同，仅 RGB 颜色不同

### Requirement: 资源生产管线可复现

项目 SHALL 提供 `tools/ip_art/build_assets.py` 与 `tools/ip_art/raw/` 源素材；运行该脚本 MUST 能从 `raw/` 重建全部 80 张 `res/drawable-nodpi/pupu_*.webp`（去背 → 归一化到 768×768 → 同形状 8 色调重着色 → WebP 导出），且 MUST 具有幂等性。8 个色调 MUST 以 `ui/design/Palette.kt` 的浅色 `tint`（`tintLight`）为基准生成，主体轮廓与光影结构 MUST 由同一张中性底图派生。

#### Scenario: 删除产物后重跑脚本能恢复全部资源

- **WHEN** 清空 `app/src/main/res/drawable-nodpi/pupu_*.webp` 后执行 `python3 tools/ip_art/build_assets.py`
- **THEN** 脚本退出码为 0，输出 80 个 `.webp` 文件名与规范清单完全一致，且打印每张的尺寸与 alpha 非空自检结果

### Requirement: 记录器按 RenderSpec 用贴图叠层绘制噗噗

记录器中心主体 SHALL 按 `RenderSpec` 以分层贴图合成，自下而上 MUST 为：地面阴影（Canvas）→ 身后道具（`expression == LAUGH` 时绘制 `pupu_prop_relieved_rainbow`）→ 主体（`shapeKey` × `tint`）→ 表情层（`expression`，按形状锚点变换）→ 顺畅度服饰（`action == EASY` 皇冠、`SMOOTH` 围巾、`EFFORTFUL` 头带、`VERY_EFFORTFUL` 热头带 + 左右手哑铃，`WATERY` 无手不画哑铃）→ 感受道具（`SMILE` 大拇指、`CALM` 嫩芽、`UNEASY` 纸卷、`TENSE` 退热贴 + 暖水袋）→ 异常标记贴图（`markerDecorations`）→ 既有 Canvas 动效。`tint == null`（已选形状未选颜色）时 MUST 以 `pupu_body_<shape>_pale.webp` 按 alpha 0.45 的淡态呈现。未选形状的虚线占位、舞台装饰与 `drawEffects` 动效 MUST 保持既有画法不变；记录器 MUST NOT 再用 Canvas 几何路径近似角色主体、五官、服饰与感受道具。

#### Scenario: 选形状与颜色后主体切换为对应贴图

- **WHEN** 记录器内依次选择「光滑」与「棕色」
- **THEN** 中心主体显示为 `pupu_body_smooth_brown.webp` 的贴图形象（含豆豆手脚与果冻光影），更换形状为「结块」后显示 `pupu_body_lumpy_brown.webp`，未选颜色时主体为淡态（alpha 0.45）

#### Scenario: 顺畅度与感受切换对应的服饰与道具贴图

- **WHEN** 选择顺畅度「轻松」再改选「很费力」，随后选择便后感受「腹部仍不适或疲惫」
- **THEN** 中心主体先显示皇冠贴图、改选后显示热头带并在左右手各显示一只哑铃；选择感受后表情层换为紧张表情、额头显示退热贴、身前显示暖水袋

#### Scenario: 异常特征以贴纸呈现且可多选叠加

- **WHEN** 在颜色组勾选异常特征「粘液」与「血丝或血块」
- **THEN** 主体四周分别叠加 `pupu_marker_mucus.webp` 与 `pupu_marker_blood.webp` 两张贴纸，取消勾选后对应贴纸消失

### Requirement: 7 形状表情锚点表

应用 SHALL 在纯 Kotlin 文件 `ui/design/PupuArtMap.kt` 定义 7 个形状的 `FaceAnchor(dx, dy, scale)` 与服饰/道具锚点常量（不 import `android.*`/`androidx.*`），供 9 张统一表情层按形状贴合；锚点 MUST 以 768 画布中心与主体宽度为基准、7 形状全部齐全、`scale ∈ [0.4, 1.2]` 且变换后的表情区域落在画布内。

#### Scenario: 7 形状 × 9 表情均可叠加且不越界

- **WHEN** 在记录器内对 7 个形状分别切换 9 种表情
- **THEN** 表情层按对应形状锚点缩放定位、无越界与崩溃，且 7 形状各有唯一锚点条目

### Requirement: 缩略图与分享竖图复用同一套贴图

时间线 / 回收站 / 示例卡中的形状缩略图（`ShapeThumb`，32–36dp）SHALL 使用 `pupu_body_<shape>_<tone>.webp` 缩放绘制；分享竖图（`ShareCardRenderer` → `drawSharePoop`）SHALL 使用与记录器相同的贴图叠层（主体 + 表情 + 服饰 + 感受道具 + 异常标记，静态档）。两处 MUST NOT 再使用旧 Canvas 手绘画法。

#### Scenario: 时间线卡片的缩略图与记录同形同色

- **WHEN** 保存一条「结块 · 绿色」的记录并返回时间线
- **THEN** 该记录卡片的缩略图为 `pupu_body_lumpy_green.webp` 的缩小图，形状与颜色和记录一致

#### Scenario: 分享竖图中心角色与记录器一致

- **WHEN** 对一条「光滑 · 棕色 · 顺畅 · 畅快轻松」的记录生成分享竖图
- **THEN** 竖图中心主体为同一套贴图合成结果（含表情、围巾与彩虹），与记录器呈现一致

### Requirement: 位图加载层收敛与静态断言改写

位图资源 API（`imageResource(` / `painterResource(` / `BitmapFactory` / `Image(`）MUST 只允许出现在 `ui/art/` 下的加载层，其余 `ui/**` 文件 MUST NOT 调用；`scripts/smoke_static.py` MUST 将「res 无位图」改写为「位图仅允许 `res/drawable-nodpi/` 下平铺的 `pupu_*.webp`，数量 = 80、文件名集合与清单一致，字体仍全仓禁止」，并将「ui 禁用位图 API」改写为上述收敛规则；其余既有静态断言 MUST 保持不变。新增纯 JVM 单测 `PupuArtMapTest` MUST 断言 80 个资源键、`ease → outfit` 与 `expression → prop` 的穷尽映射及 7 形状锚点表。

#### Scenario: 运行冒烟脚本全部通过

- **WHEN** 执行 `bash scripts/smoke.sh`
- **THEN** 退出码为 0 且输出 `SMOKE OK`；新增断言包含「pupu 目录 80 张 .webp」「`ui/art/` 之外无位图 API」「字体仍为 0」

#### Scenario: 多出未登记资源时断言失败

- **WHEN** 在 `res/drawable-nodpi/` 额外放入一张未在清单内的 `pupu_extra.webp`
- **THEN** `python3 scripts/smoke_static.py` 以非零退出码失败并指出该文件

### Requirement: 业务逻辑与既有映射零改动

本次贴图化 MUST NOT 改动 `domain/`（含 `Render.kt`、`Motion.kt`、`Enums.kt`）、数据层与 schema、`ui/design/RecorderArt.kt` 的既有映射函数与 `RecorderArtTest` 断言、记录器交互与布局（`RecorderScreen.kt` / `BubbleTrack.kt` / `ListRecorderScreen.kt`）、附录 B.3 固定尺寸与 B.6 动效参数表，且 MUST NOT 在 `app/build.gradle.kts` 新增依赖。

#### Scenario: 既有测试与依赖条目保持不变

- **WHEN** 执行 `./gradlew testDebugUnitTest` 并检查 `app/build.gradle.kts`
- **THEN** 既有测试类（含 `RecorderArtTest`、`DesignTokenTest`、`RenderMappingTest`、`MotionParamsTest`）全部通过且断言未被修改，`dependencies` 条目数与改动前一致

### Requirement: 真机视觉验收记录

本变更 MUST 在真机（adb 设备 `344e9023`）上完成截图回归并写入 `openspec/changes/pupu-ip-artwork/screenshots.md`：记录器占位、7 形状、8 色调、4 顺畅度服饰、5 感受道具、异常标记、深色模式、简洁列表模式、时间线缩略图、分享竖图，每项须给出「结论（通过 / 通过（含待人工确认） / 失败）+ 备注」并与 `docs/ip/` 设计稿对照。

#### Scenario: 截图记录覆盖全部验收项

- **WHEN** 打开 `openspec/changes/pupu-ip-artwork/screenshots.md`
- **THEN** 文件包含上述 10 类截图条目，每项含文件路径、设备、结论与对照设计稿的备注，且所有结论不为「失败」
