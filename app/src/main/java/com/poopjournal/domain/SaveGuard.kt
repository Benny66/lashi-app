package com.poopjournal.domain

import java.util.UUID

/** 保存结算结果。 */
sealed interface SaveDecision {
    /** 允许写入新记录，幂等键 = [id]。 */
    data class Save(val id: String) : SaveDecision

    /** 同一次保存交互内重复调用：不重复写入，返回首次的结果。 */
    data class AlreadySaved(val id: String) : SaveDecision

    /** 距上一条 `SAVED` 记录的 `created_at` 不足 5 分钟，需要弹三选一。 */
    data class DuplicateWithinWindow(val id: String, val lastSavedCreatedAt: Long) : SaveDecision
}

/**
 * 保存守卫：UUID 幂等键 + 5 分钟防重窗口。
 *
 * 一次保存交互（进入记录器 → 点保存结算）只生成一个 UUID；同一交互内重复调用返回同一结果，
 * 保证连点只产生 1 条记录。交互结束后调用 [endInteraction]，下一次交互才生成新的键。
 */
class SaveGuard(
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private var interactionKey: String? = null
    private var saved = false

    /** 开始一次新的保存交互。 */
    fun beginInteraction() {
        interactionKey = null
        saved = false
    }

    /** 本次交互的幂等键；同一交互内重复调用返回同一值。 */
    fun idempotencyKey(): String {
        val existing = interactionKey
        if (existing != null) return existing
        val created = newId()
        interactionKey = created
        return created
    }

    /** 本次交互是否已写入（连点保护）。 */
    val savedInInteraction: Boolean get() = saved

    /**
     * 点保存结算。
     *
     * - 已在本交互内写入 → [SaveDecision.AlreadySaved]（同一 id，不重复写）
     * - 距上一条 `SAVED` 的 `created_at` 不足 5 分钟 → [SaveDecision.DuplicateWithinWindow]
     * - 否则 → [SaveDecision.Save]，并标记本次交互已写入
     */
    fun requestSave(lastSavedCreatedAt: Long?, now: Long): SaveDecision {
        val key = idempotencyKey()
        if (saved) return SaveDecision.AlreadySaved(key)
        if (lastSavedCreatedAt != null && isWithinDuplicateWindow(lastSavedCreatedAt, now)) {
            return SaveDecision.DuplicateWithinWindow(key, lastSavedCreatedAt)
        }
        saved = true
        return SaveDecision.Save(key)
    }

    /** 防重弹窗选「再记一笔」后放行本次交互（沿用同一个幂等键）。 */
    fun acceptAnother(): SaveDecision.Save {
        val key = idempotencyKey()
        saved = true
        return SaveDecision.Save(key)
    }

    /** 防重弹窗选「取消」：本次交互不写入。 */
    fun cancelPending() {
        saved = false
    }

    /** 保存交互结束（成功落库或离开记录器）；下次交互生成新的幂等键。 */
    fun endInteraction() {
        interactionKey = null
        saved = false
    }

    companion object {
        /** 防重窗口：5 分钟。 */
        const val DUPLICATE_WINDOW_MS: Long = 5L * 60L * 1000L

        /** 距上一条 `SAVED` 记录的 `created_at` 是否不足 5 分钟（4:59 命中 / 5:00 起不命中）。 */
        fun isWithinDuplicateWindow(lastSavedCreatedAt: Long, now: Long): Boolean {
            val delta = now - lastSavedCreatedAt
            return delta in 0L until DUPLICATE_WINDOW_MS
        }
    }
}

/**
 * 草稿槽：至多 1 条，新草稿覆盖旧草稿；保存成功或丢弃后清除。
 */
class SingleDraftSlot {
    private var draft: Draft? = null

    val count: Int get() = if (draft == null) 0 else 1

    fun put(draft: Draft): Draft {
        this.draft = draft
        return draft
    }

    fun peek(): Draft? = draft

    fun clear() {
        draft = null
    }
}
