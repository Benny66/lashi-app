package com.poopjournal

import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.DurationBucket
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.Marker
import com.poopjournal.domain.PoopRecord
import com.poopjournal.domain.Posture
import com.poopjournal.domain.RecordStatus
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Shape
import com.poopjournal.domain.Stool

/** 测试用记录构造器（减少样板，不引入任何 Android 依赖）。 */
@Suppress("LongParameterList")
fun testRecord(
    id: String = "r1",
    occurredAt: Long = 0L,
    shape: Shape = Shape.SMOOTH,
    color: ColorTone = ColorTone.BROWN,
    abnormalMarkers: Set<Marker> = emptySet(),
    ease: Ease = Ease.SMOOTH,
    duration: DurationBucket? = null,
    feeling: Feeling? = null,
    posture: Posture? = null,
    stool: Stool? = null,
    scene: Scene? = null,
    sceneCustom: String? = null,
    note: String? = null,
    status: RecordStatus = RecordStatus.SAVED,
    deletedAt: Long? = null,
    createdAt: Long = occurredAt,
    updatedAt: Long = occurredAt,
    version: Int = 1,
): PoopRecord = PoopRecord(
    id = id,
    occurredAt = occurredAt,
    shape = shape,
    color = color,
    abnormalMarkers = abnormalMarkers,
    ease = ease,
    duration = duration,
    feeling = feeling,
    posture = posture,
    stool = stool,
    scene = scene,
    sceneCustom = sceneCustom,
    note = note,
    status = status,
    deletedAt = deletedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    version = version,
)
