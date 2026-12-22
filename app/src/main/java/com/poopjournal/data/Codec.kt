package com.poopjournal.data

import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.CipherMode
import com.poopjournal.domain.DurationBucket
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.Marker
import com.poopjournal.domain.PoopRecord
import com.poopjournal.domain.Posture
import com.poopjournal.domain.RecordStatus
import com.poopjournal.domain.SCHEMA_VERSION
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Shape
import com.poopjournal.domain.Stool
import com.poopjournal.domain.Validate
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 记录与列值之间的编解码。
 *
 * - `CipherCodec`：SQLCipher 整库加密，字段按明文列值落库（仅做拼接）
 * - `FallbackCodec`：退化等价路径，`note` / `scene_custom` 用 AES-256-GCM 逐字段加密（AAD = `recordId:field`），
 *   枚举与受控数值字段用 HMAC-SHA256 令牌入库，令牌可由枚举全集反查还原
 */
interface RecordCodec {

    val mode: CipherMode

    /** 记录 → 列名到列值的映射（列名取自 `Schema.RECORD_COLUMNS`）。 */
    fun encode(record: PoopRecord): Map<String, Any?>

    /** 列值 → 记录；任一字段解密/反查失败返回 null（调用方给 `ReadResult.Unreadable`，不得覆盖原库）。 */
    fun decode(columns: Map<String, Any?>): PoopRecord?
}

/** 受控取值域（令牌化与反查的范围取自枚举全集）。 */
enum class TokenDomain(val values: List<String>) {
    SHAPE(Shape.entries.map { it.code.toString() }),
    COLOR(ColorTone.entries.map { it.code }),
    MARKER(Marker.entries.map { it.code }),
    EASE(Ease.entries.map { it.code.toString() }),
    DURATION(DurationBucket.entries.map { it.code }),
    FEELING(Feeling.entries.map { it.code }),
    POSTURE(Posture.entries.map { it.code }),
    STOOL(Stool.entries.map { it.code.toString() }),
    SCENE(Scene.entries.map { it.code }),
    STATUS(RecordStatus.entries.map { it.name }),
}

/** SQLCipher 主方案：整库加密，列值原样。 */
object CipherCodec : RecordCodec {

    override val mode: CipherMode = CipherMode.SQLCIPHER

    override fun encode(record: PoopRecord): Map<String, Any?> = RecordMapping.columns(record)

    override fun decode(columns: Map<String, Any?>): PoopRecord? = RecordMapping.fromColumns(columns)
}

/**
 * 退化等价编码（SQLCipher 不可用时等价替代，接口不变）：
 *
 * - 自由文本 `note` / `scene_custom`：AES-256-GCM 逐字段，`base64(12B IV || ct)`，AAD = `recordId:field`
 * - 枚举与受控数值字段：`token(v) = base64(HMAC-SHA256(salt, "域|v"))`，盐 = SHA-256(DEK) 前 16 字节
 *   （随 DEK 派生，等价每设备随机盐，`db.key` 文件格式保持 `[1B version][12B IV][ct]` 不变）
 * - 反查用枚举全集建表，不可逆的令牌一律视为读取失败
 */
class FallbackCodec(dek: ByteArray) : RecordCodec {

    override val mode: CipherMode = CipherMode.FALLBACK

    private val aesKey = SecretKeySpec(sha256(dek).copyOf(32), "AES")
    private val salt: ByteArray = sha256(dek).copyOfRange(0, 16)
    private val random = SecureRandom()

    private val forward: Map<TokenDomain, Map<String, String>> = TokenDomain.entries.associateWith { domain ->
        domain.values.associateBy { token(domain, it) }
    }

    private val backward: Map<TokenDomain, Map<String, String>> = TokenDomain.entries.associateWith { domain ->
        domain.values.associateWith { token(domain, it) }
    }

    // ---- 令牌 ----

    fun token(domain: TokenDomain, value: String): String {
        require(value in domain.values) { "取值不在 ${domain.name} 域内" }
        return encodeToken(domain, value)
    }

    /** 令牌反查；未知令牌返回 null（说明数据不属于本设备/本密钥）。 */
    fun resolve(domain: TokenDomain, token: String): String? = forward[domain]?.get(token)

    /** 全量令牌表（诊断 / 迁移用，不得落日志）。 */
    fun tokenTable(domain: TokenDomain): Map<String, String> = backward[domain].orEmpty()

    private fun encodeToken(domain: TokenDomain, value: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(salt, "HmacSHA256"))
        val digest = mac.doFinal("${domain.name}|$value".toByteArray())
        return Base64.getEncoder().encodeToString(digest)
    }

    // ---- 字段加密（AAD = recordId:field） ----

    fun sealField(recordId: String, field: String, plain: String): String {
        val iv = ByteArray(IV_SIZE).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD("$recordId:$field".toByteArray())
        val encrypted = cipher.doFinal(plain.toByteArray())
        return Base64.getEncoder().encodeToString(iv + encrypted)
    }

    /** 解密失败（含 AAD 不匹配）返回 null。 */
    fun openField(recordId: String, field: String, sealed: String): String? = try {
        val raw = Base64.getDecoder().decode(sealed)
        if (raw.size <= IV_SIZE) {
            null
        } else {
            val iv = raw.copyOfRange(0, IV_SIZE)
            val body = raw.copyOfRange(IV_SIZE, raw.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD("$recordId:$field".toByteArray())
            String(cipher.doFinal(body))
        }
    } catch (t: Throwable) {
        null
    }

    // ---- 记录编解码 ----

    override fun encode(record: PoopRecord): Map<String, Any?> = mapOf(
        "id" to record.id,
        "occurred_at" to record.occurredAt,
        "shape" to token(TokenDomain.SHAPE, record.shape.code.toString()),
        "color" to token(TokenDomain.COLOR, record.color.code),
        "abnormal_markers" to record.abnormalMarkers.joinToString(",") {
            token(TokenDomain.MARKER, it.code)
        },
        "ease" to token(TokenDomain.EASE, record.ease.code.toString()),
        "duration" to record.duration?.let { token(TokenDomain.DURATION, it.code) },
        "feeling" to record.feeling?.let { token(TokenDomain.FEELING, it.code) },
        "posture" to record.posture?.let { token(TokenDomain.POSTURE, it.code) },
        "stool" to record.stool?.let { token(TokenDomain.STOOL, it.code.toString()) },
        "scene" to record.scene?.let { token(TokenDomain.SCENE, it.code) },
        "scene_custom" to record.sceneCustom?.let { sealField(record.id, "scene_custom", it) },
        "note" to record.note?.let { sealField(record.id, "note", it) },
        "status" to token(TokenDomain.STATUS, record.status.name),
        "deleted_at" to record.deletedAt,
        "created_at" to record.createdAt,
        "updated_at" to record.updatedAt,
        "version" to record.version,
        "schema_version" to record.schemaVersion,
    )

    override fun decode(columns: Map<String, Any?>): PoopRecord? {
        val id = columns["id"] as? String ?: return null
        val shape = resolveText(columns["shape"], TokenDomain.SHAPE)?.toIntOrNull()
            ?.let { Shape.fromCode(it) } ?: return null
        val color = resolveText(columns["color"], TokenDomain.COLOR)?.let { ColorTone.fromCode(it) }
            ?: return null
        val ease = resolveText(columns["ease"], TokenDomain.EASE)?.toIntOrNull()?.let { Ease.fromCode(it) }
            ?: return null
        val status = resolveText(columns["status"], TokenDomain.STATUS)?.let { name ->
            RecordStatus.entries.firstOrNull { it.name == name }
        } ?: return null

        val markers = mutableSetOf<Marker>()
        val rawMarkers = columns["abnormal_markers"] as? String
        if (!rawMarkers.isNullOrBlank()) {
            rawMarkers.split(',').forEach { tokenText ->
                if (tokenText.isBlank()) return@forEach
                val value = resolve(TokenDomain.MARKER, tokenText) ?: return null
                markers += Marker.fromCode(value) ?: return null
            }
        }

        val duration = columns["duration"]?.let { raw ->
            resolveText(raw, TokenDomain.DURATION)?.let { DurationBucket.fromCode(it) } ?: return null
        }
        val feeling = columns["feeling"]?.let { raw ->
            resolveText(raw, TokenDomain.FEELING)?.let { Feeling.fromCode(it) } ?: return null
        }
        val posture = columns["posture"]?.let { raw ->
            resolveText(raw, TokenDomain.POSTURE)?.let { Posture.fromCode(it) } ?: return null
        }
        val stool = columns["stool"]?.let { raw ->
            resolveText(raw, TokenDomain.STOOL)?.toIntOrNull()?.let { Stool.fromCode(it) } ?: return null
        }
        val scene = columns["scene"]?.let { raw ->
            resolveText(raw, TokenDomain.SCENE)?.let { Scene.fromCode(it) } ?: return null
        }
        val sceneCustom = (columns["scene_custom"] as? String)?.let { sealed ->
            openField(id, "scene_custom", sealed) ?: return null
        }
        val note = (columns["note"] as? String)?.let { sealed ->
            openField(id, "note", sealed) ?: return null
        }

        return PoopRecord(
            id = id,
            occurredAt = (columns["occurred_at"] as? Number)?.toLong() ?: return null,
            shape = shape,
            color = color,
            abnormalMarkers = Validate.normalizeMarkers(markers),
            ease = ease,
            duration = duration,
            feeling = feeling,
            posture = posture,
            stool = stool,
            scene = scene,
            sceneCustom = sceneCustom,
            note = note,
            status = status,
            deletedAt = (columns["deleted_at"] as? Number)?.toLong(),
            createdAt = (columns["created_at"] as? Number)?.toLong() ?: return null,
            updatedAt = (columns["updated_at"] as? Number)?.toLong() ?: return null,
            version = (columns["version"] as? Number)?.toInt() ?: 1,
            schemaVersion = (columns["schema_version"] as? Number)?.toInt() ?: SCHEMA_VERSION,
        )
    }

    private fun resolveText(raw: Any?, domain: TokenDomain): String? {
        val tokenText = raw as? String ?: return null
        return resolve(domain, tokenText)
    }

    companion object {
        const val TRANSFORMATION: String = "AES/GCM/NoPadding"
        const val IV_SIZE: Int = 12
        const val TAG_BITS: Int = 128

        private fun sha256(bytes: ByteArray): ByteArray =
            MessageDigest.getInstance("SHA-256").digest(bytes)
    }
}
