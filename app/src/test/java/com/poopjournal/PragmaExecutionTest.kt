package com.poopjournal

import com.poopjournal.data.DbOpener
import com.poopjournal.data.Row
import com.poopjournal.data.Schema
import com.poopjournal.data.SqlSession
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 真机回归：`PRAGMA secure_delete=ON` 会返回结果行，必须走 query/rawQuery。
 * 曾经在 SQLCipher 上以 execSQL 执行导致 `Queries can be performed using SQLiteDatabase query or
 * rawQuery methods only.`，首次同意后落入「数据无法读取」。此测试锁定该行为。
 */
class PragmaExecutionTest {

    private class RecordingSession : SqlSession {
        val execs = mutableListOf<String>()
        val queries = mutableListOf<String>()

        override fun exec(sql: String) {
            execs += sql
        }

        override fun exec(sql: String, args: List<Any?>) {
            execs += sql
        }

        override fun query(sql: String, args: List<Any?>): List<Row> {
            queries += sql
            return emptyList()
        }

        override fun update(sql: String, args: List<Any?>): Int {
            execs += sql
            return 0
        }

        override fun <T> transaction(block: () -> T): T = block()

        override fun close() = Unit
    }

    @Test
    fun ensureSchemaRunsPragmaViaQueryAndDdlViaExec() {
        val session = RecordingSession()
        DbOpener.ensureSchema(session)

        assertTrue("PRAGMA 必须走 query", Schema.PRAGMA_SECURE_DELETE in session.queries)
        assertFalse("PRAGMA 不得走 execSQL", Schema.PRAGMA_SECURE_DELETE in session.execs)
        Schema.CREATE_STATEMENTS.forEach { ddl ->
            assertTrue("DDL 应通过 exec 执行: $ddl", ddl in session.execs)
        }
    }
}
