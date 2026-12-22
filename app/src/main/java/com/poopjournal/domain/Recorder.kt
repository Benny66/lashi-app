package com.poopjournal.domain

import java.util.UUID

/** 记录器焦点组。顺序固定：形状 → 颜色 → 顺畅度 → 便后感受（选填，不进进度分母）。 */
enum class FocusGroup(val label: String) {
    SHAPE("形状"),
    COLOR("颜色"),
    EASE("顺畅度"),
    FEELING("便后感受"),
    OPTIONAL("其他选填"),
}

/** 组状态。`BLOCKED` = 必填未满点保存后被定位并高亮。 */
enum class GroupState {
    UNSET,
    SELECTED,
    SKIPPED,
    BLOCKED,
}

/** 记录方式：可视化 / 简洁列表。两者消费同一个 state 与 reducer。 */
enum class RecorderMode {
    VISUAL,
    LIST,
}

/** 进入记录器的来源。 */
enum class EntryKind {
    HOME,
    SHORTCUT,
    EDIT,
}

/** 草稿恢复弹窗。 */
data class DraftPrompt(val draft: Draft)

/** 5 分钟防重三选一弹窗（`saveId` 为本次交互的幂等键）。 */
data class DuplicatePrompt(val saveId: String, val lastCreatedAt: Long)

/** 主体旋转状态（角度 / 角速度每帧 / 是否已回正）。 */
data class RotationState(
    val angleDeg: Float = 0f,
    val velocityDegPerFrame: Float = 0f,
    val settled: Boolean = true,
)

/**
 * 记录器状态（可视化与简洁列表共用一个状态，天然满足「字段 / 校验 / 草稿 / 防重完全一致」）。
 */
data class RecorderState(
    val draft: Draft = Draft(),
    val focus: FocusGroup = FocusGroup.SHAPE,
    val statuses: Map<FocusGroup, GroupState> = Recorder.statusesFor(Draft()),
    val occurredAt: Long = 0L,
    val lastValidOccurredAt: Long = 0L,
    val timeErrorKey: String? = null,
    val saving: Boolean = false,
    val savedInInteraction: Boolean = false,
    val saved: Boolean = false,
    val blockKey: String? = null,
    val missingLabels: List<String> = emptyList(),
    val duplicatePrompt: DuplicatePrompt? = null,
    val draftPrompt: DraftPrompt? = null,
    val editingId: String? = null,
    val editTargetId: String? = null,
    val saveId: String? = null,
    val duplicateAccepted: Boolean = false,
    val mode: RecorderMode = RecorderMode.VISUAL,
    val entry: EntryKind = EntryKind.HOME,
    val rotation: RotationState = RotationState(),
    val motionTier: MotionTier = MotionTier.FULL,
    val pendingHighlightId: String? = null,
) {
    val locked: Boolean get() = saving || saved
}

/** 事件。 */
sealed interface RecorderEvent {
    data class PickShape(val shape: Shape) : RecorderEvent
    data class PickColor(val color: ColorTone) : RecorderEvent
    data class PickEase(val ease: Ease) : RecorderEvent
    data class PickFeeling(val feeling: Feeling?) : RecorderEvent
    data class SetMarkers(val markers: Set<Marker>) : RecorderEvent
    data class SetDuration(val duration: DurationBucket?) : RecorderEvent
    data class SetPosture(val posture: Posture?) : RecorderEvent
    data class SetStool(val stool: Stool?) : RecorderEvent
    data class SetScene(val scene: Scene?, val custom: String? = null) : RecorderEvent
    data class SetNote(val note: String?) : RecorderEvent
    data class SetOccurredAt(val occurredAt: Long) : RecorderEvent
    data class Focus(val group: FocusGroup) : RecorderEvent
    data object SkipFeeling : RecorderEvent
    data object PressSave : RecorderEvent
    data object AcceptAnother : RecorderEvent
    data object CancelDuplicate : RecorderEvent
    data class ChooseEditLast(val id: String) : RecorderEvent
    data object ContinueDraft : RecorderEvent
    data object DiscardDraft : RecorderEvent
    data class SaveCommitted(val record: PoopRecord) : RecorderEvent
    data object SaveFailed : RecorderEvent
    data class DragRotate(val deltaDeg: Float) : RecorderEvent
    data object ReleaseRotation : RecorderEvent
    data object TickRotation : RecorderEvent
    data class SetMode(val mode: RecorderMode) : RecorderEvent
    data class SetMotionTier(val tier: MotionTier) : RecorderEvent
}

/** 副作用指令（reducer 只产出指令，不直接写库）。 */
sealed interface RecorderEffect {
    data class Persist(val record: PoopRecord, val saveId: String) : RecorderEffect
    data class PersistDraft(val draft: Draft) : RecorderEffect
    data object ClearDraft : RecorderEffect
    data class NavigateBack(val highlightId: String?) : RecorderEffect
    data class Notify(val message: String) : RecorderEffect
    data object VibrateOnce : RecorderEffect
    data class OpenEdit(val recordId: String) : RecorderEffect
}

data class RecorderReduction(
    val state: RecorderState,
    val effects: List<RecorderEffect> = emptyList(),
)

/** reducer 上下文（时钟、上一条保存时间、场景历史、幂等键生成器、编辑对象）。 */
data class RecorderContext(
    val now: Long,
    val lastSavedCreatedAt: Long? = null,
    val customSceneHistory: List<String> = emptyList(),
    val editing: PoopRecord? = null,
    val newId: () -> String = { UUID.randomUUID().toString() },
)

/** 组状态（界面顶部 4 枚组指示）。 */
data class GroupStatus(val group: FocusGroup, val state: GroupState)

data class RecorderOption(val label: String, val value: String, val selected: Boolean)

data class RecorderSection(
    val group: FocusGroup,
    val title: String,
    val optional: Boolean,
    val state: GroupState,
    val options: List<RecorderOption>,
)

/** 同一份字段与校验结果（列表模式与可视化模式必须完全相同）。 */
data class FormSnapshot(
    val draft: Draft,
    val occurredAt: Long,
    val canSave: Boolean,
    val missingLabels: List<String>,
)

/** 渲染投影：可视化模式带中心主体 `subject`，列表模式 `subject == null`（不渲染主体与动效）。 */
data class RecorderProjection(
    val mode: RecorderMode,
    val subject: RenderSpec?,
    val groups: List<GroupStatus>,
    val sections: List<RecorderSection>,
    val progressText: String,
    val saveEnabled: Boolean,
    val saving: Boolean,
    val blockingMessage: String?,
    val quickBarText: String,
    val timeError: String?,
    val occurredAt: Long,
    val form: FormSnapshot,
)

/**
 * 记录器状态机（纯函数）。UI 只做 `project(state)` → 渲染，事件回传给 [reduce]。
 */
object Recorder {

    // ---- 初值 ----

    fun initial(
        now: Long,
        history: List<PoopRecord> = emptyList(),
        editing: PoopRecord? = null,
        pendingDraft: Draft? = null,
        entry: EntryKind = EntryKind.HOME,
        mode: RecorderMode = RecorderMode.VISUAL,
        motionTier: MotionTier = MotionTier.FULL,
    ): RecorderState {
        val occurred = Validate.floorToMinute(now)
        if (editing != null) {
            val draft = Draft(
                shape = editing.shape,
                color = editing.color,
                abnormalMarkers = editing.abnormalMarkers,
                ease = editing.ease,
                duration = editing.duration,
                feeling = editing.feeling,
                posture = editing.posture,
                stool = editing.stool,
                scene = editing.scene,
                sceneCustom = editing.sceneCustom,
                note = editing.note,
                occurredAt = editing.occurredAt,
                updatedAt = editing.updatedAt,
            )
            return RecorderState(
                draft = draft,
                focus = firstUnfilled(draft),
                statuses = statusesFor(draft),
                occurredAt = editing.occurredAt,
                lastValidOccurredAt = editing.occurredAt,
                editingId = editing.id,
                mode = mode,
                motionTier = motionTier,
                entry = EntryKind.EDIT,
            )
        }
        val base = Inheritance.applyTo(Draft(), Inheritance.defaultsFor(history))
        return RecorderState(
            draft = base,
            focus = firstUnfilled(base),
            statuses = statusesFor(base),
            occurredAt = occurred,
            lastValidOccurredAt = occurred,
            draftPrompt = pendingDraft?.let { DraftPrompt(it) },
            mode = mode,
            motionTier = motionTier,
            entry = entry,
        )
    }

    // ---- 组状态 ----

    fun statusesFor(draft: Draft, blocked: FocusGroup? = null): Map<FocusGroup, GroupState> {
        val map = linkedMapOf(
            FocusGroup.SHAPE to if (draft.shape != null) GroupState.SELECTED else GroupState.UNSET,
            FocusGroup.COLOR to if (draft.color != null) GroupState.SELECTED else GroupState.UNSET,
            FocusGroup.EASE to if (draft.ease != null) GroupState.SELECTED else GroupState.UNSET,
            FocusGroup.FEELING to if (draft.feeling != null) GroupState.SELECTED else GroupState.SKIPPED,
            FocusGroup.OPTIONAL to if (hasOptional(draft)) GroupState.SELECTED else GroupState.SKIPPED,
        )
        if (blocked != null && map[blocked] == GroupState.UNSET) map[blocked] = GroupState.BLOCKED
        return map
    }

    private fun hasOptional(draft: Draft): Boolean =
        draft.duration != null || draft.posture != null || draft.stool != null ||
            draft.scene != null || !draft.sceneCustom.isNullOrBlank() ||
            draft.abnormalMarkers.isNotEmpty() || !draft.note.isNullOrBlank()

    fun isUnfilled(draft: Draft, group: FocusGroup): Boolean = when (group) {
        FocusGroup.SHAPE -> draft.shape == null
        FocusGroup.COLOR -> draft.color == null
        FocusGroup.EASE -> draft.ease == null
        FocusGroup.FEELING -> false // 选填，不参与自动前进
        FocusGroup.OPTIONAL -> false
    }

    /** 第一个未完成必填组（形状 → 颜色 → 顺畅度）。 */
    fun firstUnfilled(draft: Draft): FocusGroup =
        listOf(FocusGroup.SHAPE, FocusGroup.COLOR, FocusGroup.EASE).firstOrNull { isUnfilled(draft, it) }
            ?: FocusGroup.EASE

    // ---- reducer ----

    fun reduce(state: RecorderState, event: RecorderEvent, ctx: RecorderContext): RecorderReduction {
        if (state.locked && event !is RecorderEvent.SaveCommitted && event !is RecorderEvent.SaveFailed &&
            event !is RecorderEvent.TickRotation && event !is RecorderEvent.ReleaseRotation &&
            event !is RecorderEvent.SetMotionTier
        ) {
            // 保存中 / 保存成功：禁点其余事件
            return RecorderReduction(state)
        }
        return when (event) {
            is RecorderEvent.PickShape -> requiredPick(state, FocusGroup.SHAPE, state.draft.copy(shape = event.shape))
            is RecorderEvent.PickColor -> requiredPick(state, FocusGroup.COLOR, state.draft.copy(color = event.color))
            is RecorderEvent.PickEase -> {
                val picked = state.copy(
                    draft = state.draft.copy(ease = event.ease),
                    statuses = statusesFor(state.draft.copy(ease = event.ease)),
                    blockKey = null,
                    missingLabels = emptyList(),
                )
                val advanced = advance(picked, FocusGroup.EASE)
                val effects = if (event.ease == Ease.VERY_EFFORTFUL) {
                    listOf(RecorderEffect.VibrateOnce)
                } else {
                    emptyList()
                }
                RecorderReduction(advanced, effects)
            }

            is RecorderEvent.PickFeeling -> {
                val draft = state.draft.copy(feeling = event.feeling)
                RecorderReduction(
                    state.copy(draft = draft, statuses = statusesFor(draft), focus = FocusGroup.FEELING),
                )
            }

            RecorderEvent.SkipFeeling -> {
                val draft = state.draft.copy(feeling = null)
                RecorderReduction(
                    state.copy(draft = draft, statuses = statusesFor(draft), focus = FocusGroup.FEELING),
                )
            }

            is RecorderEvent.SetMarkers -> optional(state, state.draft.copy(abnormalMarkers = Validate.normalizeMarkers(event.markers)))
            is RecorderEvent.SetDuration -> optional(state, state.draft.copy(duration = event.duration))
            is RecorderEvent.SetPosture -> optional(
                state,
                state.draft.copy(posture = event.posture, stool = Validate.normalizeStool(event.posture, state.draft.stool)),
            )

            is RecorderEvent.SetStool -> optional(
                state,
                state.draft.copy(stool = Validate.normalizeStool(state.draft.posture, event.stool)),
            )

            is RecorderEvent.SetScene -> {
                val checked = Validate.checkSceneCustom(event.custom, event.scene, ctx.customSceneHistory)
                optional(state, state.draft.copy(scene = event.scene, sceneCustom = checked.value))
            }

            is RecorderEvent.SetNote -> optional(state, state.draft.copy(note = Validate.normalizeNote(event.note).note))

            is RecorderEvent.SetOccurredAt -> {
                val check = Validate.normalizeOccurredAt(event.occurredAt, ctx.now, state.lastValidOccurredAt)
                val errorKey = check.errorKey
                if (errorKey != null) {
                    RecorderReduction(
                        state.copy(
                            draft = state.draft.copy(occurredAt = check.occurredAt),
                            occurredAt = check.occurredAt,
                            timeErrorKey = errorKey,
                        ),
                        listOf(RecorderEffect.Notify(Copy.TIME_AFTER_NOW)),
                    )
                } else {
                    RecorderReduction(
                        state.copy(
                            draft = state.draft.copy(occurredAt = check.occurredAt),
                            occurredAt = check.occurredAt,
                            lastValidOccurredAt = check.occurredAt,
                            timeErrorKey = null,
                        ),
                    )
                }
            }

            is RecorderEvent.Focus -> RecorderReduction(state.copy(focus = event.group))

            RecorderEvent.PressSave -> pressSave(state, ctx)

            RecorderEvent.AcceptAnother -> {
                val prompt = state.duplicatePrompt
                if (prompt == null) {
                    RecorderReduction(state)
                } else {
                    persist(
                        state.copy(duplicatePrompt = null, duplicateAccepted = true),
                        ctx,
                        prompt.saveId,
                    )
                }
            }

            RecorderEvent.CancelDuplicate -> RecorderReduction(state.copy(duplicatePrompt = null))

            is RecorderEvent.ChooseEditLast -> RecorderReduction(
                state.copy(duplicatePrompt = null, editTargetId = event.id),
                listOf(RecorderEffect.OpenEdit(event.id)),
            )

            RecorderEvent.ContinueDraft -> {
                val prompt = state.draftPrompt ?: return RecorderReduction(state)
                val draft = prompt.draft
                RecorderReduction(
                    state.copy(
                        draft = draft,
                        draftPrompt = null,
                        focus = firstUnfilled(draft),
                        statuses = statusesFor(draft),
                        occurredAt = draft.occurredAt ?: state.occurredAt,
                        lastValidOccurredAt = draft.occurredAt ?: state.lastValidOccurredAt,
                    ),
                )
            }

            RecorderEvent.DiscardDraft -> {
                if (state.draftPrompt == null) return RecorderReduction(state)
                val base = Inheritance.applyTo(Draft(), Inheritance.defaultsFor(emptyList()))
                RecorderReduction(
                    state.copy(
                        draft = base,
                        draftPrompt = null,
                        focus = firstUnfilled(base),
                        statuses = statusesFor(base),
                    ),
                    listOf(RecorderEffect.ClearDraft),
                )
            }

            is RecorderEvent.SaveCommitted -> RecorderReduction(
                state.copy(
                    saving = false,
                    saved = true,
                    pendingHighlightId = event.record.id,
                    draftPrompt = null,
                    duplicatePrompt = null,
                ),
                listOf(RecorderEffect.ClearDraft, RecorderEffect.NavigateBack(event.record.id)),
            )

            RecorderEvent.SaveFailed -> RecorderReduction(
                state.copy(saving = false, savedInInteraction = false, saveId = null),
            )

            is RecorderEvent.DragRotate -> RecorderReduction(
                state.copy(
                    rotation = RotationState(
                        angleDeg = state.rotation.angleDeg + event.deltaDeg,
                        velocityDegPerFrame = event.deltaDeg,
                        settled = false,
                    ),
                ),
            )

            RecorderEvent.ReleaseRotation, RecorderEvent.TickRotation -> {
                val step = Motion.stepRotation(
                    state.rotation.angleDeg,
                    state.rotation.velocityDegPerFrame,
                    state.motionTier,
                )
                RecorderReduction(
                    state.copy(
                        rotation = RotationState(step.angleDeg, step.velocityDegPerFrame, step.settled),
                    ),
                )
            }

            is RecorderEvent.SetMode -> RecorderReduction(state.copy(mode = event.mode))
            is RecorderEvent.SetMotionTier -> RecorderReduction(state.copy(motionTier = event.tier))
        }
    }

    private fun requiredPick(state: RecorderState, group: FocusGroup, draft: Draft): RecorderReduction {
        val picked = state.copy(
            draft = draft,
            statuses = statusesFor(draft),
            blockKey = null,
            missingLabels = emptyList(),
        )
        return RecorderReduction(advance(picked, group))
    }

    /** 自动前进到下一个未完成必填组；最后一个必填组选完不循环（焦点停在当前组）。 */
    private fun advance(state: RecorderState, selected: FocusGroup): RecorderState {
        val next = listOf(FocusGroup.SHAPE, FocusGroup.COLOR, FocusGroup.EASE)
            .firstOrNull { isUnfilled(state.draft, it) }
        return state.copy(focus = next ?: selected, statuses = statusesFor(state.draft))
    }

    private fun optional(state: RecorderState, draft: Draft): RecorderReduction =
        RecorderReduction(
            state.copy(draft = draft, statuses = statusesFor(draft), blockKey = null, missingLabels = emptyList()),
        )

    private fun pressSave(state: RecorderState, ctx: RecorderContext): RecorderReduction {
        if (state.savedInInteraction || state.saving || state.saved) return RecorderReduction(state)
        if (state.draftPrompt != null) return RecorderReduction(state)

        val validation = Validate.validateDraft(
            draft = state.draft,
            now = ctx.now,
            lastValidOccurredAt = state.lastValidOccurredAt,
            customSceneHistory = ctx.customSceneHistory,
        )
        if (!validation.canSave) {
            val missing = Validate.missingRequiredLabels(state.draft)
            val blockedGroup = firstUnfilled(state.draft)
            val blocked = state.copy(
                focus = blockedGroup,
                statuses = statusesFor(state.draft, blocked = blockedGroup),
                blockKey = Copy.KEY_MISSING_REQUIRED,
                missingLabels = missing,
            )
            return RecorderReduction(blocked, listOf(RecorderEffect.Notify(Copy.missing(missing))))
        }

        val saveId = state.saveId ?: ctx.newId()
        val lastSaved = ctx.lastSavedCreatedAt
        val needsDuplicateCheck = !state.duplicateAccepted && lastSaved != null &&
            SaveGuard.isWithinDuplicateWindow(lastSaved, ctx.now)
        if (needsDuplicateCheck) {
            return RecorderReduction(
                state.copy(saveId = saveId, duplicatePrompt = DuplicatePrompt(saveId, lastSaved ?: 0L)),
            )
        }
        return persist(state, ctx, saveId)
    }

    private fun persist(state: RecorderState, ctx: RecorderContext, saveId: String): RecorderReduction {
        val validation = Validate.validateDraft(
            draft = state.draft,
            now = ctx.now,
            lastValidOccurredAt = state.lastValidOccurredAt,
            customSceneHistory = ctx.customSceneHistory,
        )
        val normalized = validation.draft
        val created = Validate.toNewRecord(normalized, saveId, ctx.now, validation.occurredAt)
        val record = ctx.editing?.let { current -> Lifecycle.applyEdit(current, created, ctx.now) } ?: created
        return RecorderReduction(
            state.copy(
                draft = normalized,
                occurredAt = validation.occurredAt,
                lastValidOccurredAt = validation.occurredAt,
                saving = true,
                savedInInteraction = true,
                saveId = saveId,
                duplicatePrompt = null,
                statuses = statusesFor(normalized),
                blockKey = null,
                missingLabels = emptyList(),
            ),
            listOf(RecorderEffect.Persist(record, saveId)),
        )
    }

    // ---- 投影（可视化 / 列表共用同一份 sections 与 form） ----

    fun renderInput(state: RecorderState): RenderInput = RenderInput(
        shape = state.draft.shape,
        color = state.draft.color,
        ease = state.draft.ease,
        feeling = state.draft.feeling,
        markers = state.draft.abnormalMarkers,
    )

    fun formSnapshot(state: RecorderState, ctx: RecorderContext): FormSnapshot {
        val validation = Validate.validateDraft(
            draft = state.draft,
            now = ctx.now,
            lastValidOccurredAt = state.lastValidOccurredAt,
            customSceneHistory = ctx.customSceneHistory,
        )
        return FormSnapshot(
            draft = validation.draft,
            occurredAt = validation.occurredAt,
            canSave = validation.canSave,
            missingLabels = Validate.missingRequiredLabels(state.draft),
        )
    }

    /** 快捷条文案：「坐便·脚凳 · 公司」。 */
    fun quickBarText(draft: Draft): String {
        val posturePart = when {
            draft.posture == null -> "姿势待选"
            draft.stool == Stool.USED -> "${draft.posture.label}·脚凳"
            else -> draft.posture.label
        }
        val scenePart = when {
            !draft.sceneCustom.isNullOrBlank() -> draft.sceneCustom
            draft.scene != null -> draft.scene.label
            else -> "场景待选"
        }
        return "$posturePart · $scenePart"
    }

    fun sections(draft: Draft): List<RecorderSection> = listOf(
        RecorderSection(
            group = FocusGroup.SHAPE,
            title = Copy.GUIDE_SHAPE,
            optional = false,
            state = statusesFor(draft)[FocusGroup.SHAPE] ?: GroupState.UNSET,
            options = Shape.entries.map {
                RecorderOption(it.label, it.code.toString(), draft.shape == it)
            },
        ),
        RecorderSection(
            group = FocusGroup.COLOR,
            title = Copy.GUIDE_COLOR,
            optional = false,
            state = statusesFor(draft)[FocusGroup.COLOR] ?: GroupState.UNSET,
            options = ColorTone.entries.map {
                RecorderOption(it.label, it.code, draft.color == it)
            },
        ),
        RecorderSection(
            group = FocusGroup.EASE,
            title = Copy.GUIDE_EASE,
            optional = false,
            state = statusesFor(draft)[FocusGroup.EASE] ?: GroupState.UNSET,
            options = Ease.entries.map {
                RecorderOption(it.label, it.code.toString(), draft.ease == it)
            },
        ),
        RecorderSection(
            group = FocusGroup.FEELING,
            title = Copy.GUIDE_FEELING,
            optional = true,
            state = statusesFor(draft)[FocusGroup.FEELING] ?: GroupState.SKIPPED,
            options = Feeling.entries.map {
                RecorderOption(it.label, it.code, draft.feeling == it)
            },
        ),
    )

    /**
     * 渲染投影：列表模式 `subject == null`（不渲染中心主体与动效），其余字段与可视化模式完全一致。
     */
    fun project(state: RecorderState, ctx: RecorderContext): RecorderProjection {
        val missing = Validate.missingRequiredLabels(state.draft)
        val form = formSnapshot(state, ctx)
        return RecorderProjection(
            mode = state.mode,
            subject = if (state.mode == RecorderMode.VISUAL) {
                Render.spec(renderInput(state), state.motionTier)
            } else {
                null
            },
            groups = FocusGroup.entries.map { GroupStatus(it, state.statuses[it] ?: GroupState.SKIPPED) },
            sections = sections(state.draft),
            progressText = if (state.saving) Copy.SAVE_SAVING else Copy.saveIncomplete(missing),
            saveEnabled = missing.isEmpty() && !state.saving && !state.saved,
            saving = state.saving,
            blockingMessage = state.blockKey?.let { Copy.missing(state.missingLabels) },
            quickBarText = quickBarText(state.draft),
            timeError = state.timeErrorKey?.let { Copy.TIME_AFTER_NOW },
            occurredAt = state.occurredAt,
            form = form,
        )
    }
}
