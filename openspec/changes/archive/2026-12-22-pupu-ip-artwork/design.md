# 设计：噗噗 IP 形象贴图化（pupu-ip-artwork）

## Context

- **现状**：`ui/PoopCanvas.kt`（1679 行）用 Canvas 手绘 7 形状 / 9 表情 / 4 顺畅度服饰 / 5 感受道具 / 4 异常标记；风格是「椭圆 + 2–3 色标渐变 + 等宽描边」的几何贴纸，与 `docs/ip/` 的果冻质感插画（柔光渐变、体积光影、手绘墨线、大眼双高光）差距明显，用户真机走查确认「差很远」。
- **上一轮约束**：`redesign-poop-journal-ui` 定下「零位图」——`ui/` 禁用 `painterResource(` / `Image(` / `BitmapFactory`；`res/` 不得出现位图/字体；`scripts/smoke_static.py` 对应两条断言在守。
- **已定口径（用户 2026-12-22 拍板）**：
  1. **解除「零位图」约束**（允许 `res/` 放位图 + `ui/` 使用位图 API）；
  2. **整套资源由我（生成式图像工具）批量生成**；
  3. **组合范围维持全组合**（7 形状 × 8 颜色 × 9 表情 + 服饰道具）。
- **可用的设计稿素材**：`docs/ip/ref-噗噗-基础形态.png`（身份基准）、`01`–`05`（设定卡 / 三视图 / 9 表情页 / 日常动作 / 主海报）、`06`–`10`（换装效果图，属生成效果图而非 App 真实渲染）。`docs/ip/03-噗噗表情页.png` 提供 9 表情（含腮红/汗滴/用力线），`07` 提供 4 套顺畅度服饰，`08` 提供 5 套感受道具，`09` 提供 6 个颜色变体与异常贴纸样式。

## Goals / Non-Goals

**Goals**

- 记录器中心主体、时间线缩略图、分享竖图三处，都用**同一套设计稿同款分层贴图**渲染，观感对齐 `docs/ip/` 的噗噗 IP。
- 全组合不降级：7 形状 × 8 色调 × 9 表情 × 4 顺畅度 × 5 感受 × 4 异常标记 仍可自由组合、即时切换。
- 资源可复现：`tools/ip_art/build_assets.py` 能从 `tools/ip_art/raw/` 一键重建 80 张 WebP。
- 一次交互/布局/数据口径都不改；既有测试与静态断言（改写后的）全部通过。

**Non-Goals**

- 不改 `App 内所有其他插画`（空态、同意页、图标仍走既有 Canvas 自绘，`Icons.kt` 不动）。
- 不做运行时 AI 生成 / 网络下载资源；资源随 APK 打包。
- 不改 `domain/`、数据层、`RenderSpec` 结构、动效参数（`Motion.kt`）、B.3 固定尺寸。
- 不引入第三方图片库（Glide/Coil/Lottie 等）；只用 `androidx.compose.ui.res.imageResource` 与 `BitmapFactory`。

## Decisions

### D1 分层贴图，而非预烘焙整图

- 若按全组合预烘焙：7 × 8 × 9 × 4 × 5 ≈ 10 万张，不可行。
- 采用**分层合成**，共 **80 张**：

| 图层 | 命名（`res/drawable-nodpi/pupu_*.webp`，平铺） | 数量 | 内容 |
|---|---|---|---|
| 主体 | `pupu_body_<shape>_<tone>.webp` | 7 × 8 = 56 | 轮廓 + 果冻体积光影 + 高光 + 豆豆手脚（水样无手脚）；**无五官、无嫩芽、无服饰** |
| 表情 | `pupu_face_<expr>.webp` | 9 | 眼睛/眉/嘴/腮红/汗滴/用力线（透明底叠加层，含 9 种：laugh / grin / smile / soft_smile / calm / tense / uneasy / frown / eyes_shut） |
| 顺畅度服饰 | `pupu_outfit_easy.webp`（皇冠）、`pupu_outfit_smooth.webp`（围巾）、`pupu_outfit_effortful.webp`（头带）、`pupu_outfit_hot_headband.webp`（热头带）、`pupu_outfit_dumbbell.webp`（哑铃，左右各画一次） | 5 | 07 设计同款 |
| 感受道具 | `pupu_prop_relieved_rainbow.webp`、`pupu_prop_satisfied_thumb.webp`、`pupu_prop_neutral_sprout.webp`、`pupu_prop_incomplete_tissue.webp`、`pupu_prop_unwell_patch.webp`（退热贴）、`pupu_prop_unwell_bag.webp`（暖水袋） | 6 | 08 设计同款 |
| 异常标记 | `pupu_marker_mucus.webp`、`pupu_marker_blood.webp`、`pupu_marker_undigested.webp`、`pupu_marker_oily.webp` | 4 | 09 设计同款贴纸 |

- 形状键：`lumps / lumpy / cracked / smooth / soft_blob / mushy / watery`。
- 色调控件键：`brown / dark_brown / yellow / green / black_tarry / red / pale / other`。
- 全部小写 snake，**不得**出现清单之外的 `.webp`（smoke 断言数量 = 80 且文件名集合相等）。

### D2 画布与透明底规范

- 每张 **768 × 768 px**、ARGB、透明底（`drawable-nodpi` 不做密度缩放，运行时按 dp 缩放绘制）。
- 主体层：角色（含手脚）**水平居中**，宽度占画布 84%（水样/糊状占 88%），底部基线对齐到画布 92% 高度处；同一形状 8 色**几何完全一致**（只改颜色不动 alpha）。
- 表情层：以「光滑」主体为基准绘制在 768 画布上的**同一位置**；其它形状靠 D5 锚点（偏移 + 缩放）贴合。
- 服饰/道具/标记：以各自用途的天然锚点（顶部/颈部/额头/左右手/画布中心/四周）绘制；锚点常量见 D5/D6。

### D3 资源生产管线（`tools/ip_art/`）

1. `tools/ip_art/raw/` 存 AI 产出的源图（奶油底 PNG）与裁切中间件：`body_<shape>.png`（7 张中性棕）、`face_<expr>.png`（9 张）、`outfit_*.png`（5）、`prop_*.png`（6）、`marker_*.png`（4）。
2. `tools/ip_art/build_assets.py`（Python3 + Pillow，macOS 本机可跑）：
   - **去背**：与探针同法——取画布角点众数色为奶油底，`|R−bgR|+|G−bgG|+|B−bgB| < 40` 且与边界连通的像素置 alpha=0，边界环按色差做 0–1 渐变；
   - **归一化**：连通域取最大主体 → bbox → 按 D2 规则缩放居中进 768×768 → 导出；
   - **8 色重着色**：对 `body_<shape>.png` 逐像素在 HSV 空间按 `Palette.tintLight`（`Palette.kt`）的 8 个目标色做「保持明度/结构、改色相与饱和度」的映射（`BROWN` 为主图基准；`GREEN/YELLOW/RED/PALE/BLACK_TARRY/OTHER/DARK_BROWN` 由同一主图生成，alpha 通道逐字节不变）；
   - **导出**：`res/drawable-nodpi/pupu_*.webp`（quality 90，lossless=false，alpha 保留；Android res 不允许 `drawable-nodpi/` 下再有子目录，故 80 张平铺，文件名前缀 `pupu_` 即分组），并打印 80 行的清单与尺寸自检。
3. **AI 生成步骤**（不进脚本，属于创作工序）：用生成式图像工具，以 `docs/ip/ref-噗噗-基础形态.png` + `03-噗噗表情页.png` 为参考生成 7 张形状中性底图（无五官无配饰）；表情/服饰/道具/标记优先直接从 `03/07/08/09` 裁切抠图，缺的用生成补齐。
4. 重跑一致性：脚本幂等，输入相同则输出文件名/尺寸/alpha 结构一致。

### D4 8 个色调值来源

- 以 `ui/design/Palette.kt` 的 `tintLight` 为准：
  `BROWN #A9683F`、`DARK_BROWN #7A4B28`、`YELLOW #D8A21E`、`GREEN #6F9A3C`、`BLACK_TARRY #3F3A36`、`RED #C0504A`、`PALE #CBBFAF`、`OTHER #9A8C7D`。
- 深色主题下角色**沿用同一套贴图**（IP 配色固定），背景/卡片/文字仍走深浅两套 token。原「8 色调 × 2 主题的 tint 对比度 ≥ 3:1」单测保留（`DesignTokenTest` 不动）。

### D5 表情层：统一 9 张 + 7 组形状锚点

- `ui/design/PupuArtMap.kt` 中定义纯 Kotlin 常量：

```kotlin
data class FaceAnchor(val dx: Float, val dy: Float, val scale: Float) // 相对画布中心与主体宽度（0..1）
object PupuAnchors {
    val face: Map<ShapeGlyph, FaceAnchor> = ... // 7 条，全部齐全
    val top: Map<ShapeGlyph, Float> = ...       // 皇冠/嫩芽锚点（相对画布中心 y 偏移）
    val neck: Map<ShapeGlyph, Float> = ...      // 围巾锚点
    val forehead: Map<ShapeGlyph, Float> = ...  // 头带 / 退热贴锚点
    val handLeft/HandRight: Map<ShapeGlyph, Pair<Float, Float>> = ... // 哑铃/大拇指
    val belly: Map<ShapeGlyph, Pair<Float, Float>> = ...              // 纸卷 / 暖水袋
}
```

- 初值由脚本按各形状主体 bbox 自动推导，再按 `07/08/10` 设计稿人工微调后写死；`PupuArtMapTest` 断言 7 形状锚点齐全、`scale ∈ [0.4, 1.2]`、变换后落在画布内。
- **备选（不触发）**：若真机验收发现统一表情层在某个形状（如 `WATERY`、`LUMPS`）上观感不贴合，则升级为「7 形状 × 9 表情 = 63 张小图层」（资源总数 80 → 134），锚点表改为见 D6 的 `faceRes(shape, expr)` 双键；该升级只影响资源清单与映射，不改架构。

### D6 叠层顺序与 `RenderSpec → 贴图` 推导

`drawCharacter` 按下表自下而上（`RenderSpec` 不新增字段）：

| 顺序 | 图层 | 推导 |
|---|---|---|
| ① | 地面椭圆阴影 | Canvas 保留（既有） |
| ② | 身后道具 | `expression == LAUGH` → `pupu_prop_relieved_rainbow`（画在主体后面） |
| ③ | 主体 | `shapeKey ?: 占位` × `tint ?: null`；`tint == null`（选了形状未选颜色）时用 `pupu_body_<shape>_pale.webp` 以 **alpha 0.45** 淡态呈现 |
| ④ | 表情（脸层） | `spec.expression` → 9 张之一，按 `PupuAnchors.face[shape]` 的 `dx, dy, scale` 变换叠加；`WATERY` 仍叠加（设计里水样也有小眼睛） |
| ⑤ | 顺畅度服饰 | `spec.action`（`Ease?`）：`EASY` → 皇冠 + 2 颗小星（星仍由 Canvas `drawEffects` 画）；`SMOOTH` → 围巾；`EFFORTFUL` → 头带；`VERY_EFFORTFUL` → 热头带 + 左右手哑铃（`WATERY` 无手，不画哑铃）。`action == null` 不画服饰 |
| ⑥ | 感受道具 | `spec.expression` 唯一决定 feeling：`LAUGH→rainbow(已在②)`、`SMILE→thumb`、`CALM→sprout`、`UNEASY→tissue`、`TENSE→patch + bag`；其余 4 个 ease 默认表情 `GRIN/SOFT_SMILE/FROWN/EYES_SHUT` 不画感受道具（与现行一致） |
| ⑦ | 异常标记 | `spec.markerDecorations`（`Marker`）→ `pupu_marker_*.webp` 按 4 个固定位置（左上/右上/左下/右下）贴 |
| ⑧ | 顺畅度动效 | 既有 `drawEffects`（星星/汗滴/动线/抖动）保持 Canvas，不动 |

- **为什么用 `expression` 推 feel**：`Render.defaultExpression(ease)` 的 4 个值（`GRIN/SOFT_SMILE/FROWN/EYES_SHUT`）与 `Render.expressionFor(feeling)` 的 5 个值（`LAUGH/SMILE/CALM/UNEASY/TENSE`）**互不相交**（已核对 `Render.kt`），所以 `RenderSpec.expression` 唯一可判 feeling，无需改 `RenderSpec` 结构。
- 旋转（`rotationDeg`）、上浮/弹性/轻弹/抖动（`pulse` 位移）继续作用在整层内容上（现有 `rotate` 包裹不变）；`REDUCED`/`DEGRADED` 下 `still=true` 逻辑不变（位移归零）。
- 删除 `PoopCanvas.kt` 中旧手绘实现：`drawShape` / `fillVolume` / `fillBall` / `drawShading` / `drawHighlight` / `drawLimbs` / `drawExpression` / `drawOutfit`（含 `drawCrown`/`drawScarf`/`drawHeadband`/`drawDumbbells`/`drawThumbsUp`/`drawSprout`/`drawTissueRoll`/`drawCoolingPatch`/`drawHotWaterBag`/`drawRainbowBack`）/ `topFactor`/`bottomFactor`/`halfWidthFactor` 及仅服务于它们的 `ovalPath`/`mix`/`SHADE`。**保留**：`PoopCanvas` 入口签名、`drawPlaceholder`、`drawGlyph`、`RecorderStage`、`drawStageDecor`、`drawMarkers`→改贴图、`drawEffects` 及其辅助（`drawStar` 等）。`RecorderArt.kt`（`ShapeGlyph`/`ExpressionGlyph`/`ArtProp` 与 `RecorderArt` 映射）**一行不动**（`RecorderArtTest` 断言照旧）。

### D7 贴图加载层（`ui/art/PupuSprites.kt`）

- `@Composable fun rememberPupuSprites(spec: RenderSpec): PupuSpriteSet`：用 `ImageBitmap.imageResource(R.drawable.xxx)`（`ui/art/` 内允许），返回本次需要绘制的一组 `ImageBitmap?`（body/face/outfit1/outfit2/prop1/prop2/markers）。
   - 内部按 `shapeKey`、`tint`、`expression`、`action`、`markerDecorations` 直接映射；未涉及的层返回 null。
- `fun loadPupuSprite(context: Context, @DrawableRes res: Int): ImageBitmap`：`BitmapFactory.decodeResource(...).asImageBitmap()`，供 `ShareCardRenderer` / `drawSharePoop` 的离屏 `DrawScope` 用（可带 `LruCache` 或按 record 缓存）。
- `PoopCanvas` 改为接收 `PupuSpriteSet`（由外部 `RecorderStage` 或 `PoopCanvas` 自己调 `rememberPupuSprites` 获取）；`drawSharePoop(spec, center, side, sprites)` 新签名，`ShareCardRenderer.draw` 里用 `loadPupuSprite` 组好 `PupuSpriteSet` 传入。
- 绘制用 `drawImage(image, dstOffset = IntOffset, dstSize = IntSize, filterQuality = FilterQuality.High)`；表情层缩放时用 `withTransform`/`scale` 或直接算 dst 矩形。
- **位图 API 收敛**：只有 `ui/art/PupuSprites.kt` 允许出现 `imageResource(`、`BitmapFactory`、`painterResource(`、`Image(`。

### D8 缩略图与分享图

- `ShapeThumb(shape, tone, size)`：用 `pupu_body_<shape>_<tone>.webp` 以 `contentScale` 缩放入 `size.dp` 方形（`tone == null` 时用 pale 淡态）；不再走旧 Canvas `drawShape`。
- 分享图 `ShareCardRenderer`：中心主体调用新 `drawSharePoop`，贴图与记录器完全同一套（含表情/服饰/道具/标记，静态档）。
- 其他页面（时间线概览卡、统计、日历）不涉及角色主体，不改。

### D9 断言与测试改写

`scripts/smoke_static.py`：

1. 原「res/ 不得引入位图或字体资产」→ 改为：
   - 允许的位图仅 `res/drawable-nodpi/` 下平铺的 `pupu_*.webp`（80 张）；
   - 其它目录出现任何位图/字体 → 失败；字体全仓仍禁止；
   - `pupu/` 下文件数 == 80，文件名集合 == 代码内声明的 80 个键（`PupuArtMap` 的枚举/常量导出的清单，或由测试侧常量比对）。
2. 原「`ui/` 不得使用 `painterResource(`/`Image(`/`BitmapFactory`」→ 改为：
   - 仅 `ui/art/PupuSprites.kt` 可调用上述位图 API（外加 `imageResource(`）；
   - 其余 `ui/**` 文件出现任一位图 API → 失败。
3. 其余 49 项既有断言保持不动（`ui/` 无 `Color(0x`、`ui/design/` 无 `import android.`、依赖条目数不变、新增文案双写等）。

新增 JVM 单测 `app/src/test/java/com/poopjournal/PupuArtMapTest.kt`（纯 Kotlin，不 import android）：

- 主体键：7 形状 × 8 色调 = 56 个不重复 `bodyKey(shape, tone)`，与命名规则一致；
- 表情键 9 个、服饰键 5 个、道具键 6 个、标记键 4 个，合计 80；
- `ease → outfitKey` 穷尽 4 项（`null → 空`）；
- `expression → propKey` 穷尽 9 项（`LAUGH → rainbow`、`SMILE → thumb`、`CALM → sprout`、`UNEASY → tissue`、`TENSE → patch+bag`，其余 4 个 → 空）；
- `PupuAnchors`：face 7 条齐全、`scale∈[0.4,1.2]`、变换后表情层落在 768 画布内；top/neck/forehead/hand/belly 各 7 条齐全且在画布内。

既有测试类（`RecorderArtTest`、`DesignTokenTest` 等）一行不改、必须全绿。

### D10 真机视觉验收清单（写入 `screenshots.md`）

1. 记录器占位首帧（未选形状）；2. 形状组换到各形状（至少 `LUMPS / LUMPY / CRACKED / SMOOTH / SOFT_BLOB / MUSHY / WATERY` 7 张）；3. 颜色组 8 色调（8 张或拼图）；4. 顺畅度 4 档（4 张：皇冠/围巾/头带/热头带+哑铃）；5. 感受 5 档（5 张：彩虹/大拇指/嫩芽/纸卷/退热贴+暖水袋）；6. 异常标记（1 张）；7. 深色模式（1 张）；8. 简洁列表模式（1 张，无主体）；9. 时间线卡片缩略图（1 张）；10. 分享竖图（1 张）。
每张对照 `docs/ip/` 设计稿写「结论 + 备注」；结论只能是「通过 / 通过（含待人工确认） / 失败」。

## Risks / Trade-offs

| 风险 | 影响 | 缓解 |
|---|---|---|
| AI 生成 7 张形状中性底图风格不统一 | 7 个形状像 7 个角色 | 固定同一参考图 + 同一 prompt 模板；同一 768 画布/居中规则；逐个人工挑图；不达标就重生成该形状 |
| 8 色重着色后与设计稿色感有偏差（尤其 `BLACK_TARRY`、`PALE`） | 颜色不贴设计 | 以 `Palette.tintLight` 为基准；逐个色相/饱和度人工复核，必要时对单色手调 LUT 参数；真机 8 色截图逐张确认 |
| 统一表情层在异形形状上错位/不贴 | 个别形状表情怪 | 锚点可微调（纯常量）；D5 备选升级到 7×9 张；真机逐形状确认 |
| 贴图资源体积增大 APK | 包体增大 | 768×768 WebP quality 90，预计 80 张共 2–4MB；构建后记录实测体积 |
| 删除旧手绘代码误删被复用的函数 | 编译失败/行为回退 | 保留 `PoopCanvas` 入口签名、`RecorderStage`、`drawPlaceholder`、`drawStageEffects`、`drawEffects`；`RecorderArtTest` 不动；每批 `assembleDebug + testDebugUnitTest` 全绿再走下一批 |
| 分享图 `ShareCardRenderer` 拿不到 Compose 资源 | 分享图没图或崩 | `ui/art` 提供 `loadPupuSprite(context, res)`（`BitmapFactory`）；`ShareCardRenderer` 已持有 `context` |
| 静态断言与老规则冲突 | smoke 失败 | 明确改写这两条（D9），其余 49 项不动；改写在同批完成并跑 `bash scripts/smoke.sh` |