package com.poopjournal

import com.poopjournal.data.ConsentGate
import com.poopjournal.data.StaticKeyProvider
import com.poopjournal.data.UnreadableReset
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * 「数据无法读取」页的「清空并重新开始」：
 * 密钥不可读时没有可用库会话，必须直接删库文件（含 -wal/-shm/-journal）、密钥与同意门控，回到同意页。
 */
class UnreadableResetTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun resetDeletesDatabaseFilesKeyAndGate() {
        val dir = temp.newFolder()
        val db = File(dir, "poopjournal.db").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val wal = File(dir, "poopjournal.db-wal").apply { writeBytes(byteArrayOf(4)) }
        val shm = File(dir, "poopjournal.db-shm").apply { writeBytes(byteArrayOf(5)) }
        val keyFile = File(dir, "db.key").apply { writeBytes(byteArrayOf(6, 7)) }
        val gate = ConsentGate.of(dir).apply { write() }
        val keyProvider = StaticKeyProvider(ByteArray(32) { 9 }, keyFile)

        val ok = UnreadableReset.reset(listOf(db, wal, shm), keyProvider, gate)

        assertTrue(ok)
        assertFalse("原库必须删除", db.exists())
        assertFalse("wal 必须删除", wal.exists())
        assertFalse("shm 必须删除", shm.exists())
        assertFalse("db.key 必须删除", keyFile.exists())
        assertTrue("KeyProvider.delete 必须被调用（含 Keystore 条目）", keyProvider.deleted)
        assertFalse("同意门控必须删除（回到同意页）", gate.exists())
    }

    @Test
    fun resetIsIdempotentWhenFilesAlreadyGone() {
        val dir = temp.newFolder()
        val db = File(dir, "poopjournal.db")
        val gate = ConsentGate.of(dir)
        val keyProvider = StaticKeyProvider(ByteArray(32) { 9 }, File(dir, "db.key"))

        assertTrue(UnreadableReset.reset(listOf(db), keyProvider, gate))
        assertFalse(db.exists())
        assertFalse(gate.exists())
    }
}