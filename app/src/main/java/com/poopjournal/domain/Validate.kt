package com.poopjournal.domain

import java.util.UUID

/** 可注入时钟：JVM 单测注入固定时间。 */
fun interface Clock {
    fun nowMillis(): Long
}

/** 固定时钟（单测 / 回放用）。 */
class FixedClock(var now: Long) : Clock {
    override fun nowMillis(): Long = now
}

/** 校验错误 / 提示键（页面按 key 取文案，不比对文本）。 */
object ErrorKeys {
    const val TIME_AFTER_NOW: String = "time_after_now"
    const val NOTE_TRUNCATED: String = "note_truncated"
    const val SCENE_CUSTOM_EMPTY: String = "scene_custom_empty"
    const val SCENE_CUSTOM_TOO_LONG: String = "scene_custom_too_long"
    const val SCENE_CUSTOM_DUPLICATE: String = "scene_custom_duplicate"
    const val SHAPE_MISSING: String = "shape_missing"
    const val COLOR_MISSING: String = "color_missing"
    const val EASE_MISSING: String = "ease_missing"
}

/** 一条校验结果：`fatal = true` 表示拒绝写入。 */
data class Violation(
    val key: String,
    val field: String,
    val fatal: Boolean = false,
)

data class TimeCheck(
    val occurredAt: Long,
    val errorKey: String?,
)

data class NoteCheck(
    val note: String?,
    val truncated: Boolean,
)

data class SceneCustomCheck(
    val value: String?,
    val errorKey: String?,
)

data class RecordValidation(
    val record: PoopRecord,
    val violations: List<Violation>,
    val occurredAt: Long,
) {
    val accepted: Boolean get() = violations.none { it.fatal }
    fun hasKey(key: String): Boolean = violations.any { it.key == key }
    fun keys(): List<String> = violations.map { it.key }
}

data class DraftValidation(
    val draft: Draft,
    val violations: List<Violation>,
    val occurredAt: Long,
) {
    val canSave: Boolean get() = violations.none { it.fatal }
    fun hasKey(key: String): Boolean = violations.any { it.key == key }
    fun keys(): List<String> = violations.map { it.key }
}

/**
 * 写入前的校验与归一化（纯函数，全部可 JVM 单测）。
 */
object Validate {

    const val NOTE_MAX: Int = 200
    const val SCENE_CUSTOM_MAX: Int = 10
    const val MINUTE_MS: Long = 60_000L

    /** 分钟精度向下取整。 */
    fun floorToMinute(millis: Long): Long = millis - Math.floorMod(millis, MINUTE_MS)

    /**
     * 发生时间：分钟精度，且不得晚于当前时间。
     * 非法时返回错误键 [ErrorKeys.TIME_AFTER_NOW] 与回退值（上一次有效值，缺省为当前时间分钟）。
     */
    fun normalizeOccurredAt(candidate: Long, now: Long, lastValid: Long? = null): TimeCheck {
        val floored = floorToMinute(candidate)
        return if (floored > now) {
            TimeCheck(floorToMinute(lastValid ?: now), ErrorKeys.TIME_AFTER_NOW)
        } else {
            TimeCheck(floored, null)
        }
    }

    /** 备注：超过 200 字截断并给出提示键。 */
    fun normalizeNote(raw: String?): NoteCheck {
        if (raw == null) return NoteCheck(null, false)
        val count = raw.codePointCount(0, raw.length)
        if (count <= NOTE_MAX) return NoteCheck(raw, false)
        val end = raw.offsetByCodePoints(0, NOTE_MAX)
        return NoteCheck(raw.substring(0, end), true)
    }

    /**
     * 自定义场景：<= 10 字，仅 `scene = OTHER` 可非空；为空 / 超长 / 与已有名称（内置场景名 + 历史）重名时拒绝。
     * 拒绝时返回 `value = null`（不写入该自定义项）与错误键。
     */
    fun checkSceneCustom(
        raw: String?,
        scene: Scene?,
        history: List<String> = emptyList(),
        builtinNames: List<String> = Scene.entries.map { it.label },
    ): SceneCustomCheck {
        if (scene != Scene.OTHER) return SceneCustomCheck(null, null)
        if (raw == null) return SceneCustomCheck(null, null)
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return SceneCustomCheck(null, ErrorKeys.SCENE_CUSTOM_EMPTY)
        if (trimmed.codePointCount(0, trimmed.length) > SCENE_CUSTOM_MAX) {
            return SceneCustomCheck(null, ErrorKeys.SCENE_CUSTOM_TOO_LONG)
        }
        if (history.any { it == trimmed } || builtinNames.any { it == trimmed }) {
            return SceneCustomCheck(null, ErrorKeys.SCENE_CUSTOM_DUPLICATE)
        }
        return SceneCustomCheck(trimmed, null)
    }

    /** 异常特征：含 `NONE` 时清空其余项；结果按枚举序稳定输出。 */
    fun normalizeMarkers(markers: Set<Marker>): Set<Marker> {
        val effective = if (Marker.NONE in markers) setOf(Marker.NONE) else markers
        return Marker.entries.filter { it in effective }.toSet()
    }

    /** 脚凳：仅 `posture = SIT` 保留，其余姿势归一化为 null。 */
    fun normalizeStool(posture: Posture?, stool: Stool?): Stool? =
        if (posture == Posture.SIT) stool else null

    /** 必填缺项（按固定顺序 形状 → 颜色 → 顺畅度），返回字段代码名。 */
    fun missingRequiredFields(draft: Draft): List<String> = buildList {
        if (draft.shape == null) add("shape")
        if (draft.color == null) add("color")
        if (draft.ease == null) add("ease")
    }

    /** 必填缺项的选项标签（用于「还差：颜色、顺畅度」）。 */
    fun missingRequiredLabels(draft: Draft): List<String> = buildList {
        if (draft.shape == null) add("形状")
        if (draft.color == null) add("颜色")
        if (draft.ease == null) add("顺畅度")
    }

    /** 草稿校验与归一化（保存前调用）。必填未满即为 fatal，不得写库。 */
    fun validateDraft(
        draft: Draft,
        now: Long,
        lastValidOccurredAt: Long? = null,
        customSceneHistory: List<String> = emptyList(),
    ): DraftValidation {
        val violations = mutableListOf<Violation>()

        if (draft.shape == null) violations += Violation(ErrorKeys.SHAPE_MISSING, "shape", fatal = true)
        if (draft.color == null) violations += Violation(ErrorKeys.COLOR_MISSING, "color", fatal = true)
        if (draft.ease == null) violations += Violation(ErrorKeys.EASE_MISSING, "ease", fatal = true)

        val time = normalizeOccurredAt(draft.occurredAt ?: now, now, lastValidOccurredAt)
        val timeError = time.errorKey
        if (timeError != null) violations += Violation(timeError, "occurred_at")

        val note = normalizeNote(draft.note)
        if (note.truncated) violations += Violation(ErrorKeys.NOTE_TRUNCATED, "note")

        val sceneCustom = checkSceneCustom(draft.sceneCustom, draft.scene, customSceneHistory)
        val sceneCustomError = sceneCustom.errorKey
        if (sceneCustomError != null) violations += Violation(sceneCustomError, "scene_custom")

        val normalized = draft.copy(
            occurredAt = time.occurredAt,
            note = note.note,
            sceneCustom = sceneCustom.value,
            stool = normalizeStool(draft.posture, draft.stool),
            abnormalMarkers = normalizeMarkers(draft.abnormalMarkers),
        )
        return DraftValidation(normalized, violations, time.occurredAt)
    }

    /** 已成形记录的校验与归一化（编辑 / 落库前调用）。必填字段为强类型，因此不会出现 fatal。 */
    fun validateRecord(
        record: PoopRecord,
        now: Long,
        lastValidOccurredAt: Long? = null,
        customSceneHistory: List<String> = emptyList(),
    ): RecordValidation {
        val violations = mutableListOf<Violation>()

        val time = normalizeOccurredAt(record.occurredAt, now, lastValidOccurredAt)
        val timeError = time.errorKey
        if (timeError != null) violations += Violation(timeError, "occurred_at")

        val note = normalizeNote(record.note)
        if (note.truncated) violations += Violation(ErrorKeys.NOTE_TRUNCATED, "note")

        val sceneCustom = checkSceneCustom(record.sceneCustom, record.scene, customSceneHistory)
        val sceneCustomError = sceneCustom.errorKey
        if (sceneCustomError != null) violations += Violation(sceneCustomError, "scene_custom")

        val normalized = record.copy(
            occurredAt = time.occurredAt,
            note = note.note,
            sceneCustom = sceneCustom.value,
            stool = normalizeStool(record.posture, record.stool),
            abnormalMarkers = normalizeMarkers(record.abnormalMarkers),
            schemaVersion = SCHEMA_VERSION,
        )
        return RecordValidation(normalized, violations, time.occurredAt)
    }

    /** 由通过校验的草稿组装一条 `SAVED` 记录（`id` 用保存交互的幂等键）。 */
    fun toNewRecord(
        draft: Draft,
        id: String,
        now: Long,
        occurredAt: Long = draft.occurredAt ?: now,
    ): PoopRecord = PoopRecord(
        id = id,
        occurredAt = floorToMinute(occurredAt),
        shape = draft.shape ?: Shape.SMOOTH,
        color = draft.color ?: ColorTone.BROWN,
        abnormalMarkers = normalizeMarkers(draft.abnormalMarkers),
        ease = draft.ease ?: Ease.SMOOTH,
        duration = draft.duration,
        feeling = draft.feeling,
        posture = draft.posture,
        stool = normalizeStool(draft.posture, draft.stool),
        scene = draft.scene,
        sceneCustom = checkSceneCustom(draft.sceneCustom, draft.scene).value,
        note = normalizeNote(draft.note).note,
        status = RecordStatus.SAVED,
        deletedAt = null,
        createdAt = now,
        updatedAt = now,
        version = 1,
        schemaVersion = SCHEMA_VERSION,
    )
}

/** 幂等键生成器（生产用 UUID v4；单测注入确定性实现）。 */
fun interface IdGenerator {
    fun next(): String
}

/** 默认幂等键 / 主键生成器：UUID v4。 */
object UuidGenerator : IdGenerator {
    override fun next(): String = UUID.randomUUID().toString()
}
