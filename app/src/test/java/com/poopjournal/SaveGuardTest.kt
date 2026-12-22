package com.poopjournal

import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Draft
import com.poopjournal.domain.Ease
import com.poopjournal.domain.SaveDecision
import com.poopjournal.domain.SaveGuard
import com.poopjournal.domain.Shape
import com.poopjournal.domain.SingleDraftSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveGuardTest {

    private val now = 1_700_000_000_000L
    private val minute = 60_000L

    private fun guard(): SaveGuard {
        var counter = 0
        return SaveGuard { counter += 1; "uuid-$counter" }
    }

    @Test
    fun oneInteractionProducesSingleKey() {
        val guard = guard()
        guard.beginInteraction()
        val first = guard.idempotencyKey()
        val second = guard.idempotencyKey()
        assertEquals("uuid-1", first)
        assertEquals(first, second)
    }

    @Test
    fun newInteractionProducesNewKey() {
        val guard = guard()
        val first = guard.idempotencyKey()
        guard.endInteraction()
        val second = guard.idempotencyKey()
        assertEquals("uuid-1", first)
        assertEquals("uuid-2", second)
        assertNotEquals(first, second)
    }

    @Test
    fun fiveClicksProduceExactlyOneSave() {
        val guard = guard()
        guard.beginInteraction()
        val decisions = (1..5).map { guard.requestSave(lastSavedCreatedAt = null, now = now) }
        val saves = decisions.filterIsInstance<SaveDecision.Save>()
        val duplicates = decisions.filterIsInstance<SaveDecision.AlreadySaved>()
        assertEquals(1, saves.size)
        assertEquals(4, duplicates.size)
        assertEquals("uuid-1", saves.first().id)
        assertTrue(duplicates.all { it.id == "uuid-1" })
    }

    @Test
    fun duplicateWindowHitsAtFourFiftyNine() {
        val last = now - (4 * minute + 59_000L)
        val guard = guard()
        val decision = guard.requestSave(lastSavedCreatedAt = last, now = now)
        assertTrue(decision is SaveDecision.DuplicateWithinWindow)
        assertEquals(last, (decision as SaveDecision.DuplicateWithinWindow).lastSavedCreatedAt)
        assertTrue(SaveGuard.isWithinDuplicateWindow(last, now))
    }

    @Test
    fun duplicateWindowMissesAtFiveOhOne() {
        val last = now - (5 * minute + 1_000L)
        val guard = guard()
        val decision = guard.requestSave(lastSavedCreatedAt = last, now = now)
        assertTrue(decision is SaveDecision.Save)
        assertTrue(!SaveGuard.isWithinDuplicateWindow(last, now))
    }

    @Test
    fun duplicateWindowBoundaryAtExactlyFiveMinutes() {
        val last = now - 5 * minute
        assertEquals(false, SaveGuard.isWithinDuplicateWindow(last, now))
        assertEquals(true, SaveGuard.isWithinDuplicateWindow(last + 1L, now))
    }

    @Test
    fun acceptAnotherSavesOnceWithSameKey() {
        val guard = guard()
        val last = now - minute
        val blocked = guard.requestSave(lastSavedCreatedAt = last, now = now)
        assertTrue(blocked is SaveDecision.DuplicateWithinWindow)
        val accepted = guard.acceptAnother()
        assertEquals("uuid-1", accepted.id)
        val again = guard.requestSave(lastSavedCreatedAt = last, now = now)
        assertTrue(again is SaveDecision.AlreadySaved)
        assertEquals("uuid-1", (again as SaveDecision.AlreadySaved).id)
    }

    @Test
    fun cancelPendingDoesNotWrite() {
        val guard = guard()
        val last = now - minute
        guard.requestSave(lastSavedCreatedAt = last, now = now)
        guard.cancelPending()
        assertTrue(!guard.savedInInteraction)
        val retry = guard.requestSave(lastSavedCreatedAt = null, now = now)
        assertTrue(retry is SaveDecision.Save)
    }

    @Test
    fun draftSlotAlwaysHoldsAtMostOneDraft() {
        val slot = SingleDraftSlot()
        assertEquals(0, slot.count)
        assertNull(slot.peek())

        slot.put(Draft(shape = Shape.SMOOTH, color = ColorTone.BROWN))
        assertEquals(1, slot.count)
        // 新草稿覆盖旧草稿：形状变成软团、新增顺畅度，条数仍为 1
        slot.put(Draft(shape = Shape.SOFT_BLOB, color = ColorTone.BROWN, ease = Ease.SMOOTH))
        assertEquals(1, slot.count)
        assertEquals(Shape.SOFT_BLOB, slot.peek()?.shape)

        slot.put(Draft(shape = Shape.WATERY, color = ColorTone.BROWN, ease = Ease.SMOOTH))
        assertEquals(1, slot.count)
        val kept = slot.peek()
        assertEquals(Shape.WATERY, kept?.shape)
        assertEquals(Ease.SMOOTH, kept?.ease)
    }

    @Test
    fun draftSlotClearedOnSaveOrDiscard() {
        val slot = SingleDraftSlot()
        slot.put(Draft(shape = Shape.SMOOTH))
        slot.clear()
        assertEquals(0, slot.count)
        assertNull(slot.peek())
    }

    @Test
    fun savedInteractionDoesNotRepeatAfterSave() {
        val guard = guard()
        val decision = guard.requestSave(lastSavedCreatedAt = null, now = now)
        assertTrue(decision is SaveDecision.Save)
        assertTrue(guard.savedInInteraction)
        val second = guard.requestSave(lastSavedCreatedAt = null, now = now)
        assertTrue(second is SaveDecision.AlreadySaved)
    }
}
