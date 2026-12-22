package com.poopjournal.data

import com.poopjournal.domain.AuditAction
import com.poopjournal.domain.AuditEntry
import com.poopjournal.domain.CipherMode
import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.ConsentState
import com.poopjournal.domain.Draft
import com.poopjournal.domain.DurationBucket
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.Marker
import com.poopjournal.domain.MotionOverride
import com.poopjournal.domain.PoopRecord
import com.poopjournal.domain.Portable
import com.poopjournal.domain.Posture
import com.poopjournal.domain.RecordStatus
import com.poopjournal.domain.SCHEMA_VERSION
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Settings
import com.poopjournal.domain.Shape
import com.poopjournal.domain.Stool

/** 一条 SQL 与它需要的参数个数（`SchemaSqlTest` 断言「占位符数量 == 参数个数」）。 */
data class SqlStatement(val sql: String, val argCount: Int) {
    val placeholders: Int get() = sql.count { it == '?' }
}

/**
 * 表结构、建表 SQL 与全部语句常量（纯 Kotlin，无 Android 依赖，可 JVM 单测）。
 * 列名与 design.md「字段表」逐一对应。
 */
object Schema {

    const val DB_NAME: String = "poopjournal.db"
    const val VERSION: Int = SCHEMA_VERSION

    const val TABLE_RECORD: String = "poop_record"
    const val TABLE_DRAFT: String = "draft"
    const val TABLE_SETTINGS: String = "settings"
    const val TABLE_AUDIT: String = "audit_log"

    /** 单行表的固定主键。 */
    const val SINGLETON_ID: Int = 1

    val RECORD_COLUMNS: List<String> = listOf(
        "id", "occurred_at", "shape", "color", "abnormal_markers", "ease", "duration",
        "feeling", "posture", "stool", "scene", "scene_custom", "note", "status",
        "deleted_at", "created_at", "updated_at", "version", "schema_version",
    )

    val DRAFT_COLUMNS: List<String> = listOf(
        "id", "shape", "color", "abnormal_markers", "ease", "duration", "feeling",
        "posture", "stool", "scene", "scene_custom", "note", "occurred_at", "updated_at",
    )

    val SETTINGS_COLUMNS: List<String> = listOf(
        "id", "consent_state", "consent_at", "age_confirmed", "stats_enabled", "device_id",
        "list_mode", "vibrate_enabled", "motion_override", "cipher_mode", "clear_in_progress",
        "revoke_in_progress", "last_saved_at", "custom_scene_history", "schema_version",
    )

    val AUDIT_COLUMNS: List<String> = listOf("id", "action", "at")

    val CREATE_RECORD: String = """
        CREATE TABLE IF NOT EXISTS poop_record (
            id TEXT PRIMARY KEY NOT NULL,
            occurred_at INTEGER NOT NULL,
            shape INTEGER NOT NULL,
            color TEXT NOT NULL,
            abnormal_markers TEXT NOT NULL DEFAULT '',
            ease INTEGER NOT NULL,
            duration TEXT,
            feeling TEXT,
            posture TEXT,
            stool INTEGER,
            scene TEXT,
            scene_custom TEXT,
            note TEXT,
            status TEXT NOT NULL,
            deleted_at INTEGER,
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL,
            version INTEGER NOT NULL DEFAULT 1,
            schema_version INTEGER NOT NULL DEFAULT 1
        )
    """.trimIndent()

    val CREATE_DRAFT: String = """
        CREATE TABLE IF NOT EXISTS draft (
            id INTEGER PRIMARY KEY CHECK (id = 1),
            shape INTEGER,
            color TEXT,
            abnormal_markers TEXT NOT NULL DEFAULT '',
            ease INTEGER,
            duration TEXT,
            feeling TEXT,
            posture TEXT,
            stool INTEGER,
            scene TEXT,
            scene_custom TEXT,
            note TEXT,
            occurred_at INTEGER,
            updated_at INTEGER NOT NULL DEFAULT 0
        )
    """.trimIndent()

    val CREATE_SETTINGS: String = """
        CREATE TABLE IF NOT EXISTS settings (
            id INTEGER PRIMARY KEY CHECK (id = 1),
            consent_state TEXT NOT NULL DEFAULT 'UNKNOWN',
            consent_at INTEGER,
            age_confirmed INTEGER NOT NULL DEFAULT 0,
            stats_enabled INTEGER NOT NULL DEFAULT 0,
            device_id TEXT NOT NULL DEFAULT '',
            list_mode INTEGER NOT NULL DEFAULT 0,
            vibrate_enabled INTEGER NOT NULL DEFAULT 1,
            motion_override TEXT NOT NULL DEFAULT 'AUTO',
            cipher_mode TEXT,
            clear_in_progress INTEGER NOT NULL DEFAULT 0,
            revoke_in_progress INTEGER NOT NULL DEFAULT 0,
            last_saved_at INTEGER,
            custom_scene_history TEXT NOT NULL DEFAULT '[]',
            schema_version INTEGER NOT NULL DEFAULT 1
        )
    """.trimIndent()

    val CREATE_AUDIT: String = """
        CREATE TABLE IF NOT EXISTS audit_log (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            action TEXT NOT NULL,
            at INTEGER NOT NULL
        )
    """.trimIndent()

    val CREATE_INDEXES: List<String> = listOf(
        "CREATE INDEX IF NOT EXISTS idx_poop_record_occurred_at ON poop_record (occurred_at DESC)",
        "CREATE INDEX IF NOT EXISTS idx_poop_record_status ON poop_record (status)",
        "CREATE INDEX IF NOT EXISTS idx_audit_log_at ON audit_log (at)",
    )

    /** 建表 + 索引，按顺序执行（幂等）。 */
    val CREATE_STATEMENTS: List<String> =
        listOf(CREATE_RECORD, CREATE_DRAFT, CREATE_SETTINGS, CREATE_AUDIT) + CREATE_INDEXES

    val PRAGMA_SECURE_DELETE: String = "PRAGMA secure_delete=ON"
    val SQL_VACUUM: String = "VACUUM"

    // ---- 记录语句 ----
    val SQL_INSERT_RECORD = SqlStatement(
        "INSERT INTO poop_record (id, occurred_at, shape, color, abnormal_markers, ease, duration, " +
            "feeling, posture, stool, scene, scene_custom, note, status, deleted_at, created_at, " +
            "updated_at, version, schema_version) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
        argCount = 19,
    )

    val SQL_UPDATE_RECORD = SqlStatement(
        "UPDATE poop_record SET occurred_at=?, shape=?, color=?, abnormal_markers=?, ease=?, duration=?, " +
            "feeling=?, posture=?, stool=?, scene=?, scene_custom=?, note=?, status=?, deleted_at=?, " +
            "created_at=?, updated_at=?, version=?, schema_version=? WHERE id=?",
        argCount = 19,
    )

    val SQL_SELECT_BY_ID = SqlStatement("SELECT * FROM poop_record WHERE id=?", argCount = 1)

    val SQL_SELECT_PAGE = SqlStatement(
        "SELECT * FROM poop_record WHERE status='SAVED' " +
            "ORDER BY occurred_at DESC, created_at DESC, id DESC LIMIT ? OFFSET ?",
        argCount = 2,
    )

    val SQL_SELECT_SAVED = SqlStatement(
        "SELECT * FROM poop_record WHERE status='SAVED' ORDER BY occurred_at DESC, created_at DESC, id DESC",
        argCount = 0,
    )

    val SQL_SELECT_TRASH = SqlStatement(
        "SELECT * FROM poop_record WHERE status='TRASHED' AND deleted_at IS NOT NULL AND deleted_at > ? " +
            "ORDER BY deleted_at DESC, id DESC",
        argCount = 1,
    )

    val SQL_SOFT_DELETE = SqlStatement(
        "UPDATE poop_record SET status=?, deleted_at=?, updated_at=? WHERE id=?",
        argCount = 4,
    )

    val SQL_RESTORE = SqlStatement(
        "UPDATE poop_record SET status=?, deleted_at=NULL, updated_at=? WHERE id=?",
        argCount = 3,
    )

    val SQL_PURGE = SqlStatement("DELETE FROM poop_record WHERE id=?", argCount = 1)

    val SQL_PURGE_EXPIRED = SqlStatement(
        "DELETE FROM poop_record WHERE status='TRASHED' AND deleted_at IS NOT NULL AND deleted_at <= ?",
        argCount = 1,
    )

    val SQL_CLEAR_RECORDS = SqlStatement("DELETE FROM poop_record", argCount = 0)

    // ---- 草稿语句（单行 id=1） ----
    val SQL_UPSERT_DRAFT = SqlStatement(
        "INSERT OR REPLACE INTO draft (id, shape, color, abnormal_markers, ease, duration, feeling, " +
            "posture, stool, scene, scene_custom, note, occurred_at, updated_at) " +
            "VALUES (1,?,?,?,?,?,?,?,?,?,?,?,?,?)",
        argCount = 13,
    )

    val SQL_SELECT_DRAFT = SqlStatement("SELECT * FROM draft WHERE id=1", argCount = 0)

    val SQL_DELETE_DRAFT = SqlStatement("DELETE FROM draft", argCount = 0)

    // ---- 设置语句（单行 id=1） ----
    val SQL_UPSERT_SETTINGS = SqlStatement(
        "INSERT OR REPLACE INTO settings (id, consent_state, consent_at, age_confirmed, stats_enabled, " +
            "device_id, list_mode, vibrate_enabled, motion_override, cipher_mode, clear_in_progress, " +
            "revoke_in_progress, last_saved_at, custom_scene_history, schema_version) " +
            "VALUES (1,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
        argCount = 14,
    )

    val SQL_SELECT_SETTINGS = SqlStatement("SELECT * FROM settings WHERE id=1", argCount = 0)

    val SQL_SET_CIPHER_MODE = SqlStatement("UPDATE settings SET cipher_mode=? WHERE id=1", argCount = 1)

    // ---- 审计语句（不含业务字段；保留 30 天） ----
    val SQL_INSERT_AUDIT = SqlStatement("INSERT INTO audit_log (action, at) VALUES (?,?)", argCount = 2)

    val SQL_SELECT_AUDIT = SqlStatement(
        "SELECT action, at FROM audit_log WHERE at > ? ORDER BY at DESC, id DESC",
        argCount = 1,
    )

    val SQL_PURGE_AUDIT = SqlStatement("DELETE FROM audit_log WHERE at <= ?", argCount = 1)

    val SQL_DELETE_AUDIT = SqlStatement("DELETE FROM audit_log", argCount = 0)

    /** 全部带参数的语句（供 `SchemaSqlTest` 断言占位符数量与参数个数一致）。 */
    val STATEMENTS: List<SqlStatement> = listOf(
        SQL_INSERT_RECORD, SQL_UPDATE_RECORD, SQL_SELECT_BY_ID, SQL_SELECT_PAGE, SQL_SELECT_SAVED,
        SQL_SELECT_TRASH, SQL_SOFT_DELETE, SQL_RESTORE, SQL_PURGE, SQL_PURGE_EXPIRED, SQL_CLEAR_RECORDS,
        SQL_UPSERT_DRAFT, SQL_SELECT_DRAFT, SQL_DELETE_DRAFT, SQL_UPSERT_SETTINGS, SQL_SELECT_SETTINGS,
        SQL_SET_CIPHER_MODE, SQL_INSERT_AUDIT, SQL_SELECT_AUDIT, SQL_PURGE_AUDIT, SQL_DELETE_AUDIT,
    )
}

/** `poop_record` 行 ↔ `PoopRecord`（列顺序与 [Schema.RECORD_COLUMNS] 一致）。 */
object RecordMapping {

    fun toArgs(record: PoopRecord): List<Any?> = listOf(
        record.id,
        record.occurredAt,
        record.shape.code,
        record.color.code,
        record.abnormalMarkers.joinToString(",") { it.code },
        record.ease.code,
        record.duration?.code,
        record.feeling?.code,
        record.posture?.code,
        record.stool?.code,
        record.scene?.code,
        record.sceneCustom,
        record.note,
        record.status.name,
        record.deletedAt,
        record.createdAt,
        record.updatedAt,
        record.version,
        record.schemaVersion,
    )

    /** `UPDATE ... WHERE id=?` 的参数顺序：去掉首列 id，再在末尾补 id。 */
    fun updateArgs(record: PoopRecord): List<Any?> = toArgs(record).drop(1) + record.id

    fun columns(record: PoopRecord): Map<String, Any?> =
        Schema.RECORD_COLUMNS.zip(toArgs(record)).toMap()

    fun fromColumns(columns: Map<String, Any?>): PoopRecord = PoopRecord(
        id = columns["id"] as? String ?: "",
        occurredAt = (columns["occurred_at"] as? Number)?.toLong() ?: 0L,
        shape = Shape.fromCode((columns["shape"] as? Number)?.toInt() ?: 0) ?: Shape.SMOOTH,
        color = ColorTone.fromCode(columns["color"] as? String ?: "") ?: ColorTone.OTHER,
        abnormalMarkers = parseMarkers(columns["abnormal_markers"] as? String),
        ease = Ease.fromCode((columns["ease"] as? Number)?.toInt() ?: 0) ?: Ease.SMOOTH,
        duration = (columns["duration"] as? String)?.let { DurationBucket.fromCode(it) },
        feeling = (columns["feeling"] as? String)?.let { Feeling.fromCode(it) },
        posture = (columns["posture"] as? String)?.let { Posture.fromCode(it) },
        stool = (columns["stool"] as? Number)?.toInt()?.let { Stool.fromCode(it) },
        scene = (columns["scene"] as? String)?.let { Scene.fromCode(it) },
        sceneCustom = columns["scene_custom"] as? String,
        note = columns["note"] as? String,
        status = if ((columns["status"] as? String) == RecordStatus.TRASHED.name) {
            RecordStatus.TRASHED
        } else {
            RecordStatus.SAVED
        },
        deletedAt = (columns["deleted_at"] as? Number)?.toLong(),
        createdAt = (columns["created_at"] as? Number)?.toLong() ?: 0L,
        updatedAt = (columns["updated_at"] as? Number)?.toLong() ?: 0L,
        version = (columns["version"] as? Number)?.toInt() ?: 1,
        schemaVersion = (columns["schema_version"] as? Number)?.toInt() ?: SCHEMA_VERSION,
    )

    fun fromRow(row: Row): PoopRecord = fromColumns(Schema.RECORD_COLUMNS.associateWith { row[it] })

    fun parseMarkers(raw: String?): Set<Marker> {
        if (raw.isNullOrBlank()) return emptySet()
        val parsed = raw.split(',').mapNotNull { Marker.fromCode(it.trim()) }.toSet()
        return Marker.entries.filter { it in parsed }.toSet()
    }
}

/** `draft` 行 ↔ `Draft`（单行 id=1）。 */
object DraftMapping {

    fun toArgs(draft: Draft): List<Any?> = listOf(
        draft.shape?.code,
        draft.color?.code,
        draft.abnormalMarkers.joinToString(",") { it.code },
        draft.ease?.code,
        draft.duration?.code,
        draft.feeling?.code,
        draft.posture?.code,
        draft.stool?.code,
        draft.scene?.code,
        draft.sceneCustom,
        draft.note,
        draft.occurredAt,
        draft.updatedAt,
    )

    fun fromRow(row: Row): Draft = Draft(
        shape = row.int("shape")?.let { Shape.fromCode(it) },
        color = row.string("color")?.let { ColorTone.fromCode(it) },
        abnormalMarkers = RecordMapping.parseMarkers(row.string("abnormal_markers")),
        ease = row.int("ease")?.let { Ease.fromCode(it) },
        duration = row.string("duration")?.let { DurationBucket.fromCode(it) },
        feeling = row.string("feeling")?.let { Feeling.fromCode(it) },
        posture = row.string("posture")?.let { Posture.fromCode(it) },
        stool = row.int("stool")?.let { Stool.fromCode(it) },
        scene = row.string("scene")?.let { Scene.fromCode(it) },
        sceneCustom = row.string("scene_custom"),
        note = row.string("note"),
        occurredAt = row.long("occurred_at"),
        updatedAt = row.long("updated_at") ?: 0L,
    )
}

/** `settings` 行 ↔ `Settings`（单行 id=1）。 */
object SettingsMapping {

    fun toArgs(settings: Settings): List<Any?> = listOf(
        settings.consentState.name,
        settings.consentAt,
        if (settings.ageConfirmed) 1 else 0,
        if (settings.statsEnabled) 1 else 0,
        settings.deviceId,
        if (settings.listMode) 1 else 0,
        if (settings.vibrateEnabled) 1 else 0,
        settings.motionOverride.name,
        settings.cipherMode?.name,
        if (settings.clearInProgress) 1 else 0,
        if (settings.revokeInProgress) 1 else 0,
        settings.lastSavedAt,
        StringListJson.encode(settings.customSceneHistory.take(5)),
        settings.schemaVersion,
    )

    fun fromRow(row: Row): Settings = Settings(
        consentState = runCatching { ConsentState.valueOf(row.string("consent_state") ?: "") }
            .getOrDefault(ConsentState.UNKNOWN),
        consentAt = row.long("consent_at"),
        ageConfirmed = row.bool("age_confirmed"),
        statsEnabled = row.bool("stats_enabled"),
        deviceId = row.string("device_id") ?: "",
        listMode = row.bool("list_mode"),
        vibrateEnabled = row.bool("vibrate_enabled", default = true),
        motionOverride = runCatching { MotionOverride.valueOf(row.string("motion_override") ?: "") }
            .getOrDefault(MotionOverride.AUTO),
        cipherMode = row.string("cipher_mode")?.let { runCatching { CipherMode.valueOf(it) }.getOrNull() },
        clearInProgress = row.bool("clear_in_progress"),
        revokeInProgress = row.bool("revoke_in_progress"),
        lastSavedAt = row.long("last_saved_at"),
        customSceneHistory = StringListJson.decode(row.string("custom_scene_history")).take(5),
        schemaVersion = row.int("schema_version") ?: SCHEMA_VERSION,
    )
}

/** `audit_log` 行 ↔ `AuditEntry`（只含动作与时间）。 */
object AuditMapping {

    fun toArgs(action: AuditAction, at: Long): List<Any?> = listOf(action.name, at)

    fun fromRow(row: Row): AuditEntry? {
        val action = runCatching { AuditAction.valueOf(row.string("action") ?: "") }.getOrNull()
            ?: return null
        return AuditEntry(action, row.long("at") ?: 0L)
    }
}

/** 字符串数组与 JSON 互转（`custom_scene_history` 用；≤5 项）。 */
object StringListJson {

    fun encode(values: List<String>): String =
        values.joinToString(prefix = "[", postfix = "]", separator = ",") { Portable.jsonString(it) }

    fun decode(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return ITEM.findAll(raw).map { unescape(it.groupValues[1]) }.toList()
    }

    private val ITEM = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"")

    private fun unescape(text: String): String {
        if (!text.contains('\\')) return text
        val out = StringBuilder(text.length)
        var index = 0
        while (index < text.length) {
            val ch = text[index]
            if (ch != '\\' || index == text.length - 1) {
                out.append(ch)
                index += 1
                continue
            }
            when (val next = text[index + 1]) {
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                't' -> out.append('\t')
                'b' -> out.append('\b')
                'f' -> out.append('\u000C')
                '"' -> out.append('"')
                '\\' -> out.append('\\')
                'u' -> {
                    val hex = text.substring(index + 2, minOf(index + 6, text.length))
                    out.append(hex.toInt(16).toChar())
                    index += 4
                }
                else -> out.append(next)
            }
            index += 2
        }
        return out.toString()
    }
}
