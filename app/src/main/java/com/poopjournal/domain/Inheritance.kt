package com.poopjournal.domain

/** 进入记录器时的默认继承值：仅姿势（含脚凳）与场景。 */
data class InheritedDefaults(
    val posture: Posture? = null,
    val stool: Stool? = null,
    val scene: Scene? = null,
    val sceneCustom: String? = null,
) {
    val isEmpty: Boolean
        get() = posture == null && stool == null && scene == null && sceneCustom == null
}

/**
 * 默认继承：仅 `posture`、`stool`、`scene`、`scene_custom` 继承自上一条 `SAVED` 记录；
 * `shape` / `color` / `ease` / `feeling` 恒为未选；`TRASHED` / `PURGED` 不作来源；无历史返回空。
 */
object Inheritance {

    /** 上一条 `SAVED` 记录：按 `occurred_at` 倒序取第一条（同刻按 `created_at` 倒序，再按 id）。 */
    fun latestSaved(records: List<PoopRecord>): PoopRecord? =
        Lifecycle.inheritanceSource(records)
            .sortedWith(
                compareByDescending<PoopRecord> { it.occurredAt }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.id },
            )
            .firstOrNull()

    /** 从历史记录推导默认继承值。 */
    fun defaultsFor(records: List<PoopRecord>): InheritedDefaults {
        val last = latestSaved(records) ?: return InheritedDefaults()
        return InheritedDefaults(
            posture = last.posture,
            stool = Validate.normalizeStool(last.posture, last.stool),
            scene = last.scene,
            sceneCustom = if (last.scene == Scene.OTHER) last.sceneCustom else null,
        )
    }

    /**
     * 把默认继承值填进草稿：只动姿势 / 脚凳 / 场景 / 自定义场景四个字段，
     * 形状、颜色、顺畅度、便后感受保持未选（不被继承覆盖）。
     */
    fun applyTo(draft: Draft, defaults: InheritedDefaults): Draft = draft.copy(
        posture = defaults.posture,
        stool = defaults.stool,
        scene = defaults.scene,
        sceneCustom = defaults.sceneCustom,
    )
}
