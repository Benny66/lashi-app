package com.poopjournal

import com.poopjournal.data.Schema
import com.poopjournal.data.SqlStatement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SchemaSqlTest {

    private fun columnsOf(createSql: String): List<String> {
        val body = createSql.substringAfter('(').substringBeforeLast(')')
        return body.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { it.split(Regex("\\s+"))[0] }
    }

    @Test
    fun recordTableColumnsMatchFieldTable() {
        val expected = listOf(
            "id", "occurred_at", "shape", "color", "abnormal_markers", "ease", "duration",
            "feeling", "posture", "stool", "scene", "scene_custom", "note", "status",
            "deleted_at", "created_at", "updated_at", "version", "schema_version",
        )
        assertEquals(expected, columnsOf(Schema.CREATE_RECORD))
        assertEquals(expected, Schema.RECORD_COLUMNS)
    }

    @Test
    fun draftTableColumnsMatchFieldTable() {
        val expected = listOf(
            "id", "shape", "color", "abnormal_markers", "ease", "duration", "feeling",
            "posture", "stool", "scene", "scene_custom", "note", "occurred_at", "updated_at",
        )
        assertEquals(expected, columnsOf(Schema.CREATE_DRAFT))
        assertEquals(expected, Schema.DRAFT_COLUMNS)
    }

    @Test
    fun settingsTableColumnsMatchFieldTable() {
        val expected = listOf(
            "id", "consent_state", "consent_at", "age_confirmed", "stats_enabled", "device_id",
            "list_mode", "vibrate_enabled", "motion_override", "cipher_mode", "clear_in_progress",
            "revoke_in_progress", "last_saved_at", "custom_scene_history", "schema_version",
        )
        assertEquals(expected, columnsOf(Schema.CREATE_SETTINGS))
        assertEquals(expected, Schema.SETTINGS_COLUMNS)
    }

    @Test
    fun auditTableColumnsMatchFieldTable() {
        assertEquals(listOf("id", "action", "at"), columnsOf(Schema.CREATE_AUDIT))
        assertEquals(listOf("id", "action", "at"), Schema.AUDIT_COLUMNS)
    }

    @Test
    fun singleRowTablesPinIdToOne() {
        assertTrue(Schema.CREATE_DRAFT.contains("CHECK (id = 1)"))
        assertTrue(Schema.CREATE_SETTINGS.contains("CHECK (id = 1)"))
    }

    @Test
    fun settingsCarriesRuntimeFlags() {
        listOf(
            "cipher_mode", "clear_in_progress", "revoke_in_progress", "last_saved_at", "custom_scene_history",
        ).forEach { column ->
            assertTrue("settings 缺列 $column", Schema.SETTINGS_COLUMNS.contains(column))
        }
    }

    @Test
    fun everyStatementPlaceholderCountMatchesArgCount() {
        Schema.STATEMENTS.forEach { statement: SqlStatement ->
            assertEquals(
                "占位符与参数个数不一致：${statement.sql.take(60)}",
                statement.argCount,
                statement.placeholders,
            )
        }
    }

    @Test
    fun statementArgCountsMatchMappings() {
        assertEquals(19, Schema.SQL_INSERT_RECORD.argCount)
        assertEquals(19, Schema.SQL_UPDATE_RECORD.argCount)
        assertEquals(19, Schema.RECORD_COLUMNS.size)
        assertEquals(2, Schema.SQL_SELECT_PAGE.argCount)
        assertEquals(4, Schema.SQL_SOFT_DELETE.argCount)
        assertEquals(3, Schema.SQL_RESTORE.argCount)
        assertEquals(1, Schema.SQL_PURGE.argCount)
        assertEquals(1, Schema.SQL_PURGE_EXPIRED.argCount)
        assertEquals(0, Schema.SQL_CLEAR_RECORDS.argCount)
        assertEquals(13, Schema.SQL_UPSERT_DRAFT.argCount)
        assertEquals(Schema.DRAFT_COLUMNS.size - 1, Schema.SQL_UPSERT_DRAFT.argCount)
        assertEquals(14, Schema.SQL_UPSERT_SETTINGS.argCount)
        assertEquals(Schema.SETTINGS_COLUMNS.size - 1, Schema.SQL_UPSERT_SETTINGS.argCount)
        assertEquals(2, Schema.SQL_INSERT_AUDIT.argCount)
        assertEquals(1, Schema.SQL_SET_CIPHER_MODE.argCount)
    }

    @Test
    fun createStatementsAreIdempotentAndCoverFourTables() {
        assertEquals(4 + Schema.CREATE_INDEXES.size, Schema.CREATE_STATEMENTS.size)
        Schema.CREATE_STATEMENTS.forEach { sql ->
            assertTrue(sql.startsWith("CREATE TABLE IF NOT EXISTS") || sql.startsWith("CREATE INDEX IF NOT EXISTS"))
        }
        val joined = Schema.CREATE_STATEMENTS.joinToString("\n")
        listOf("poop_record", "draft", "settings", "audit_log").forEach { table ->
            assertTrue("建表语句缺表 $table", joined.contains(table))
        }
    }

    @Test
    fun secureDeleteAndVacuumAreDeclared() {
        assertEquals("PRAGMA secure_delete=ON", Schema.PRAGMA_SECURE_DELETE)
        assertEquals("VACUUM", Schema.SQL_VACUUM)
    }

    @Test
    fun schemaVersionMatchesDomainConstant() {
        assertEquals(1, Schema.VERSION)
        assertEquals("poopjournal.db", Schema.DB_NAME)
    }

    @Test
    fun auditLogHasNoBusinessColumns() {
        val forbidden = listOf("note", "scene", "color", "shape", "feeling", "ease", "occurred_at")
        forbidden.forEach { column ->
            assertTrue(
                "audit_log 不应含业务列 $column",
                columnsOf(Schema.CREATE_AUDIT).none { it == column },
            )
        }
        assertEquals(listOf("action", "at"), Schema.AUDIT_COLUMNS.drop(1))
    }
}
