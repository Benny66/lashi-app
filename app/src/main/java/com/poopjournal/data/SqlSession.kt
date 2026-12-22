package com.poopjournal.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import net.zetetic.database.sqlcipher.SQLiteDatabase as CipherDatabase

/**
 * 一行查询结果（列名 -> 值）。纯数据类，可脱离 Android 在 JVM 单测里构造与断言。
 */
class Row(private val values: Map<String, Any?>) {

    operator fun get(column: String): Any? = values[column]

    fun has(column: String): Boolean = values.containsKey(column)

    fun string(column: String): String? = values[column]?.toString()

    fun long(column: String): Long? = (values[column] as? Number)?.toLong()

    fun int(column: String): Int? = (values[column] as? Number)?.toInt()

    fun bool(column: String, default: Boolean = false): Boolean = (int(column) ?: (if (default) 1 else 0)) != 0

    companion object {
        fun of(vararg pairs: Pair<String, Any?>): Row = Row(pairs.toMap())
    }
}

/**
 * SQL 会话抽象：`exec` / 带参 `exec` / `query` / `transaction` / 受影响行数 `update`。
 * 两个实现：`FrameworkSession`（系统 SQLite）与 `SqlCipherSession`（加密码整库）。
 */
interface SqlSession {
    fun exec(sql: String)

    fun exec(sql: String, args: List<Any?>)

    fun query(sql: String, args: List<Any?> = emptyList()): List<Row>

    /** 执行写入语句并返回受影响行数。 */
    fun update(sql: String, args: List<Any?> = emptyList()): Int

    fun <T> transaction(block: () -> T): T

    fun close()
}

private fun Cursor.toRows(): List<Row> {
    val names = columnNames
    val rows = ArrayList<Row>(count)
    while (moveToNext()) {
        val values = HashMap<String, Any?>(names.size)
        names.forEachIndexed { index, name ->
            values[name] = when (getType(index)) {
                Cursor.FIELD_TYPE_NULL -> null
                Cursor.FIELD_TYPE_INTEGER -> getLong(index)
                Cursor.FIELD_TYPE_FLOAT -> getDouble(index)
                Cursor.FIELD_TYPE_BLOB -> getBlob(index)
                else -> getString(index)
            }
        }
        rows.add(Row(values))
    }
    return rows
}

private fun Array<Any?>.asBindArgs(): Array<String> = map { it?.toString() ?: "" }.toTypedArray()

/** 系统 SQLite 实现（退化等价路径）。 */
class FrameworkSession(private val helper: SQLiteOpenHelper) : SqlSession {

    private val db: SQLiteDatabase get() = helper.writableDatabase

    override fun exec(sql: String) {
        db.execSQL(sql)
    }

    override fun exec(sql: String, args: List<Any?>) {
        db.execSQL(sql, args.toTypedArray())
    }

    override fun query(sql: String, args: List<Any?>): List<Row> =
        db.rawQuery(sql, args.toTypedArray().asBindArgs()).use { it.toRows() }

    override fun update(sql: String, args: List<Any?>): Int {
        exec(sql, args)
        return query("SELECT changes() AS changed").firstOrNull()?.int("changed") ?: 0
    }

    override fun <T> transaction(block: () -> T): T {
        val database = db
        database.beginTransaction()
        try {
            val result = block()
            database.setTransactionSuccessful()
            return result
        } finally {
            database.endTransaction()
        }
    }

    override fun close() {
        runCatching { helper.close() }
    }
}

/** SQLCipher 实现（主方案：整库加密）。 */
class SqlCipherSession private constructor(
    private val db: CipherDatabase,
) : SqlSession {

    override fun exec(sql: String) {
        db.execSQL(sql)
    }

    override fun exec(sql: String, args: List<Any?>) {
        db.execSQL(sql, args.toTypedArray())
    }

    override fun query(sql: String, args: List<Any?>): List<Row> =
        db.rawQuery(sql, args.toTypedArray().asBindArgs()).use { it.toRows() }

    override fun update(sql: String, args: List<Any?>): Int {
        exec(sql, args)
        return query("SELECT changes() AS changed").firstOrNull()?.int("changed") ?: 0
    }

    override fun <T> transaction(block: () -> T): T {
        db.beginTransaction()
        try {
            val result = block()
            db.setTransactionSuccessful()
            return result
        } finally {
            db.endTransaction()
        }
    }

    override fun close() {
        runCatching { db.close() }
    }

    companion object {
        const val LIBRARY_NAME: String = "sqlcipher"

        /**
         * 打开（或创建）加密码数据库。必须先 `System.loadLibrary("sqlcipher")`。
         * passphrase 为 DEK 的 Base64。
         */
        fun open(file: java.io.File, passphrase: String): SqlCipherSession {
            System.loadLibrary(LIBRARY_NAME)
            val database = CipherDatabase.openOrCreateDatabase(
                file,
                passphrase,
                null as CipherDatabase.CursorFactory?,
                null as net.zetetic.database.DatabaseErrorHandler?,
            )
            return SqlCipherSession(database)
        }
    }
}

/** 系统 SQLite 的打开/建表辅助（`onCreate` 走同一套 [Schema]）。 */
class JournalOpenHelper(
    context: Context,
    name: String = Schema.DB_NAME,
    version: Int = Schema.VERSION,
) : SQLiteOpenHelper(context, name, null, version) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.rawQuery(Schema.PRAGMA_SECURE_DELETE, null).use { it.moveToFirst() }
    }

    override fun onCreate(db: SQLiteDatabase) {
        Schema.CREATE_STATEMENTS.forEach { db.execSQL(it) }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // v1 尚无迁移；建表语句全部 IF NOT EXISTS，重跑即可
        Schema.CREATE_STATEMENTS.forEach { db.execSQL(it) }
    }
}
