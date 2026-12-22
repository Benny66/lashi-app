package com.poopjournal

import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Expression
import com.poopjournal.domain.Marker
import com.poopjournal.ui.design.FaceAnchor
import com.poopjournal.ui.design.PupuAnchors
import com.poopjournal.ui.design.PupuArtMap
import com.poopjournal.ui.design.PupuSlot
import com.poopjournal.ui.design.PupuUiIcon
import com.poopjournal.ui.design.PupuUiPose
import com.poopjournal.ui.design.ShapeGlyph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * pupu-ip-artwork：贴图资源清单（80 张）、spec → 贴图键映射、7 形状 × 14 槽位锚点表。
 * 纯 JVM（PupuArtMap / PupuAnchors 不依赖 Android）。
 */
class PupuArtMapTest {

    // ------------------------------------------------------------------ 清单

    @Test
    fun bodyKeysAre56DistinctAndFollowNamingRule() {
        val bodies = PupuArtMap.bodyKeys()
        assertEquals(7 * 8, bodies.size)
        assertEquals("56 张主体键不得重复", 56, bodies.toSet().size)
        assertEquals(7, PupuArtMap.SHAPE_KEYS.size)
        assertEquals(8, PupuArtMap.TONE_KEYS.size)
        assertEquals(8, ColorTone.entries.size)

        for (shape in PupuArtMap.SHAPE_KEYS) {
            for (tone in PupuArtMap.TONE_KEYS) {
                val key = "pupu_body_${shape}_${tone}"
                assertTrue("缺少主体键 $key", key in bodies)
            }
        }
        // 8 个色调键与 ColorTone 枚举一一对应（code 小写）
        assertEquals(ColorTone.entries.map { it.code.lowercase() }.toSet(), PupuArtMap.TONE_KEYS.toSet())
    }

    @Test
    fun allLayerKeyListsMatchSpecCounts() {
        assertEquals(9, PupuArtMap.FACE_KEYS.size)
        assertEquals(9, Expression.entries.size)
        assertEquals(5, PupuArtMap.OUTFIT_KEYS.size)
        assertEquals(6, PupuArtMap.PROP_KEYS.size)
        assertEquals(4, PupuArtMap.MARKER_KEYS.size)
        assertEquals(4, Marker.entries.count { it != Marker.NONE })

        val all = PupuArtMap.allResourceKeys()
        assertEquals(56 + 9 + 5 + 6 + 4 + 10 + 11, all.size)
        assertEquals("101 张资源键合计必须无重复", 101, all.toSet().size)
        assertTrue(all.all { it.startsWith("pupu_") })
    }

    @Test
    fun iconKeysAreElevenDistinctAndMappedFromPupuUiIcon() {
        assertEquals(11, PupuArtMap.ICON_KEYS.size)
        assertEquals(11, PupuArtMap.ICON_KEYS.toSet().size)
        assertEquals(11, PupuUiIcon.entries.size)
        val mapped = PupuUiIcon.entries.map { PupuArtMap.iconKey(it) }
        assertEquals(PupuArtMap.ICON_KEYS.toSet(), mapped.toSet())
        assertEquals("pupu_icon_today", PupuArtMap.iconKey(PupuUiIcon.TODAY))
        assertEquals("pupu_icon_example", PupuArtMap.iconKey(PupuUiIcon.EXAMPLE))
        // 图标与其它 90 个键无交集
        val others = PupuArtMap.bodyKeys() + PupuArtMap.FACE_KEYS + PupuArtMap.OUTFIT_KEYS +
            PupuArtMap.PROP_KEYS + PupuArtMap.MARKER_KEYS + PupuArtMap.UI_KEYS
        assertEquals(90, others.size)
        assertTrue((others.toSet() intersect PupuArtMap.ICON_KEYS.toSet()).isEmpty())
    }

    @Test
    fun uiKeysAreTenDistinctAndMappedFromPupuUiPose() {
        assertEquals(10, PupuArtMap.UI_KEYS.size)
        assertEquals(10, PupuArtMap.UI_KEYS.toSet().size)
        assertEquals(10, PupuUiPose.entries.size)
        // 每个语义 pose 映射到一个 UI_KEYS 资源键，且 10 项全被覆盖
        val mapped = PupuUiPose.entries.map { PupuArtMap.uiKey(it) }
        assertEquals(PupuArtMap.UI_KEYS.toSet(), mapped.toSet())
        assertEquals("pupu_ui_write", PupuArtMap.uiKey(PupuUiPose.WRITE))
        assertEquals("pupu_ui_badge", PupuArtMap.uiKey(PupuUiPose.BADGE))
        // UI 键与 80 张分层贴图键无交集
        val layerKeys = PupuArtMap.bodyKeys() + PupuArtMap.FACE_KEYS + PupuArtMap.OUTFIT_KEYS +
            PupuArtMap.PROP_KEYS + PupuArtMap.MARKER_KEYS
        assertEquals(80, layerKeys.size)
        assertTrue((layerKeys.toSet() intersect PupuArtMap.UI_KEYS.toSet()).isEmpty())
    }

    @Test
    fun mappingHelpersRejectPlaceholderAndHandleMissingTone() {
        assertEquals(7, ShapeGlyph.entries.size - 1)
        assertNull(PupuArtMap.bodyKey(ShapeGlyph.PLACEHOLDER, ColorTone.BROWN))
        assertEquals("pupu_body_smooth_pale", PupuArtMap.bodyKey(ShapeGlyph.SMOOTH, null))
        assertEquals("pupu_body_smooth_pale", PupuArtMap.bodyKey(ShapeGlyph.SMOOTH, ColorTone.PALE))
        assertEquals("pupu_body_soft_blob_black_tarry", PupuArtMap.bodyKey(ShapeGlyph.SOFT_BLOB, ColorTone.BLACK_TARRY))
        assertEquals("pupu_body_watery_green", PupuArtMap.bodyKey(ShapeGlyph.WATERY, ColorTone.GREEN))
    }

    @Test
    fun faceKeyCoversAllNineExpressions() {
        val keys = Expression.entries.map { PupuArtMap.faceKey(it) }
        assertEquals(9, Expression.entries.size)
        assertEquals("每个表情必须映射到不同的脸层", 9, keys.toSet().size)
        assertEquals(PupuArtMap.FACE_KEYS.toSet(), keys.toSet())
        assertEquals("pupu_face_laugh", PupuArtMap.faceKey(Expression.LAUGH))
        assertEquals("pupu_face_soft_smile", PupuArtMap.faceKey(Expression.SOFT_SMILE))
        assertEquals("pupu_face_eyes_shut", PupuArtMap.faceKey(Expression.EYES_SHUT))
    }

    // ------------------------------------------------------------------ 顺畅度服饰

    @Test
    fun outfitKeysCoverAllFourEasesAndNullIsEmpty() {
        assertEquals(emptyList<String>(), PupuArtMap.outfitKeysFor(null))
        assertEquals(listOf("pupu_outfit_easy"), PupuArtMap.outfitKeysFor(Ease.EASY))
        assertEquals(listOf("pupu_outfit_smooth"), PupuArtMap.outfitKeysFor(Ease.SMOOTH))
        assertEquals(listOf("pupu_outfit_effortful"), PupuArtMap.outfitKeysFor(Ease.EFFORTFUL))
        assertEquals(
            listOf("pupu_outfit_hot_headband", PupuArtMap.KEY_DUMBBELL),
            PupuArtMap.outfitKeysFor(Ease.VERY_EFFORTFUL),
        )
        // 4 档穷尽，所有返回键都在 OUTFIT_KEYS 清单里
        val used = Ease.entries.flatMap { PupuArtMap.outfitKeysFor(it) }.toSet()
        assertEquals(PupuArtMap.OUTFIT_KEYS.toSet(), used)
    }

    // ------------------------------------------------------------------ 感受道具

    @Test
    fun propKeysCoverAllNineExpressions() {
        assertEquals(listOf("pupu_prop_relieved_rainbow"), PupuArtMap.propKeysFor(Expression.LAUGH))
        assertEquals(listOf("pupu_prop_satisfied_thumb"), PupuArtMap.propKeysFor(Expression.SMILE))
        assertEquals(listOf("pupu_prop_neutral_sprout"), PupuArtMap.propKeysFor(Expression.CALM))
        assertEquals(listOf("pupu_prop_incomplete_tissue"), PupuArtMap.propKeysFor(Expression.UNEASY))
        assertEquals(
            listOf("pupu_prop_unwell_patch", "pupu_prop_unwell_bag"),
            PupuArtMap.propKeysFor(Expression.TENSE),
        )
        // 默认表情（非感受表情）不带感受道具
        for (e in listOf(Expression.GRIN, Expression.SOFT_SMILE, Expression.FROWN, Expression.EYES_SHUT)) {
            assertEquals("$e 不应带感受道具", emptyList<String>(), PupuArtMap.propKeysFor(e))
        }
        val used = Expression.entries.flatMap { PupuArtMap.propKeysFor(it) }.toSet()
        assertEquals(PupuArtMap.PROP_KEYS.toSet(), used)
    }

    // ------------------------------------------------------------------ 异常贴纸

    @Test
    fun markerKeysMapAllMarkersAndIgnoreNone() {
        assertEquals("pupu_marker_mucus", PupuArtMap.markerKey(Marker.MUCUS))
        assertEquals("pupu_marker_blood", PupuArtMap.markerKey(Marker.BLOOD))
        assertEquals("pupu_marker_undigested", PupuArtMap.markerKey(Marker.UNDIGESTED))
        assertEquals("pupu_marker_oily", PupuArtMap.markerKey(Marker.OILY))
        assertNull(PupuArtMap.markerKey(Marker.NONE))
        assertEquals(
            listOf("pupu_marker_blood", "pupu_marker_oily"),
            PupuArtMap.markerKeysFor(setOf(Marker.OILY, Marker.NONE, Marker.BLOOD)),
        )
        assertEquals(emptyList<String>(), PupuArtMap.markerKeysFor(emptySet()))
    }

    // ------------------------------------------------------------------ 槽位映射

    @Test
    fun everyAccessoryLayerKeyHasASlot() {
        val accessoryKeys = PupuArtMap.OUTFIT_KEYS + PupuArtMap.PROP_KEYS + PupuArtMap.MARKER_KEYS
        assertEquals(15, accessoryKeys.size)
        for (key in accessoryKeys) {
            assertNotNull("配饰/道具/标记键缺少槽位：$key", PupuArtMap.slotFor(key))
        }
        assertEquals(PupuSlot.TOP, PupuArtMap.slotFor("pupu_outfit_easy"))
        assertEquals(PupuSlot.NECK, PupuArtMap.slotFor("pupu_outfit_smooth"))
        assertEquals(PupuSlot.BAND, PupuArtMap.slotFor("pupu_outfit_effortful"))
        assertEquals(PupuSlot.BAND, PupuArtMap.slotFor("pupu_outfit_hot_headband"))
        assertEquals(PupuSlot.HAND_L, PupuArtMap.slotFor(PupuArtMap.KEY_DUMBBELL))
        assertEquals(PupuSlot.BACK, PupuArtMap.slotFor("pupu_prop_relieved_rainbow"))
        assertEquals(PupuSlot.HAND_R, PupuArtMap.slotFor("pupu_prop_satisfied_thumb"))
        assertEquals(PupuSlot.TOP, PupuArtMap.slotFor("pupu_prop_neutral_sprout"))
        assertEquals(PupuSlot.HAND_L2, PupuArtMap.slotFor("pupu_prop_incomplete_tissue"))
        assertEquals(PupuSlot.BROW, PupuArtMap.slotFor("pupu_prop_unwell_patch"))
        assertEquals(PupuSlot.BELLY, PupuArtMap.slotFor("pupu_prop_unwell_bag"))
        assertEquals(PupuSlot.MARK_TL, PupuArtMap.slotFor("pupu_marker_mucus"))
        assertEquals(PupuSlot.MARK_TR, PupuArtMap.slotFor("pupu_marker_blood"))
        assertEquals(PupuSlot.MARK_BL, PupuArtMap.slotFor("pupu_marker_undigested"))
        assertEquals(PupuSlot.MARK_BR, PupuArtMap.slotFor("pupu_marker_oily"))
        // 主体与表情不使用槽位表（主体按整幅画布贴、表情固定 FACE）
        assertNull(PupuArtMap.slotFor("pupu_body_smooth_brown"))
        assertNull(PupuArtMap.slotFor("pupu_face_smile"))
    }

    // ------------------------------------------------------------------ 锚点表

    @Test
    fun anchorsCoverAllShapesAndFourteenSlots() {
        assertEquals(14, PupuSlot.entries.size)
        assertEquals(7, PupuAnchors.ANCHORS.size)
        assertEquals(PupuArtMap.SHAPE_KEYS.toSet(), PupuAnchors.ANCHORS.keys)
        for ((shape, slots) in PupuAnchors.ANCHORS) {
            assertEquals("$shape 槽位数必须为 14", 14, slots.size)
            assertEquals(PupuSlot.entries.toSet(), slots.keys)
            for ((slot, anchor) in slots) {
                assertTrue("$shape/$slot scale=${anchor.scale} 超出 [0.4, 1.2]", anchor.scale in 0.4f..1.2f)
                assertTrue("$shape/$slot dx=${anchor.dx} 超出画布", anchor.dx in -PupuArtMap.PIVOT..PupuArtMap.PIVOT)
                assertTrue("$shape/$slot dy=${anchor.dy} 超出画布", anchor.dy in -PupuArtMap.PIVOT..PupuArtMap.PIVOT)
            }
        }
        // 未知形状回退为单位锚点
        assertEquals(FaceAnchor(0f, 0f, 1f), PupuAnchors.anchor("no_such_shape", PupuSlot.FACE))
    }

    @Test
    fun faceLayerStaysInsideCanvasAfterAnchorTransform() {
        // 9 张脸层内容并集包围盒（768 画布坐标，tools/ip_art/extract_faces.py 的对齐结果）
        val left = 132f
        val top = 262f
        val right = 649f
        val bottom = 580f
        for (shape in PupuArtMap.SHAPE_KEYS) {
            val a = PupuAnchors.anchor(shape, PupuSlot.FACE)
            val x0 = PupuArtMap.PIVOT + (left - PupuArtMap.PIVOT) * a.scale + a.dx
            val x1 = PupuArtMap.PIVOT + (right - PupuArtMap.PIVOT) * a.scale + a.dx
            val y0 = PupuArtMap.PIVOT + (top - PupuArtMap.PIVOT) * a.scale + a.dy
            val y1 = PupuArtMap.PIVOT + (bottom - PupuArtMap.PIVOT) * a.scale + a.dy
            assertTrue("$shape 表情左越界: $x0", x0 >= 0f)
            assertTrue("$shape 表情上越界: $y0", y0 >= 0f)
            assertTrue("$shape 表情右越界: $x1", x1 <= PupuArtMap.CANVAS)
            assertTrue("$shape 表情下越界: $y1", y1 <= PupuArtMap.CANVAS)
            // 表情必须落在主体范围内（水平居中、不偏出中线太远）
            assertTrue("$shape 表情水平偏心: ${x0 + x1}", kotlin.math.abs((x0 + x1) / 2f - PupuArtMap.PIVOT) <= 24f)
        }
        assertFalse(PupuArtMap.SHAPE_KEYS.isEmpty())
    }
}