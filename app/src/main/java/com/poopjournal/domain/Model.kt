package com.poopjournal.domain

/** 当前结构版本（`poop_record.schema_version` 与导出 JSON 顶层 `schema_version`）。 */
const val SCHEMA_VERSION: Int = 1

/**
 * 一条记录，字段与 design.md「字段表 · `poop_record`」逐一对应。
 *
 * - `id`：UUID v4，主键兼幂等键
 * - `occurredAt`：epoch ms，分钟精度（由 `Validate` 归一化），<= now
 * - `status`：仅 `SAVED` / `TRASHED`；`deletedAt` 在 `TRASHED` 时非空
 * - `version`：起始 1，每次编辑 +1
 */
data class PoopRecord(
    val id: String = "",
    val occurredAt: Long = 0L,
    val shape: Shape = Shape.SMOOTH,
    val color: ColorTone = ColorTone.BROWN,
    val abnormalMarkers: Set<Marker> = emptySet(),
    val ease: Ease = Ease.SMOOTH,
    val duration: DurationBucket? = null,
    val feeling: Feeling? = null,
    val posture: Posture? = null,
    val stool: Stool? = null,
    val scene: Scene? = null,
    val sceneCustom: String? = null,
    val note: String? = null,
    val status: RecordStatus = RecordStatus.SAVED,
    val deletedAt: Long? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val version: Int = 1,
    val schemaVersion: Int = SCHEMA_VERSION,
) {
    val isSaved: Boolean get() = status == RecordStatus.SAVED
}

/** 草稿（单条，恒 <= 1 条）。字段取自字段表 `draft` 表列。 */
data class Draft(
    val shape: Shape? = null,
    val color: ColorTone? = null,
    val abnormalMarkers: Set<Marker> = emptySet(),
    val ease: Ease? = null,
    val duration: DurationBucket? = null,
    val feeling: Feeling? = null,
    val posture: Posture? = null,
    val stool: Stool? = null,
    val scene: Scene? = null,
    val sceneCustom: String? = null,
    val note: String? = null,
    val occurredAt: Long? = null,
    val updatedAt: Long = 0L,
) {
    /** 是否有任意选择（有选择才需要落草稿）。 */
    val hasAnySelection: Boolean
        get() = shape != null || color != null || ease != null || feeling != null ||
            duration != null || posture != null || stool != null || scene != null ||
            abnormalMarkers.isNotEmpty() || !sceneCustom.isNullOrBlank() || !note.isNullOrBlank()
}

/** 设置（单行，`id = 1`）。默认值见字段表 `settings`。 */
data class Settings(
    val consentState: ConsentState = ConsentState.UNKNOWN,
    val consentAt: Long? = null,
    val ageConfirmed: Boolean = false,
    val statsEnabled: Boolean = false,
    val deviceId: String = "",
    val listMode: Boolean = false,
    val vibrateEnabled: Boolean = true,
    val motionOverride: MotionOverride = MotionOverride.AUTO,
    val cipherMode: CipherMode? = null,
    val clearInProgress: Boolean = false,
    val revokeInProgress: Boolean = false,
    val lastSavedAt: Long? = null,
    val customSceneHistory: List<String> = emptyList(),
    val schemaVersion: Int = SCHEMA_VERSION,
)
