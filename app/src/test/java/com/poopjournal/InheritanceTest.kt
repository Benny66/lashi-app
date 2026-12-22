package com.poopjournal

import com.poopjournal.domain.Draft
import com.poopjournal.domain.Inheritance
import com.poopjournal.domain.Posture
import com.poopjournal.domain.RecordStatus
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Stool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InheritanceTest {

    @Test
    fun inheritsPostureStoolAndSceneFromLatestSaved() {
        val records = listOf(
            testRecord(
                id = "a",
                occurredAt = 1_000L,
                posture = Posture.SIT,
                stool = Stool.USED,
                scene = Scene.COMPANY,
            ),
            testRecord(id = "b", occurredAt = 2_000L, posture = Posture.SQUAT, scene = Scene.HOME),
        )
        val defaults = Inheritance.defaultsFor(records)
        assertEquals(Posture.SQUAT, defaults.posture)
        assertNull(defaults.stool)
        assertEquals(Scene.HOME, defaults.scene)
        assertNull(defaults.sceneCustom)
    }

    @Test
    fun latestSavedIsChosenByOccurredAt() {
        val older = testRecord(id = "older", occurredAt = 100L, createdAt = 9_000L, scene = Scene.HOME)
        val newer = testRecord(id = "newer", occurredAt = 200L, createdAt = 1_000L, scene = Scene.PUBLIC)
        assertEquals(Scene.PUBLIC, Inheritance.defaultsFor(listOf(older, newer)).scene)
    }

    @Test
    fun trashedRecordIsNotInheritanceSource() {
        val trashed = testRecord(
            id = "trashed",
            occurredAt = 5_000L,
            posture = Posture.SIT,
            stool = Stool.USED,
            scene = Scene.OUTDOOR,
            status = RecordStatus.TRASHED,
            deletedAt = 5_100L,
        )
        val saved = testRecord(
            id = "saved",
            occurredAt = 1_000L,
            posture = Posture.SIT,
            stool = Stool.USED,
            scene = Scene.COMPANY,
        )
        val defaults = Inheritance.defaultsFor(listOf(trashed, saved))
        assertEquals(Scene.COMPANY, defaults.scene)
        assertEquals(Posture.SIT, defaults.posture)
        assertEquals(Stool.USED, defaults.stool)
    }

    @Test
    fun trashedOnlyHistoryYieldsEmptyDefaults() {
        val trashed = testRecord(
            id = "trashed",
            occurredAt = 5_000L,
            posture = Posture.SIT,
            scene = Scene.OUTDOOR,
            status = RecordStatus.TRASHED,
            deletedAt = 5_100L,
        )
        val defaults = Inheritance.defaultsFor(listOf(trashed))
        assertTrue(defaults.isEmpty)
        assertNull(defaults.posture)
        assertNull(defaults.scene)
    }

    @Test
    fun noHistoryYieldsEmptyDefaults() {
        val defaults = Inheritance.defaultsFor(emptyList())
        assertTrue(defaults.isEmpty)
    }

    @Test
    fun appliedDraftKeepsShapeColorEaseFeelingUnselected() {
        val records = listOf(
            testRecord(
                id = "a",
                occurredAt = 1_000L,
                posture = Posture.SIT,
                stool = Stool.USED,
                scene = Scene.COMPANY,
                sceneCustom = "不该被继承的自定义名",
            ),
        )
        val defaults = Inheritance.defaultsFor(records)
        val draft = Inheritance.applyTo(Draft(), defaults)
        assertEquals(Posture.SIT, draft.posture)
        assertEquals(Stool.USED, draft.stool)
        assertEquals(Scene.COMPANY, draft.scene)
        assertNull(draft.shape)
        assertNull(draft.color)
        assertNull(draft.ease)
        assertNull(draft.feeling)
    }

    @Test
    fun sceneCustomInheritedOnlyForOtherScene() {
        val other = testRecord(occurredAt = 1_000L, scene = Scene.OTHER, sceneCustom = "外婆家")
        assertEquals("外婆家", Inheritance.defaultsFor(listOf(other)).sceneCustom)
        val home = testRecord(occurredAt = 1_000L, scene = Scene.HOME, sceneCustom = "外婆家")
        assertNull(Inheritance.defaultsFor(listOf(home)).sceneCustom)
    }

    @Test
    fun stoolNormalizedWhenInherited() {
        val squatWithStool = testRecord(occurredAt = 1_000L, posture = Posture.SQUAT, stool = Stool.USED)
        assertNull(Inheritance.defaultsFor(listOf(squatWithStool)).stool)
    }

    @Test
    fun latestSavedReturnsNullWhenNothingSaved() {
        assertNull(Inheritance.latestSaved(emptyList()))
        assertNull(
            Inheritance.latestSaved(
                listOf(testRecord(status = RecordStatus.TRASHED, deletedAt = 10L)),
            ),
        )
    }
}
