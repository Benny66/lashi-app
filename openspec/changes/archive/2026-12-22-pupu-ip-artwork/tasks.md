# 任务清单（pupu-ip-artwork）

> 3 批 / 20 条任务。每批主文件 1 个，**批内任务按依赖顺序**，每批结束必须 `:app:assembleDebug` + `testDebugUnitTest` 全绿。
> 通用命令前缀（`GW`）：`JAVA_HOME="$HOME/Library/Android/jdk/jdk-21.0.13.1+2/Contents/Home" ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew`
> Python：`/Users/shahao/miniconda/bin/python3`（已装 Pillow）。
> 真机：`ADB="$HOME/Library/Android/sdk/platform-tools/adb"`，设备 `344e9023`（Xiaomi 12S Pro / Android 15 / 1220×2712）。
> **禁令**：不引新依赖、不改 `domain/`、不改 `ui/design/RecorderArt.kt` 与 `RecorderArtTest`、不改 `RecorderScreen.kt` / `BubbleTrack.kt` 交互与布局、不改 `app/build.gradle.kts` 依赖、不 `pm clear` 设备上原有 `com.poopjournal.app`（用并行测试包 `com.poopjournal.app.iptest` 测）。

## 1. 批次 1 · 资源生产（主文件 `tools/ip_art/build_assets.py`）

- [x] 1.1 生成 7 张形状中性底图（`image_gen` / `image_edit`，以 `docs/ip/ref-噗噗-基础形态.png` + `docs/ip/03-噗噗表情页.png` 为风格参考）：`body_lumps / body_lumpy / body_cracked / body_smooth / body_soft_blob / body_mushy / body_watery`，要求：中性棕色、**无五官、无嫩芽、无服饰道具**、有豆豆手脚（水样除外）、奶油底、方形、角色居中；人工挑图确保 7 张同风格，落盘 `tools/ip_art/raw/body_<shape>.png`。
  验证：`ls tools/ip_art/raw/body_*.png` 7 张；逐张打开核对 7 张同风格且无五官。
- [x] 1.2 编写 `tools/ip_art/build_assets.py`：去背（角点众数取奶油底 + 边界连通 flood-fill + 边界环 alpha 渐变）→ 最大连通域 bbox → 归一化进 768×768（主体宽 0.84，水样/糊状 0.88，底边对齐 92% 高度）→ 8 色重着色（HSV：以 `Palette.tintLight` 8 值为目标、保持明度结构、alpha 逐字节不变）→ 导出 WebP（quality 90）到 `app/src/main/res/drawable-nodpi/`（平铺 `pupu_*.webp`）；带 `--selfcheck`（数量/尺寸/alpha/同形状 alpha 一致）。
  验证：`/Users/shahao/miniconda/bin/python3 tools/ip_art/build_assets.py --selfcheck` 退出码 0。
- [x] 1.3 用管线产出 56 张主体 `pupu_body_<shape>_<tone>.webp`（7×8）。
  验证：`ls app/src/main/res/drawable-nodpi/pupu_body_*.webp | wc -l` = 56；`--selfcheck` 报同形状 8 张 alpha 一致。
- [x] 1.4 产出 9 张表情脸层 `pupu_face_<expr>.webp`：从 `docs/ip/03-噗噗表情页.png` 9 格（大笑/开心/微笑/淡定/平静/紧张/不对劲/皱眉/用力）裁切并抠出五官透明层（眼白/眼线/瞳/高光/眉/嘴/舌/腮红/汗滴/用力线），归一化到 768 画布并与 `body_smooth` 对齐；抠不干净的用 `image_gen(transparent=true)` 补生成。
  验证：9 张文件存在、768×768、透明底；把 9 张脸层叠到 `pupu_body_smooth_brown.webp` 上生成拼图预览，与 `03-噗噗表情页.png` 肉眼一致。
- [x] 1.5 产出服饰 5 张（`pupu_outfit_easy/smooth/effortful/hot_headband/dumbbell.webp`）、感受道具 6 张（`pupu_prop_relieved_rainbow / satisfied_thumb / neutral_sprout / incomplete_tissue / unwell_patch / unwell_bag.webp`）、异常标记 4 张（`pupu_marker_mucus/blood/undigested/oily.webp`）：从 `07`/`08`/`09` 裁切或 `image_gen` 生成后抠图，统一 768 画布。
  验证：15 张文件存在、768×768、透明底；预览拼图核对与 07/08/09 一致。
- [x] 1.6 生成 7 形状锚点初值 `tools/ip_art/anchors.json`（face{dx,dy,scale}、top、neck、forehead、handLeft、handRight、belly），由脚本按各形状 bbox 推导，再按 `07/08/10` 设计稿人工微调。
  验证：json 含 7 个形状键且每项字段齐全、取值落在 0..1（偏移可为负）。
- [x] 1.7 全量自检与体积记录：80 张清单比对、每张 768×768、透明底存在、`du -ch app/src/main/res/drawable-nodpi/pupu_*.webp | tail -1` 记入 `design.md`/记录文件。
  验证：`--selfcheck` 输出 `TOTAL=80 OK`；`du -sh` 输出 < 6MB（实测写进备注）。

## 2. 批次 2 · 加载层与渲染改造（主文件 `ui/PoopCanvas.kt`）

- [x] 2.1 新建 `ui/design/PupuArtMap.kt`（纯 Kotlin，**不得** `import android.` / `import androidx.`）：`bodyKey(shape, tone)`、`FACE_KEYS`(9)、`OUTFIT_KEYS`(5)、`PROP_KEYS`(6)、`MARKER_KEYS`(4) 常量清单（共 80）、`outfitKeysFor(ease)`、`propKeysFor(expression)`、`FaceAnchor(dx, dy, scale)` 与 `PupuAnchors`（7 形状齐全，值取 1.6 的 anchors.json）。
  验证：`grep -n "import android\|import androidx" ui/design/PupuArtMap.kt` 无输出；`GW :app:compileDebugKotlin` 通过。
- [x] 2.2 新建 `ui/art/PupuSprites.kt`：`data class PupuSpriteSet`（`body`、`face`、`outfit: List<ImageBitmap>`、`propBehind`、`props: List<ImageBitmap>`、`markers: List<ImageBitmap>` 等）、`@Composable fun rememberPupuSprites(spec: RenderSpec): PupuSpriteSet`（`ImageBitmap.imageResource` 加载，按 `PupuArtMap` 映射 + `PupuAnchors`）、`fun loadPupuSprite(context: Context, @DrawableRes res: Int): ImageBitmap`（`BitmapFactory.decodeResource().asImageBitmap()`）。
  验证：`GW :app:assembleDebug` 通过；`grep -rn "imageResource(\|BitmapFactory" app/src/main/java/com/poopjournal/ui/ | grep -v "ui/art/"` 无输出。
- [x] 2.3 改 `ui/PoopCanvas.kt`：`PoopCanvas` / `RecorderStage` 调 `rememberPupuSprites(spec)`；`drawCharacter` 改贴图叠层（② 身后彩虹 → ③ 主体 → ④ 表情按 `FaceAnchor` 缩放叠加 → ⑤ 服饰（EASY 皇冠 / SMOOTH 围巾 / EFFORTFUL 头带 / VERY_EFFORTFUL 热头带+左右手哑铃，WATERY 不画哑铃）→ ⑥ 感受道具（SMILE 大拇指 / CALM 嫩芽 / UNEASY 纸卷 / TENSE 退热贴+暖水袋）→ ⑦ `drawMarkers` 改贴纸 → ⑧ `drawEffects` 不变）；`tint == null` 时 `pupu_body_<shape>_pale` 以 alpha 0.45 淡态；删除旧手绘 `drawShape`/`fillVolume`/`fillBall`/`drawShading`/`drawHighlight`/`ovalPath`/`mix`/`drawLimbs`/`drawExpression`/`drawOutfit` 及 `drawCrown`/`drawScarf`/`drawHeadband`/`drawDumbbells`/`drawThumbsUp`/`drawSprout`/`drawTissueRoll`/`drawCoolingPatch`/`drawHotWaterBag`/`drawRainbowBack`/`topFactor`/`bottomFactor`/`halfWidthFactor`；保留 `drawPlaceholder`/`drawGlyph`/`drawStageDecor`/`drawEffects`/`drawStar`。
  验证：`GW :app:assembleDebug` 通过；`grep -n "fun DrawScope.drawShape\|fun DrawScope.drawExpression\|fun DrawScope.drawOutfit\|fun DrawScope.drawLimbs\|drawRainbowBack" app/src/main/java/com/poopjournal/ui/PoopCanvas.kt` 无输出。
- [x] 2.4 `ShapeThumb` 改为用主体贴图缩放绘制（`tone == null` 用 pale 淡态），不再调旧 `drawShape`。
  验证：`GW :app:assembleDebug` 通过；`grep -n "drawShape" app/src/main/java/com/poopjournal/ui/PoopCanvas.kt` 无输出。
- [x] 2.5 `drawSharePoop` 改签名接收 `PupuSpriteSet`（或 `context` 内部 `loadPupuSprite`）；`data/ShareCardRenderer.kt` 传参接入，保持分享竖图版式与字段一行不改。
  验证：`GW :app:assembleDebug` 通过；`GW testDebugUnitTest --tests '*ShareCard*'` 全绿。
- [x] 2.6 改写 `scripts/smoke_static.py`：①「res 无位图」→「位图仅 `res/drawable-nodpi/` 下平铺的 `pupu_*.webp` 且数量=80、文件名集合与清单一致；字体仍全仓 0」（Android res 不支持嵌套子目录，80 张平铺于 `drawable-nodpi/`）；②「`ui/` 禁用位图 API」→「仅 `ui/art/` 可调用 `imageResource(` / `painterResource(` / `BitmapFactory` / `Image(`」；③ 新增 `PupuArtMap` 清单与目录一致断言。其余既有断言不动。
  验证：`python3 scripts/smoke_static.py` 退出码 0 且断言总数增加；故意多放一张 `.webp` 时断言失败（测完删除）。
- [x] 2.7 新增 `app/src/test/java/com/poopjournal/PupuArtMapTest.kt`：56 body 键不重复 + 与命名规则一致、9+5+6+4 常量、合计 80；`outfitKeysFor` 4 项穷尽 + null 为空；`propKeysFor` 9 项穷尽（LAUGH→rainbow、SMILE→thumb、CALM→sprout、UNEASY→tissue、TENSE→patch+bag，其余空）；`PupuAnchors` 7 形状全、scale∈[0.4,1.2]、表情变换后落在 768 画布内。
  验证：`GW testDebugUnitTest --tests '*PupuArtMapTest*'` 通过。
- [x] 2.8 批次 2 全量回归：`GW :app:assembleDebug`、`GW testDebugUnitTest`（既有 32 类 + 新增 `PupuArtMapTest` 全绿）、`bash scripts/smoke.sh` 输出 `SMOKE OK`。
  验证：三条命令退出码 0。

## 3. 批次 3 · 真机验收与文档（主文件 `docs/IP形象设计-噗噗.md`）

- [x] 3.1 在 `/tmp/lashi-iptest` 临时副本（`applicationId = com.poopjournal.app.iptest`）同步本批次代码与资源，构建并安装到真机 `344e9023`；冷启动走同意页进入时间线。
  验证：`adb -s 344e9023 shell dumpsys package com.poopjournal.app.iptest | grep versionName`；`adb exec-out screencap` 首屏正常。
- [x] 3.2 真机截图 10 类并写入 `openspec/changes/pupu-ip-artwork/screenshots.md`：① 占位首帧 ② 7 形状 ③ 8 色调 ④ 4 顺畅度服饰 ⑤ 5 感受道具 ⑥ 异常标记 ⑦ 深色 ⑧ 简洁列表 ⑨ 时间线缩略图（记录保存后）⑩ 分享竖图；每项写「文件/设备/结论/对照设计稿备注」。
  验证：`ls /tmp/lashi_ip_*.png` 数量 ≥10；`screenshots.md` 10 类条目齐全。
- [x] 3.3 逐张对照 `docs/ip/` 判定；不合格项回到批次 1/2 返工（修复轮次 ≤3 轮）；最终结论写入 `screenshots.md` 首行（通过 / 通过（含待人工确认） / 失败）。
  验证：`screenshots.md` 所有结论非「失败」；返工项有记录。
- [x] 3.4 更新 `docs/IP形象设计-噗噗.md` 第 8 节（改为真实落地：贴图管线 + 80 张清单 + 锚点表 + 三处复用；删除「06–10 为 App 内真实渲染」的误导表述）、`docs/IP形象落地-技术方案探索.md` 补「已拍板口径与落地结果」，README 资源索引补 `docs/ip/`、新文档与 `tools/ip_art/`。
  验证：文档中不再出现「06–10…App 内真实渲染」字样；README 能链到新文档与资源目录。
- [x] 3.5 收尾：`git status` 检查无临时文件、提交 commit（如用户要求）；`wbspec validate pupu-ip-artwork` 通过并把验收结论写入 `state.md`。
  验证：`node …/wbspec.cjs validate pupu-ip-artwork` 输出「校验通过」。