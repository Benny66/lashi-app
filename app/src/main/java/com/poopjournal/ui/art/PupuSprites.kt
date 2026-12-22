package com.poopjournal.ui.art

import android.content.Context
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.poopjournal.app.R
import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Expression
import com.poopjournal.domain.Marker
import com.poopjournal.domain.RenderSpec
import com.poopjournal.ui.design.PupuAnchors
import com.poopjournal.ui.design.PupuArtMap
import com.poopjournal.ui.design.PupuSlot
import com.poopjournal.ui.design.RecorderArt
import com.poopjournal.ui.design.ShapeGlyph
import kotlin.math.roundToInt

/**
 * 噗噗 IP 贴图加载层（`ui/art/` 是唯一允许触碰位图 API 的地方：`imageResource(` / `BitmapFactory`）。
 *
 * 一张角色 = 主体贴图（`pupu_body_<shape>_<tone>`）+ 叠层（表情脸层 / 服饰 / 感受道具 / 异常贴纸）。
 * 每层按 [PupuAnchors] 给出的槽位锚点（相对于 768 画布中心缩放 + 平移）贴到同一画布上，
 * 绘制顺序与离线合成 QA（`tools/ip_art/preview_compose.py`）一致，保证真机观感 = 设计稿。
 */

/** 一层贴图：位图 + 槽位（锚点查 [PupuAnchors]）+ 是否水平镜像（哑铃右手）。 */
data class PupuSpriteLayer(
    val bitmap: ImageBitmap,
    val slot: PupuSlot,
    val flipHorizontal: Boolean = false,
)

/** 一次 [RenderSpec] 对应的全部贴图层；各列表内顺序即绘制顺序。 */
data class PupuSpriteSet(
    /** 形状键（`PupuArtMap.SHAPE_KEYS` 之一），用于查锚点。 */
    val shapeKey: String,
    /** 主体贴图（已含形状与色调；`tint == null` 时为 pale 淡态）。 */
    val body: ImageBitmap,
    /** 主体不透明度：淡态 0.45，其余 1.0。 */
    val bodyAlpha: Float,
    /** 画在主体之前的身后层（畅快时的彩虹）。 */
    val back: List<PupuSpriteLayer>,
    /** 表情脸层。 */
    val face: List<PupuSpriteLayer>,
    /** 顺畅度服饰层。 */
    val outfits: List<PupuSpriteLayer>,
    /** 便后感受道具层。 */
    val props: List<PupuSpriteLayer>,
    /** 异常特征贴纸。 */
    val markers: List<PupuSpriteLayer>,
)

// ----------------------------------------------------------------- 映射

private val RES_DRAWABLES: Map<String, Int> = mapOf(
    "pupu_body_lumps_brown" to R.drawable.pupu_body_lumps_brown,
    "pupu_body_lumps_dark_brown" to R.drawable.pupu_body_lumps_dark_brown,
    "pupu_body_lumps_yellow" to R.drawable.pupu_body_lumps_yellow,
    "pupu_body_lumps_green" to R.drawable.pupu_body_lumps_green,
    "pupu_body_lumps_black_tarry" to R.drawable.pupu_body_lumps_black_tarry,
    "pupu_body_lumps_red" to R.drawable.pupu_body_lumps_red,
    "pupu_body_lumps_pale" to R.drawable.pupu_body_lumps_pale,
    "pupu_body_lumps_other" to R.drawable.pupu_body_lumps_other,
    "pupu_body_lumpy_brown" to R.drawable.pupu_body_lumpy_brown,
    "pupu_body_lumpy_dark_brown" to R.drawable.pupu_body_lumpy_dark_brown,
    "pupu_body_lumpy_yellow" to R.drawable.pupu_body_lumpy_yellow,
    "pupu_body_lumpy_green" to R.drawable.pupu_body_lumpy_green,
    "pupu_body_lumpy_black_tarry" to R.drawable.pupu_body_lumpy_black_tarry,
    "pupu_body_lumpy_red" to R.drawable.pupu_body_lumpy_red,
    "pupu_body_lumpy_pale" to R.drawable.pupu_body_lumpy_pale,
    "pupu_body_lumpy_other" to R.drawable.pupu_body_lumpy_other,
    "pupu_body_cracked_brown" to R.drawable.pupu_body_cracked_brown,
    "pupu_body_cracked_dark_brown" to R.drawable.pupu_body_cracked_dark_brown,
    "pupu_body_cracked_yellow" to R.drawable.pupu_body_cracked_yellow,
    "pupu_body_cracked_green" to R.drawable.pupu_body_cracked_green,
    "pupu_body_cracked_black_tarry" to R.drawable.pupu_body_cracked_black_tarry,
    "pupu_body_cracked_red" to R.drawable.pupu_body_cracked_red,
    "pupu_body_cracked_pale" to R.drawable.pupu_body_cracked_pale,
    "pupu_body_cracked_other" to R.drawable.pupu_body_cracked_other,
    "pupu_body_smooth_brown" to R.drawable.pupu_body_smooth_brown,
    "pupu_body_smooth_dark_brown" to R.drawable.pupu_body_smooth_dark_brown,
    "pupu_body_smooth_yellow" to R.drawable.pupu_body_smooth_yellow,
    "pupu_body_smooth_green" to R.drawable.pupu_body_smooth_green,
    "pupu_body_smooth_black_tarry" to R.drawable.pupu_body_smooth_black_tarry,
    "pupu_body_smooth_red" to R.drawable.pupu_body_smooth_red,
    "pupu_body_smooth_pale" to R.drawable.pupu_body_smooth_pale,
    "pupu_body_smooth_other" to R.drawable.pupu_body_smooth_other,
    "pupu_body_soft_blob_brown" to R.drawable.pupu_body_soft_blob_brown,
    "pupu_body_soft_blob_dark_brown" to R.drawable.pupu_body_soft_blob_dark_brown,
    "pupu_body_soft_blob_yellow" to R.drawable.pupu_body_soft_blob_yellow,
    "pupu_body_soft_blob_green" to R.drawable.pupu_body_soft_blob_green,
    "pupu_body_soft_blob_black_tarry" to R.drawable.pupu_body_soft_blob_black_tarry,
    "pupu_body_soft_blob_red" to R.drawable.pupu_body_soft_blob_red,
    "pupu_body_soft_blob_pale" to R.drawable.pupu_body_soft_blob_pale,
    "pupu_body_soft_blob_other" to R.drawable.pupu_body_soft_blob_other,
    "pupu_body_mushy_brown" to R.drawable.pupu_body_mushy_brown,
    "pupu_body_mushy_dark_brown" to R.drawable.pupu_body_mushy_dark_brown,
    "pupu_body_mushy_yellow" to R.drawable.pupu_body_mushy_yellow,
    "pupu_body_mushy_green" to R.drawable.pupu_body_mushy_green,
    "pupu_body_mushy_black_tarry" to R.drawable.pupu_body_mushy_black_tarry,
    "pupu_body_mushy_red" to R.drawable.pupu_body_mushy_red,
    "pupu_body_mushy_pale" to R.drawable.pupu_body_mushy_pale,
    "pupu_body_mushy_other" to R.drawable.pupu_body_mushy_other,
    "pupu_body_watery_brown" to R.drawable.pupu_body_watery_brown,
    "pupu_body_watery_dark_brown" to R.drawable.pupu_body_watery_dark_brown,
    "pupu_body_watery_yellow" to R.drawable.pupu_body_watery_yellow,
    "pupu_body_watery_green" to R.drawable.pupu_body_watery_green,
    "pupu_body_watery_black_tarry" to R.drawable.pupu_body_watery_black_tarry,
    "pupu_body_watery_red" to R.drawable.pupu_body_watery_red,
    "pupu_body_watery_pale" to R.drawable.pupu_body_watery_pale,
    "pupu_body_watery_other" to R.drawable.pupu_body_watery_other,
    "pupu_face_laugh" to R.drawable.pupu_face_laugh,
    "pupu_face_grin" to R.drawable.pupu_face_grin,
    "pupu_face_smile" to R.drawable.pupu_face_smile,
    "pupu_face_soft_smile" to R.drawable.pupu_face_soft_smile,
    "pupu_face_calm" to R.drawable.pupu_face_calm,
    "pupu_face_tense" to R.drawable.pupu_face_tense,
    "pupu_face_uneasy" to R.drawable.pupu_face_uneasy,
    "pupu_face_frown" to R.drawable.pupu_face_frown,
    "pupu_face_eyes_shut" to R.drawable.pupu_face_eyes_shut,
    "pupu_outfit_easy" to R.drawable.pupu_outfit_easy,
    "pupu_outfit_smooth" to R.drawable.pupu_outfit_smooth,
    "pupu_outfit_effortful" to R.drawable.pupu_outfit_effortful,
    "pupu_outfit_hot_headband" to R.drawable.pupu_outfit_hot_headband,
    "pupu_outfit_dumbbell" to R.drawable.pupu_outfit_dumbbell,
    "pupu_prop_relieved_rainbow" to R.drawable.pupu_prop_relieved_rainbow,
    "pupu_prop_satisfied_thumb" to R.drawable.pupu_prop_satisfied_thumb,
    "pupu_prop_neutral_sprout" to R.drawable.pupu_prop_neutral_sprout,
    "pupu_prop_incomplete_tissue" to R.drawable.pupu_prop_incomplete_tissue,
    "pupu_prop_unwell_patch" to R.drawable.pupu_prop_unwell_patch,
    "pupu_prop_unwell_bag" to R.drawable.pupu_prop_unwell_bag,
    "pupu_marker_mucus" to R.drawable.pupu_marker_mucus,
    "pupu_marker_blood" to R.drawable.pupu_marker_blood,
    "pupu_marker_undigested" to R.drawable.pupu_marker_undigested,
    "pupu_marker_oily" to R.drawable.pupu_marker_oily,
    // ---- 10 张 UI 场景贴图（pupu-ui-presence）----
    "pupu_ui_write" to R.drawable.pupu_ui_write,
    "pupu_ui_water" to R.drawable.pupu_ui_water,
    "pupu_ui_walk" to R.drawable.pupu_ui_walk,
    "pupu_ui_cheer" to R.drawable.pupu_ui_cheer,
    "pupu_ui_pat" to R.drawable.pupu_ui_pat,
    "pupu_ui_sleep" to R.drawable.pupu_ui_sleep,
    "pupu_ui_hero" to R.drawable.pupu_ui_hero,
    "pupu_ui_peek" to R.drawable.pupu_ui_peek,
    "pupu_ui_pencil" to R.drawable.pupu_ui_pencil,
    "pupu_ui_badge" to R.drawable.pupu_ui_badge,
    // ---- 11 张语义小图标（pupu-ui-polish）----
    "pupu_icon_today" to R.drawable.pupu_icon_today,
    "pupu_icon_overview" to R.drawable.pupu_icon_overview,
    "pupu_icon_shape" to R.drawable.pupu_icon_shape,
    "pupu_icon_scene" to R.drawable.pupu_icon_scene,
    "pupu_icon_feeling" to R.drawable.pupu_icon_feeling,
    "pupu_icon_records" to R.drawable.pupu_icon_records,
    "pupu_icon_privacy" to R.drawable.pupu_icon_privacy,
    "pupu_icon_prefs" to R.drawable.pupu_icon_prefs,
    "pupu_icon_shortcut" to R.drawable.pupu_icon_shortcut,
    "pupu_icon_about" to R.drawable.pupu_icon_about,
    "pupu_icon_example" to R.drawable.pupu_icon_example,
)

/** 资源键 → drawable 资源 id（80 张全集，与 `PupuArtMap.allResourceKeys()` 一一对应）。 */
@DrawableRes
fun pupuDrawableOf(key: String): Int =
    RES_DRAWABLES[key] ?: error("未知的噗噗贴图键：$key")

/** 一次 spec 实际需要的贴图键（去重保序：主体 → 表情 → 服饰 → 道具 → 标记）；占位返回空。 */
internal fun requiredPupuKeys(
    glyph: ShapeGlyph,
    tint: ColorTone?,
    expression: Expression,
    ease: Ease?,
    markers: Set<Marker>,
): List<String> {
    val body = PupuArtMap.bodyKey(glyph, tint) ?: return emptyList()
    return buildList {
        add(body)
        add(PupuArtMap.faceKey(expression))
        addAll(PupuArtMap.outfitKeysFor(ease))
        addAll(PupuArtMap.propKeysFor(expression))
        addAll(PupuArtMap.markerKeysFor(markers))
    }.distinct()
}

/** 把加载好的位图表装配成叠层集合（纯函数，便于单测）。缺主体返回 null。 */
internal fun assemblePupuSprites(
    glyph: ShapeGlyph,
    tint: ColorTone?,
    expression: Expression,
    ease: Ease?,
    markers: Set<Marker>,
    bitmaps: Map<String, ImageBitmap>,
): PupuSpriteSet? {
    val shapeKey = PupuArtMap.shapeKey(glyph) ?: return null
    val body = PupuArtMap.bodyKey(glyph, tint)?.let { bitmaps[it] } ?: return null

    val face = listOfNotNull(
        bitmaps[PupuArtMap.faceKey(expression)]?.let { PupuSpriteLayer(it, PupuSlot.FACE) },
    )

    val outfits = buildList {
        PupuArtMap.outfitKeysFor(ease).forEach { key ->
            val bmp = bitmaps[key] ?: return@forEach
            if (key == PupuArtMap.KEY_DUMBBELL) {
                // 双手哑铃：左手用原图，右手镜像贴到 handR；水样没有手脚，不画哑铃
                if (glyph != ShapeGlyph.WATERY) {
                    add(PupuSpriteLayer(bmp, PupuSlot.HAND_L))
                    add(PupuSpriteLayer(bmp, PupuSlot.HAND_R, flipHorizontal = true))
                }
            } else {
                val slot = PupuArtMap.slotFor(key) ?: return@forEach
                add(PupuSpriteLayer(bmp, slot))
            }
        }
    }

    val back = mutableListOf<PupuSpriteLayer>()
    val props = buildList {
        PupuArtMap.propKeysFor(expression).forEach { key ->
            val bmp = bitmaps[key] ?: return@forEach
            val slot = PupuArtMap.slotFor(key) ?: return@forEach
            val layer = PupuSpriteLayer(bmp, slot)
            if (slot == PupuSlot.BACK) back.add(layer) else add(layer)
        }
    }

    val markerLayers = buildList {
        PupuArtMap.markerKeysFor(markers).forEach { key ->
            val bmp = bitmaps[key] ?: return@forEach
            val slot = PupuArtMap.slotFor(key) ?: return@forEach
            add(PupuSpriteLayer(bmp, slot))
        }
    }

    return PupuSpriteSet(
        shapeKey = shapeKey,
        body = body,
        bodyAlpha = if (tint == null) 0.45f else 1f,
        back = back,
        face = face,
        outfits = outfits,
        props = props,
        markers = markerLayers,
    )
}

// ----------------------------------------------------------------- 加载

/** 非 Compose 场景（分享竖图离屏渲染等）加载单张贴图。 */
fun loadPupuSprite(context: Context, @DrawableRes res: Int): ImageBitmap =
    BitmapFactory.decodeResource(context.resources, res).asImageBitmap()

/** 非 Compose 场景按 spec 装配整套叠层；占位返回 null。 */
fun loadPupuSprites(context: Context, spec: RenderSpec): PupuSpriteSet? {
    val glyph = RecorderArt.glyphOf(spec)
    val keys = requiredPupuKeys(glyph, spec.tint, spec.expression, spec.action, spec.markerDecorations)
    if (keys.isEmpty()) return null
    val bitmaps = keys.associateWith { key -> loadPupuSprite(context, pupuDrawableOf(key)) }
    return assemblePupuSprites(glyph, spec.tint, spec.expression, spec.action, spec.markerDecorations, bitmaps)
}

/** Compose 场景按 spec 加载整套叠层（图片走 `ImageBitmap.imageResource`，随组合记忆）；占位返回 null。 */
@Composable
fun rememberPupuSprites(spec: RenderSpec): PupuSpriteSet? {
    val glyph = RecorderArt.glyphOf(spec)
    if (glyph == ShapeGlyph.PLACEHOLDER) return null
    val keys = requiredPupuKeys(glyph, spec.tint, spec.expression, spec.action, spec.markerDecorations)
    val bitmaps = buildList {
        keys.forEach { key -> add(key to ImageBitmap.imageResource(pupuDrawableOf(key))) }
    }
    return assemblePupuSprites(
        glyph = glyph,
        tint = spec.tint,
        expression = spec.expression,
        ease = spec.action,
        markers = spec.markerDecorations,
        bitmaps = bitmaps.toMap(),
    )
}

/** 形状缩略图（记录卡 / 回收站 / 时间线）：只要主体贴图（指定形状 + 色调）。 */
@Composable
fun rememberPupuBodySprite(glyph: ShapeGlyph, tone: ColorTone?): ImageBitmap? {
    val key = PupuArtMap.bodyKey(glyph, tone) ?: return null
    return ImageBitmap.imageResource(pupuDrawableOf(key))
}

// ----------------------------------------------------------------- 绘制

private val FILTER = FilterQuality.High

/**
 * 在 [center]/[side] 定义的方形画布（对应 768 设计画布）上贴一层：
 * 绕画布中心缩放 `scale`，再平移 `(dx, dy)`（锚点单位 = 768 画布像素，按 `side / 768` 换算）。
 */
fun DrawScope.drawPupuLayer(
    layer: PupuSpriteLayer,
    shapeKey: String,
    center: Offset,
    side: Float,
    alpha: Float = 1f,
) {
    val anchor = PupuAnchors.anchor(shapeKey, layer.slot)
    val unit = side / PupuArtMap.CANVAS
    val destSide = side * anchor.scale
    val cx = center.x + anchor.dx * unit
    val cy = center.y + anchor.dy * unit
    val destPx = destSide.roundToInt().coerceAtLeast(1)
    val topLeft = IntOffset(
        (cx - destSide / 2f).roundToInt(),
        (cy - destSide / 2f).roundToInt(),
    )
    val destSize = IntSize(destPx, destPx)
    if (layer.flipHorizontal) {
        scale(scaleX = -1f, scaleY = 1f, pivot = Offset(cx, cy)) {
            drawImage(layer.bitmap, dstOffset = topLeft, dstSize = destSize, alpha = alpha, filterQuality = FILTER)
        }
    } else {
        drawImage(layer.bitmap, dstOffset = topLeft, dstSize = destSize, alpha = alpha, filterQuality = FILTER)
    }
}

/** 画整组叠层（身后的彩虹 → 主体 → 表情 → 服饰 → 道具 → 异常贴纸；地面阴影/动效由调用方另画）。 */
fun DrawScope.drawPupuCharacter(sprites: PupuSpriteSet, center: Offset, side: Float) {
    sprites.back.forEach { drawPupuLayer(it, sprites.shapeKey, center, side) }
    val bodyPx = side.roundToInt().coerceAtLeast(1)
    drawImage(
        image = sprites.body,
        dstOffset = IntOffset((center.x - side / 2f).roundToInt(), (center.y - side / 2f).roundToInt()),
        dstSize = IntSize(bodyPx, bodyPx),
        alpha = sprites.bodyAlpha,
        filterQuality = FILTER,
    )
    sprites.face.forEach { drawPupuLayer(it, sprites.shapeKey, center, side) }
    sprites.outfits.forEach { drawPupuLayer(it, sprites.shapeKey, center, side) }
    sprites.props.forEach { drawPupuLayer(it, sprites.shapeKey, center, side) }
    sprites.markers.forEach { drawPupuLayer(it, sprites.shapeKey, center, side) }
}
