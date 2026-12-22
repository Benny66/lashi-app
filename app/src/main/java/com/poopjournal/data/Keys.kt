package com.poopjournal.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** DEK 读取结果。 */
sealed interface KeyState {
    /** 拿到 32 字节 DEK。 */
    data class Ready(val dek: ByteArray) : KeyState

    /** 还没有密钥（本次允许生成时不会返回它）。 */
    object Missing : KeyState

    /** 密钥文件/Keystore 条目不可解密：不得覆盖或删除原文件，由调用方提示「数据无法读取」。 */
    object Unreadable : KeyState
}

/** 密钥提供者（JVM 侧注入 fake；运行时用 `AndroidKeystoreKeyProvider`）。 */
interface KeyProvider {
    fun load(createIfMissing: Boolean = true): KeyState

    /** 清空数据时删除密钥文件与 Keystore 条目。 */
    fun delete()
}

/**
 * `db.key` 文件信封：`[1B version][12B IV][ct]`（纯 Kotlin，JVM 可测）。
 */
object KeyEnvelope {

    const val VERSION: Int = 1
    const val IV_SIZE: Int = 12
    const val DEK_SIZE: Int = 32
    const val HEADER_SIZE: Int = 1 + IV_SIZE

    fun pack(iv: ByteArray, cipherText: ByteArray, version: Int = VERSION): ByteArray {
        require(iv.size == IV_SIZE) { "iv 必须为 $IV_SIZE 字节" }
        val out = ByteArray(HEADER_SIZE + cipherText.size)
        out[0] = version.toByte()
        System.arraycopy(iv, 0, out, 1, IV_SIZE)
        System.arraycopy(cipherText, 0, out, HEADER_SIZE, cipherText.size)
        return out
    }

    fun versionOf(envelope: ByteArray): Int? = if (envelope.isEmpty()) null else envelope[0].toInt()

    fun isSupported(envelope: ByteArray): Boolean =
        envelope.size > HEADER_SIZE && versionOf(envelope) == VERSION

    fun ivOf(envelope: ByteArray): ByteArray? {
        if (!isSupported(envelope)) return null
        return envelope.copyOfRange(1, 1 + IV_SIZE)
    }

    fun cipherTextOf(envelope: ByteArray): ByteArray? {
        if (!isSupported(envelope)) return null
        return envelope.copyOfRange(HEADER_SIZE, envelope.size)
    }
}

/**
 * 运行时密钥提供者：Android Keystore 的 AES-256-GCM 密钥（alias `poopjournal.dek.v1`）包裹 DEK，
 * 信封写入 `noBackupFilesDir/db.key`。
 *
 * 无法解密时只返回 [KeyState.Unreadable]，**不覆盖、不删除**原文件。
 */
class AndroidKeystoreKeyProvider(
    private val keyFile: File,
) : KeyProvider {

    override fun load(createIfMissing: Boolean): KeyState {
        if (!keyFile.exists()) {
            if (!createIfMissing) return KeyState.Missing
            val dek = ByteArray(KeyEnvelope.DEK_SIZE).also { SecureRandom().nextBytes(it) }
            return try {
                val iv = ByteArray(KeyEnvelope.IV_SIZE).also { SecureRandom().nextBytes(it) }
                val cipherText = encrypt(iv, dek)
                keyFile.parentFile?.mkdirs()
                keyFile.writeBytes(KeyEnvelope.pack(iv, cipherText))
                KeyState.Ready(dek)
            } catch (t: Throwable) {
                KeyState.Unreadable
            }
        }
        return try {
            val envelope = keyFile.readBytes()
            val iv = KeyEnvelope.ivOf(envelope) ?: return KeyState.Unreadable
            val cipherText = KeyEnvelope.cipherTextOf(envelope) ?: return KeyState.Unreadable
            val dek = decrypt(iv, cipherText)
            if (dek.size != KeyEnvelope.DEK_SIZE) KeyState.Unreadable else KeyState.Ready(dek)
        } catch (t: Throwable) {
            KeyState.Unreadable
        }
    }

    override fun delete() {
        runCatching { if (keyFile.exists()) keyFile.delete() }
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(ALIAS)) keyStore.deleteEntry(ALIAS)
        }
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(false)
            .setRandomizedEncryptionRequired(false)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(iv: ByteArray, plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(plain)
    }

    private fun decrypt(iv: ByteArray, cipherText: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(cipherText)
    }

    companion object {
        const val ALIAS: String = "poopjournal.dek.v1"
        const val ANDROID_KEYSTORE: String = "AndroidKeyStore"
        const val TRANSFORMATION: String = "AES/GCM/NoPadding"
        const val TAG_BITS: Int = 128
        const val KEY_FILE_NAME: String = "db.key"
    }
}

/** 固定 DEK 的提供者（JVM 单测用）；给了 [keyFile] 时 `delete()` 会真的删掉该文件。 */
class StaticKeyProvider(
    private val dek: ByteArray,
    private val keyFile: File? = null,
) : KeyProvider {
    var deleted: Boolean = false
        private set

    override fun load(createIfMissing: Boolean): KeyState = KeyState.Ready(dek)

    override fun delete() {
        deleted = true
        runCatching { if (keyFile != null && keyFile.exists()) keyFile.delete() }
    }
}
