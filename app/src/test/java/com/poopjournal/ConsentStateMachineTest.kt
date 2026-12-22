package com.poopjournal

import com.poopjournal.domain.ClearKind
import com.poopjournal.domain.ClearPolicy
import com.poopjournal.domain.ClearStep
import com.poopjournal.domain.Consent
import com.poopjournal.domain.ConsentEvent
import com.poopjournal.domain.ConsentState
import com.poopjournal.domain.ResumeAction
import com.poopjournal.domain.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsentStateMachineTest {

    @Test
    fun initialStateIsUnknown() {
        assertEquals(ConsentState.UNKNOWN, Consent.initial())
        assertFalse(Consent.storageAllowed(ConsentState.UNKNOWN))
        assertTrue(Consent.needsConsentScreen(ConsentState.UNKNOWN))
    }

    @Test
    fun agreeFromUnknownLeadsToAgreed() {
        assertEquals(ConsentState.AGREED, Consent.transition(ConsentState.UNKNOWN, ConsentEvent.AGREE))
        assertTrue(Consent.storageAllowed(ConsentState.AGREED))
        assertTrue(Consent.canEnterApp(ConsentState.AGREED))
        assertFalse(Consent.needsConsentScreen(ConsentState.AGREED))
    }

    @Test
    fun declineStaysPendingAndBlocksStorage() {
        val declined = Consent.transition(ConsentState.UNKNOWN, ConsentEvent.DECLINE)
        assertEquals(ConsentState.PENDING, declined)
        assertFalse(Consent.storageAllowed(declined))
        assertFalse(Consent.canEnterApp(declined))
        assertTrue(Consent.needsConsentScreen(declined))
        // 拒绝后仍可再次同意
        assertEquals(ConsentState.AGREED, Consent.transition(declined, ConsentEvent.AGREE))
    }

    @Test
    fun pendingKeepsStorageBlocked() {
        assertFalse(Consent.storageAllowed(ConsentState.PENDING))
        assertEquals(ConsentState.PENDING, Consent.transition(ConsentState.PENDING, ConsentEvent.DECLINE))
    }

    @Test
    fun revokeConfirmedMovesAgreedToRevoking() {
        val revoking = Consent.transition(ConsentState.AGREED, ConsentEvent.REVOKE_CONFIRMED)
        assertEquals(ConsentState.REVOKING, revoking)
        assertFalse(Consent.storageAllowed(revoking))
        assertFalse(Consent.canEnterApp(revoking))
        assertTrue(Consent.isClearing(revoking))
    }

    @Test
    fun revokingDoesNotBecomeAgreedByAccident() {
        assertEquals(ConsentState.REVOKING, Consent.transition(ConsentState.REVOKING, ConsentEvent.AGREE))
        assertEquals(ConsentState.REVOKING, Consent.transition(ConsentState.REVOKING, ConsentEvent.DECLINE))
        assertFalse(Consent.storageAllowed(ConsentState.REVOKING))
    }

    @Test
    fun clearCompletedReturnsToPending() {
        val done = Consent.transition(ConsentState.REVOKING, ConsentEvent.CLEAR_COMPLETED)
        assertEquals(ConsentState.PENDING, done)
        assertTrue(Consent.needsConsentScreen(done))
        assertFalse(Consent.storageAllowed(done))
    }

    @Test
    fun revokeRequiresAgreedState() {
        assertEquals(ConsentState.UNKNOWN, Consent.transition(ConsentState.UNKNOWN, ConsentEvent.REVOKE_CONFIRMED))
        assertEquals(ConsentState.PENDING, Consent.transition(ConsentState.PENDING, ConsentEvent.REVOKE_CONFIRMED))
    }

    @Test
    fun clearRequiresCheckedConfirmBox() {
        assertTrue(ClearPolicy.canExecute(confirmChecked = true))
        assertFalse(ClearPolicy.canExecute(confirmChecked = false))
    }

    @Test
    fun revokeStepsCoverEveryStoreArea() {
        val steps = ClearPolicy.steps(ClearKind.REVOKE)
        assertEquals(
            listOf(
                ClearStep.RECORDS,
                ClearStep.TRASH,
                ClearStep.DRAFT,
                ClearStep.STATS_CACHE,
                ClearStep.EXPORT_TEMP,
                ClearStep.DB_KEY,
                ClearStep.DEVICE_ID,
                ClearStep.AUDIT_LOG,
            ),
            steps,
        )
        assertEquals(ClearPolicy.REVOKE_STEPS, steps)
    }

    @Test
    fun clearAllStepsResetRecordsButNotDeviceId() {
        val steps = ClearPolicy.steps(ClearKind.CLEAR_ALL)
        assertTrue(steps.contains(ClearStep.RECORDS))
        assertTrue(steps.contains(ClearStep.DB_KEY))
        assertFalse(steps.contains(ClearStep.DEVICE_ID))
    }

    @Test
    fun revokeMarksInProgressAndKeepsRevokingUntilFinished() {
        val settings = Settings(consentState = ConsentState.AGREED, ageConfirmed = true, statsEnabled = true, deviceId = "dev-1")
        val inProgress = ClearPolicy.markInProgress(settings, ClearKind.REVOKE)

        assertEquals(ConsentState.REVOKING, inProgress.consentState)
        assertTrue(inProgress.revokeInProgress)
        assertEquals(ResumeAction.CONTINUE_REVOKE, ClearPolicy.resumeAction(inProgress))
        assertEquals(ConsentState.REVOKING, Consent.transition(inProgress.consentState, ConsentEvent.AGREE))

        val finished = ClearPolicy.markFinished(inProgress, ClearKind.REVOKE)
        assertEquals(ConsentState.PENDING, finished.consentState)
        assertFalse(finished.revokeInProgress)
        assertFalse(finished.clearInProgress)
        assertFalse(finished.ageConfirmed)
        assertFalse(finished.statsEnabled)
        assertEquals("", finished.deviceId)
        assertNull(finished.consentAt)
        assertEquals(ResumeAction.NONE, ClearPolicy.resumeAction(finished))
    }

    @Test
    fun clearInProgressResumesAfterCrash() {
        val settings = Settings(consentState = ConsentState.AGREED)
        val inProgress = ClearPolicy.markInProgress(settings, ClearKind.CLEAR_ALL)
        assertTrue(inProgress.clearInProgress)
        assertEquals(ConsentState.AGREED, inProgress.consentState)
        assertEquals(ResumeAction.CONTINUE_CLEAR, ClearPolicy.resumeAction(inProgress))

        val finished = ClearPolicy.markFinished(inProgress, ClearKind.CLEAR_ALL)
        assertFalse(finished.clearInProgress)
        assertEquals(ConsentState.AGREED, finished.consentState)
        assertEquals(ResumeAction.NONE, ClearPolicy.resumeAction(finished))
    }

    @Test
    fun revokingStateAloneAlsoTriggersResume() {
        val settings = Settings(consentState = ConsentState.REVOKING, revokeInProgress = false)
        assertEquals(ResumeAction.CONTINUE_REVOKE, ClearPolicy.resumeAction(settings))
    }
}
