# feat: 记录页噗噗 IP 形象「贴图化」——用设计稿同款图层渲染，对齐 IP 设定

## Why

真机走查反馈「记录页面的便便和设计的 IP 差很远」。核对源码与设计稿（`docs/ip/`、`docs/IP形象设计-噗噗.md`）后确认这不是调参问题：

1. **设计稿是生成式插画**：柔光渐变、果冻体积光影、手绘感墨线、水汪汪大眼与腮红、豆豆手脚、S 形卷尖（`docs/ip/01`–`10`）。
2. **现行实现是另一套画法**：`PoopCanvas.kt`（1679 行）用 `ovalPath` 标准椭圆 + 2–3 色标线性/径向渐变 + 统一 3dp 墨线 + 圆/弧/条几何拼出五官与服饰道具；与设计稿是「两套画」，且 `docs/IP形象设计-噗噗.md` 第 8 节把 06–10 的生成效果图误标为「App 内真实渲染」。
3. **上一轮硬约束锁死了路**：`redesign-poop-journal-ui` 定下「零位图」——`ui/` 禁用 `painterResource(` / `Image(` / `BitmapFactory`，`res/` 不得引入位图或字体，`scripts/smoke_static.py` 有两条断言守着。

用户已拍板三项口径（2026-12-22）：**解除「零位图」约束**；**整套资源由我（生成式工具）批量生成**；**组合范围维持全组合（7 形状 × 8 颜色 × 9 表情 + 服饰道具）**。

## What Changes

- 新增资源管线 `tools/ip_art/build_assets.py` + 原始素材 `tools/ip_art/raw/`：去背（flood-fill + 边缘 alpha）→ 画布归一化（768×768 透明底）→ 8 色调重着色 → 导出 WebP。
- 新增 `app/src/main/res/drawable-nodpi/` 下平铺的 `pupu_*.webp` 共 **80 张**分层 WebP：
  - 主体层 56 = 7 形状 × 8 色调（`pupu_body_<shape>_<tone>.webp`，含轮廓/果冻光影/高光/豆豆手脚，无五官无配饰）
  - 表情层 9（`pupu_face_<expr>.webp`，含眼/眉/嘴/腮红/汗滴/用力线，透明底）
  - 顺畅度服饰 5（皇冠 / 围巾 / 头带 / 热头带 / 哑铃）
  - 便后感受道具 6（彩虹 / 大拇指 / 嫩芽 / 纸卷 / 退热贴 / 暖水袋）
  - 异常标记 4（粘液 / 血丝 / 未消化 / 油脂）
- 新增纯 Kotlin 映射与锚点表 `ui/design/PupuArtMap.kt`（资源键、7 形状 `FaceAnchor`、`expression → feeling → prop`、`ease → outfit`，无 android import，供 JVM 单测断言）。
- 新增 Android 加载层 `ui/art/PupuSprites.kt`（`rememberPupuSprites(...)` 用 `imageResource` 加载；`loadPupuSprite(context, res)` 用 `BitmapFactory` 供分享图离屏渲染）。**位图 API 调用收敛到 `ui/art/` 一处**。
- 改造 `PoopCanvas.kt`：`drawCharacter` 由「Canvas 手绘主体/五官/服饰/道具」改为「贴图叠层」（身后道具 → 主体 → 表情[按形状锚点] → 服饰 → 感受道具 → 标记 → 既有 Canvas 动效）；删除旧的 `drawShape` / `drawLimbs` / `drawExpression` / `drawOutfit` / `drawRainbowBack` 等手绘画法；占位引导态、舞台装饰、`drawEffects` 保留不变。
- `ShapeThumb`（36/32dp 缩略）与 `drawSharePoop` / `ShareCardRenderer`（分享竖图）改为同一套贴图，保证三处一致。
- 改写 `scripts/smoke_static.py` 的两条「零位图」断言：位图只允许 `res/drawable-nodpi/` 下平铺的 `pupu_*.webp` 且清单数量=80；位图 API 只允许 `ui/art/` 调用；字体仍禁止。新增 `PupuArtMapTest`（纯 JVM）。
- 更新 `docs/IP形象设计-噗噗.md` 第 8 节（把「App 内真实渲染」改为真实落地口径 + 贴图管线说明）与 README 资源索引。

**不改**：`domain/` 全部（含 `Render.kt`、`Motion.kt`、`Enums.kt`）、数据层与 schema、`RecorderArt.kt` 既有映射函数与 `RecorderArtTest` 断言、`RecorderScreen.kt` / `BubbleTrack.kt` 交互与布局、`app/build.gradle.kts` 依赖、附录 B.3 固定尺寸与 B.6 动效参数。

## Capabilities

### New Capabilities

- `pupu-ip-artwork`: 记录器噗噗 IP 的分层贴图资源规范（命名/清单/画布/透明底）、资源生产管线（去背/重着色/归一化/可复现）、按 `RenderSpec` 的贴图叠层绘制规则、7 形状表情锚点表、缩略图与分享图复用、静态断言与单测、真机视觉验收。

### Modified Capabilities

- `ui-design-system`: 修改「记录器艺术规范与视觉映射」——主体/表情/服饰/道具由「代码绘制」改为「`res/drawable-nodpi/pupu_*.webp` 分层贴图绘制」，舞台装饰/占位/动效仍可代码绘制；其余条款不变。
- `ui-page-redesign`: 修改「视觉改造不改功能（回归护栏）」的验收场景——静态断言由「无位图/字体资产、`ui/` 无位图调用」改为新规则（位图仅限 `pupu/` 目录与 `ui/art/` 加载器）；功能回归护栏本身不变。

## Impact

- **新增**：`tools/ip_art/`（脚本 + raw 素材）、`app/src/main/res/drawable-nodpi/pupu_*.webp`（80 张，平铺）、`ui/design/PupuArtMap.kt`、`ui/art/PupuSprites.kt`、`app/src/test/java/com/poopjournal/PupuArtMapTest.kt`、`openspec/changes/pupu-ip-artwork/screenshots.md`。
- **修改**：`ui/PoopCanvas.kt`（主体画法换贴图 + 删除旧手绘代码）、`ui/ShareCardRenderer` 调用点（`data/ShareCardRenderer.kt` 传入贴图加载器）、`scripts/smoke_static.py`（2 条断言改写 + 资产清单断言）、`docs/IP形象设计-噗噗.md`（第 8 节）、`docs/README` 资源索引（`README.md` 文档索引如涉及）。
- **不动**：`domain/`、`data/` 其余、`ui/RecorderScreen.kt`、`ui/BubbleTrack.kt`、`ui/ListRecorderScreen.kt`、`app/build.gradle.kts`、`openspec/specs/` 其余主规格。
- **验收门槛**：`:app:assembleDebug`、`:app:testDebugUnitTest`（既有 32 个测试类保持全绿 + 新增 `PupuArtMapTest`）、`bash scripts/smoke.sh` 输出 `SMOKE OK`、真机截图回归（7 形状 / 8 色调 / 9 表情 / 4 服饰 / 5 道具 / 标记 / 缩略 / 分享图）并写入 `screenshots.md`。
- **风险**：资源由生成式工具产出，跨图一致性（同一形状不同表情、同形状 8 色轮廓一致）需靠「先定中性底图 + 重着色 + 统一锚点」与人工挑图把关；真机视觉验收依赖人工逐项确认。