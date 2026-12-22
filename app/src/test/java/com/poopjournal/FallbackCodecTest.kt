package com.poopjournal

import com.poopjournal.data.CipherCodec
import com.poopjournal.data.FallbackCodec
import com.poopjournal.data.KeyEnvelope
import com.poopjournal.data.TokenDomain
import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.DurationBucket
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.Marker
import com.poopjournal.domain.Posture
import com.poopjournal.domain.RecordStatus
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Shape
import com.poopjournal.domain.Stool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FallbackCodecTest {

    private val dek = ByteArray(32) { index -> (index + 1).toByte() }
    private val codec = FallbackCodec(dek)

    private fun fullRecord() = testRecord(
        id = "record-1",
        occurredAt = 1_700_000_000_000L,
        shape = Shape.CRACKED,
        color = ColorTone.DARK_BROWN,
        abnormalMarkers = setOf(Marker.MUCUS, Marker.OILY),
        ease = Ease.EFFORTFUL,
        duration = DurationBucket.GT10,
        feeling = Feeling.UNWELL,
        posture = Posture.SIT,
        stool = Stool.USED,
        scene = Scene.OTHER,
        sceneCustom = "外婆家",
        note = "有点干，多喝水",
        status = RecordStatus.SAVED,
        createdAt = 1_700_000_000_000L,
        updatedAt = 1_700_000_600_000L,
        version = 3,
    )

    @Test
    fun tokenNeverContainsRawValue() {
        TokenDomain.entries.forEach { domain ->
            domain.values.forEach { value ->
                val token = codec.token(domain, value)
                assertFalse("令牌等于原值：$value", token == value)
                assertTrue("令牌应为 32 字节摘要", token.length >= 43)
                val raw = String(java.util.Base64.getDecoder().decode(token))
                assertFalse("令牌原始字节等于原值：$value", raw == value)
                if (value.length >= 4) {
                    // 4 字以上的代码名（颜色 / 场景 / 特征 / 状态）不得以子串形式泄露
                    assertFalse("令牌泄露原值：$value", token.contains(value))
                    assertFalse("令牌泄露原值：$value", raw.contains(value))
                }
            }
        }
    }

    @Test
    fun tokenIsDeterministicAndDomainSeparated() {
        val first = codec.token(TokenDomain.COLOR, "BROWN")
        assertEquals(first, codec.token(TokenDomain.COLOR, "BROWN"))
        val otherKey = FallbackCodec(ByteArray(32) { 99.toByte() })
        assertFalse(first == otherKey.token(TokenDomain.COLOR, "BROWN"))
    }

    @Test
    fun tokenResolvesBackToEveryValue() {
        TokenDomain.entries.forEach { domain ->
            domain.values.forEach { value ->
                assertEquals(value, codec.resolve(domain, codec.token(domain, value)))
            }
        }
        assertNull(codec.resolve(TokenDomain.COLOR, "not-a-token"))
    }

    @Test
    fun fieldEncryptionRoundTrips() {
        val sealed = codec.sealField("record-1", "note", "有点干，多喝水")
        assertEquals("有点干，多喝水", codec.openField("record-1", "note", sealed))
        assertFalse(sealed.contains("有点干"))
    }

    @Test
    fun aadMismatchFailsDecryption() {
        val sealed = codec.sealField("record-1", "note", "有点干")
        assertNull(codec.openField("record-2", "note", sealed))
        assertNull(codec.openField("record-1", "scene_custom", sealed))
        assertNull(codec.openField("record-1", "note", sealed.dropLast(4) + "AAAA"))
    }

    @Test
    fun recordRoundTripsThroughCodec() {
        val record = fullRecord()
        val encoded = codec.encode(record)
        assertEquals(record.id, encoded["id"])
        assertFalse(encoded["note"].toString().contains("多喝水"))
        assertFalse(encoded["color"].toString().contains("DARK_BROWN"))
        val decoded = codec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(record, decoded)
    }

    @Test
    fun tamperedRowBecomesUnreadable() {
        val encoded = codec.encode(fullRecord()).toMutableMap()
        encoded["note"] = "broken-cipher-text"
        assertNull(codec.decode(encoded))

        val wrongKey = FallbackCodec(ByteArray(32) { 7.toByte() })
        assertNull(wrongKey.decode(codec.encode(fullRecord())))
    }

    @Test
    fun nullFieldsStayNull() {
        val record = testRecord(id = "r", occurredAt = 5L).copy(
            duration = null,
            feeling = null,
            posture = null,
            stool = null,
            scene = null,
            sceneCustom = null,
            note = null,
            abnormalMarkers = emptySet(),
        )
        val encoded = codec.encode(record)
        assertEquals(record, codec.decode(encoded))
    }

    @Test
    fun cipherCodecIsIdentityOverFieldTable() {
        val record = fullRecord()
        assertEquals(record, CipherCodec.decode(CipherCodec.encode(record)))
        assertEquals(record.note, CipherCodec.encode(record)["note"])
        assertEquals("DARK_BROWN", CipherCodec.encode(record)["color"])
    }

    @Test
    fun keyEnvelopeLayoutIsVersionIvCipherText() {
        val iv = ByteArray(KeyEnvelope.IV_SIZE) { 5 }
        val ct = byteArrayOf(9, 8, 7)
        val envelope = KeyEnvelope.pack(iv, ct)
        assertEquals(1 + 12 + 3, envelope.size)
        assertEquals(1, envelope[0].toInt())
        assertEquals(1, KeyEnvelope.versionOf(envelope))
        assertTrue(KeyEnvelope.isSupported(envelope))
        assertEquals(iv.toList(), KeyEnvelope.ivOf(envelope)!!.toList())
        assertEquals(ct.toList(), KeyEnvelope.cipherTextOf(envelope)!!.toList())
        assertNull(KeyEnvelope.ivOf(ByteArray(0)))
        assertNull(KeyEnvelope.cipherTextOf(ByteArray(4)))
    }
}
