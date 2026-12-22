package com.poopjournal.domain

/** 同意状态机事件。 */
enum class ConsentEvent {
    /** 双勾选 + 「同意并开始」。 */
    AGREE,

    /** 同意页「拒绝」（仅可看政策与退出）。 */
    DECLINE,

    /** 「我的 → 隐私 → 撤回同意」二次确认通过。 */
    REVOKE_CONFIRMED,

    /** 撤回 / 清空流程执行完毕。 */
    CLEAR_COMPLETED,
}

/** 清空清单步骤（撤回与清空共用同一套原子步骤）。 */
enum class ClearStep {
    RECORDS,
    TRASH,
    DRAFT,
    STATS_CACHE,
    EXPORT_TEMP,
    DB_KEY,
    DEVICE_ID,
    AUDIT_LOG,
}

/** 清空种类：清空全部记录 / 撤回同意。 */
enum class ClearKind {
    CLEAR_ALL,
    REVOKE,
}

/** 启动时的续做动作（清空中断后继续）。 */
enum class ResumeAction {
    CONTINUE_REVOKE,
    CONTINUE_CLEAR,
    NONE,
}

/**
 * 同意状态机（design.md「状态机 · 同意」）：
 *
 * - `UNKNOWN`（冷启动）→ 双勾选 + 确认 `AGREED`；拒绝 → `PENDING`
 * - `PENDING`（未同意 / 已拒绝）→ 双勾选 + 确认 `AGREED`
 * - `AGREED` → 撤回同意 + 二次确认 → `REVOKING`
 * - `REVOKING`（清空中，含中断续做）→ 清空完成 → `PENDING`
 */
object Consent {

    fun initial(): ConsentState = ConsentState.UNKNOWN

    fun transition(state: ConsentState, event: ConsentEvent): ConsentState = when (event) {
        ConsentEvent.AGREE ->
            if (state == ConsentState.UNKNOWN || state == ConsentState.PENDING) ConsentState.AGREED else state

        ConsentEvent.DECLINE ->
            if (state == ConsentState.UNKNOWN || state == ConsentState.PENDING) ConsentState.PENDING else state

        ConsentEvent.REVOKE_CONFIRMED ->
            if (state == ConsentState.AGREED) ConsentState.REVOKING else state

        ConsentEvent.CLEAR_COMPLETED ->
            if (state == ConsentState.REVOKING) ConsentState.PENDING else state
    }

    /** 未 `AGREED` 前不得建库、不得写任何文件。 */
    fun storageAllowed(state: ConsentState): Boolean = state == ConsentState.AGREED

    /** 可进入时间线 / 记录器（`REVOKING` 期间不得进入）。 */
    fun canEnterApp(state: ConsentState): Boolean = state == ConsentState.AGREED

    /** 需要展示同意页（拒绝后仅可看政策与退出）。 */
    fun needsConsentScreen(state: ConsentState): Boolean = state != ConsentState.AGREED

    /** 撤回清空中 / 清空中：停留在流程页，不得回到可用界面。 */
    fun isClearing(state: ConsentState): Boolean = state == ConsentState.REVOKING
}

/**
 * 清空 / 撤回策略：清空清单、续做标记、二次确认勾选框。
 */
object ClearPolicy {

    /** 撤回同意：清空记录、回收站、草稿、统计缓存、导出临时文件、数据库密钥、随机设备 ID、动作日志。 */
    val REVOKE_STEPS: List<ClearStep> = listOf(
        ClearStep.RECORDS,
        ClearStep.TRASH,
        ClearStep.DRAFT,
        ClearStep.STATS_CACHE,
        ClearStep.EXPORT_TEMP,
        ClearStep.DB_KEY,
        ClearStep.DEVICE_ID,
        ClearStep.AUDIT_LOG,
    )

    /** 清空全部记录：同撤回，但不重置同意状态与年龄确认。 */
    val CLEAR_ALL_STEPS: List<ClearStep> = listOf(
        ClearStep.RECORDS,
        ClearStep.TRASH,
        ClearStep.DRAFT,
        ClearStep.STATS_CACHE,
        ClearStep.EXPORT_TEMP,
        ClearStep.DB_KEY,
        ClearStep.AUDIT_LOG,
    )

    fun steps(kind: ClearKind): List<ClearStep> =
        if (kind == ClearKind.REVOKE) REVOKE_STEPS else CLEAR_ALL_STEPS

    /** 清空二次确认：必须勾选确认框才可执行（默认未勾选）。 */
    fun canExecute(confirmChecked: Boolean): Boolean = confirmChecked

    /** 落盘续做标记（清空中断后下次启动继续）。 */
    fun markInProgress(settings: Settings, kind: ClearKind): Settings =
        if (kind == ClearKind.REVOKE) {
            settings.copy(consentState = ConsentState.REVOKING, revokeInProgress = true, clearInProgress = true)
        } else {
            settings.copy(clearInProgress = true)
        }

    /** 清空完成：清掉续做标记；撤回时同意状态回到 `PENDING` 并重置年龄确认与统计开关。 */
    fun markFinished(settings: Settings, kind: ClearKind): Settings =
        if (kind == ClearKind.REVOKE) {
            settings.copy(
                consentState = ConsentState.PENDING,
                consentAt = null,
                ageConfirmed = false,
                statsEnabled = false,
                deviceId = "",
                revokeInProgress = false,
                clearInProgress = false,
                lastSavedAt = null,
                customSceneHistory = emptyList(),
            )
        } else {
            settings.copy(
                clearInProgress = false,
                revokeInProgress = false,
                lastSavedAt = null,
                customSceneHistory = emptyList(),
            )
        }

    /** 启动时判定续做动作；撤回清空未完成时保持 `REVOKING`。 */
    fun resumeAction(settings: Settings): ResumeAction = when {
        settings.revokeInProgress || settings.consentState == ConsentState.REVOKING -> ResumeAction.CONTINUE_REVOKE
        settings.clearInProgress -> ResumeAction.CONTINUE_CLEAR
        else -> ResumeAction.NONE
    }
}
