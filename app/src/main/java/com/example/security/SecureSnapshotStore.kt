package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.security.KeyStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class SnapshotErrorCode {
    EMPTY_PAYLOAD,
    PAYLOAD_TOO_LARGE,
    CRYPTO_FAILURE,
    IO_FAILURE,
    CORRUPTED_DATA,
    NOT_FOUND
}

sealed class SnapshotResult<out T> {
    data class Success<T>(val value: T) : SnapshotResult<T>()
    data class Error(
        val code: SnapshotErrorCode,
        val message: String,
        val cause: Throwable? = null
    ) : SnapshotResult<Nothing>()
}

data class SnapshotMetadata(
    val savedAtEpochMs: Long,
    val charCount: Int,
    val sha256: String
) {
    fun formattedTimestamp(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        return sdf.format(Date(savedAtEpochMs))
    }
}

interface SnapshotCipher {
    fun encrypt(plaintext: ByteArray): ByteArray
    fun decrypt(envelope: ByteArray): ByteArray
}

interface SnapshotStorageBackend {
    fun writeAtomically(data: ByteArray, metadata: SnapshotMetadata): SnapshotResult<Unit>
    fun readAll(): ByteArray?
    fun readMetadata(): SnapshotMetadata?
    fun delete(): Boolean
}

/**
 * Hardware-backed Android Keystore AES-256-GCM cipher.
 * Envelope format: [1 byte version=1][1 byte ivLen][iv bytes][ciphertext + 128-bit GCM tag]
 */
class AndroidKeystoreAesGcmCipher(
    private val keyAlias: String = KEYSTORE_ALIAS
) : SnapshotCipher {

    override fun encrypt(plaintext: ByteArray): ByteArray {
        val secretKey = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        require(iv.size in 12..16) { "Invalid GCM IV length: ${iv.size}" }
        val ciphertext = cipher.doFinal(plaintext)
        return ByteBuffer.allocate(2 + iv.size + ciphertext.size)
            .put(ENVELOPE_VERSION)
            .put(iv.size.toByte())
            .put(iv)
            .put(ciphertext)
            .array()
    }

    override fun decrypt(envelope: ByteArray): ByteArray {
        require(envelope.size > 2 + 12 + 16) { "Encrypted snapshot envelope is truncated." }
        val buffer = ByteBuffer.wrap(envelope)
        val version = buffer.get()
        require(version == ENVELOPE_VERSION) { "Unsupported snapshot envelope version: $version" }
        val ivLength = buffer.get().toInt() and 0xFF
        require(ivLength in 12..16) { "Invalid GCM IV length: $ivLength" }
        require(buffer.remaining() > ivLength + 16) { "Corrupted ciphertext length." }
        val iv = ByteArray(ivLength)
        buffer.get(iv)
        val ciphertext = ByteArray(buffer.remaining())
        buffer.get(ciphertext)

        val secretKey = getExistingKey()
            ?: throw IllegalStateException("مفتاح التشفير غير موجود في Android Keystore.")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun getExistingKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return keyStore.getKey(keyAlias, null) as? SecretKey
    }

    private fun getOrCreateKey(): SecretKey {
        getExistingKey()?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_SIZE_BITS)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEYSTORE_ALIAS = "bm_financial_snapshot_aes_key_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_SIZE_BITS = 256
        const val GCM_TAG_BITS = 128
        const val ENVELOPE_VERSION: Byte = 1
    }
}

private class FileSnapshotStorageBackend(context: Context) : SnapshotStorageBackend {
    private val directory = File(context.filesDir, "bm_snapshots")
    private val snapshotFile = File(directory, "latest.enc")
    private val tempFile = File(directory, "latest.enc.tmp")
    private val prefs = context.getSharedPreferences("bm_secure_snapshots", Context.MODE_PRIVATE)

    override fun writeAtomically(data: ByteArray, metadata: SnapshotMetadata): SnapshotResult<Unit> {
        return try {
            if (!directory.exists() && !directory.mkdirs()) {
                return SnapshotResult.Error(
                    SnapshotErrorCode.IO_FAILURE,
                    "تعذر إنشاء مجلد التخزين المشفر."
                )
            }
            FileOutputStream(tempFile).use { fos ->
                fos.write(data)
                fos.flush()
                fos.fd.sync()
            }
            if (snapshotFile.exists() && !snapshotFile.delete()) {
                tempFile.delete()
                return SnapshotResult.Error(
                    SnapshotErrorCode.IO_FAILURE,
                    "تعذر استبدال ملف اللقطة المشفرة القديم."
                )
            }
            if (!tempFile.renameTo(snapshotFile)) {
                tempFile.delete()
                return SnapshotResult.Error(
                    SnapshotErrorCode.IO_FAILURE,
                    "فشل النقل الذري لملف اللقطة المشفرة."
                )
            }
            val savedPrefs = prefs.edit()
                .putLong(KEY_SAVED_AT, metadata.savedAtEpochMs)
                .putInt(KEY_CHAR_COUNT, metadata.charCount)
                .putString(KEY_SHA256, metadata.sha256)
                .commit()
            if (!savedPrefs) {
                return SnapshotResult.Error(
                    SnapshotErrorCode.IO_FAILURE,
                    "تعذر حفظ البيانات الوصفية للقطة المشفرة."
                )
            }
            SnapshotResult.Success(Unit)
        } catch (e: Exception) {
            tempFile.delete()
            SnapshotResult.Error(
                SnapshotErrorCode.IO_FAILURE,
                "خطأ إدخال/إخراج أثناء الحفظ المشفر: ${e.message ?: "غير معروف"}",
                e
            )
        }
    }

    override fun readAll(): ByteArray? {
        if (!snapshotFile.exists()) return null
        return snapshotFile.readBytes()
    }

    override fun readMetadata(): SnapshotMetadata? {
        if (!snapshotFile.exists()) return null
        val savedAt = prefs.getLong(KEY_SAVED_AT, -1L)
        val charCount = prefs.getInt(KEY_CHAR_COUNT, -1)
        val sha = prefs.getString(KEY_SHA256, null)
        if (savedAt <= 0L || charCount <= 0 || sha.isNullOrBlank()) return null
        return SnapshotMetadata(savedAtEpochMs = savedAt, charCount = charCount, sha256 = sha)
    }

    override fun delete(): Boolean {
        val fileRemoved = !snapshotFile.exists() || snapshotFile.delete()
        val tempRemoved = !tempFile.exists() || tempFile.delete()
        val prefsCleared = prefs.edit().clear().commit()
        return fileRemoved && tempRemoved && prefsCleared
    }

    private companion object {
        const val KEY_SAVED_AT = "saved_at_ms"
        const val KEY_CHAR_COUNT = "char_count"
        const val KEY_SHA256 = "sha256"
    }
}

/**
 * Local encrypted snapshot store using Android Keystore + AES-256-GCM.
 * Explicitly enforces the 2,000,000 character cap and surfaces every failure without silent drops.
 */
class SecureSnapshotStore(
    private val cipher: SnapshotCipher,
    private val backend: SnapshotStorageBackend,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    constructor(context: Context) : this(
        cipher = AndroidKeystoreAesGcmCipher(),
        backend = FileSnapshotStorageBackend(context.applicationContext)
    )

    fun saveSnapshot(jsonPayload: String): SnapshotResult<SnapshotMetadata> {
        if (jsonPayload.isEmpty()) {
            return SnapshotResult.Error(
                code = SnapshotErrorCode.EMPTY_PAYLOAD,
                message = "بيانات اللقطة فارغة ولا يمكن حفظها."
            )
        }
        if (jsonPayload.length > MAX_SNAPSHOT_CHARS) {
            return SnapshotResult.Error(
                code = SnapshotErrorCode.PAYLOAD_TOO_LARGE,
                message = "حجم البيانات (${jsonPayload.length} حرف) يتجاوز الحد الأقصى المسموح ($MAX_SNAPSHOT_CHARS حرف)."
            )
        }

        val plainBytes = jsonPayload.toByteArray(Charsets.UTF_8)
        val hash = AssetIntegrityChecker.sha256Hex(plainBytes)
        val encrypted = try {
            cipher.encrypt(plainBytes)
        } catch (e: Exception) {
            return SnapshotResult.Error(
                code = SnapshotErrorCode.CRYPTO_FAILURE,
                message = "تعذر تشفير اللقطة عبر Keystore/AES-GCM: ${e.message ?: "خطأ غير معروف"}",
                cause = e
            )
        }

        val metadata = SnapshotMetadata(
            savedAtEpochMs = clockMs(),
            charCount = jsonPayload.length,
            sha256 = hash
        )
        return when (val writeResult = backend.writeAtomically(encrypted, metadata)) {
            is SnapshotResult.Success -> SnapshotResult.Success(metadata)
            is SnapshotResult.Error -> writeResult
        }
    }

    fun loadSnapshot(): SnapshotResult<String> {
        val envelope = try {
            backend.readAll()
        } catch (e: Exception) {
            return SnapshotResult.Error(
                code = SnapshotErrorCode.IO_FAILURE,
                message = "تعذر قراءة اللقطة المشفرة من التخزين: ${e.message ?: "خطأ غير معروف"}",
                cause = e
            )
        } ?: return SnapshotResult.Error(
            code = SnapshotErrorCode.NOT_FOUND,
            message = "لا توجد لقطة مشفرة محفوظة."
        )

        val plainBytes = try {
            cipher.decrypt(envelope)
        } catch (e: Exception) {
            return SnapshotResult.Error(
                code = SnapshotErrorCode.CRYPTO_FAILURE,
                message = "تعذر فك تشفير اللقطة المالية: ${e.message ?: "بيانات تالفة أو مفتاح غير مطابق"}",
                cause = e
            )
        }

        val decoded = String(plainBytes, Charsets.UTF_8)
        if (decoded.length > MAX_SNAPSHOT_CHARS) {
            return SnapshotResult.Error(
                code = SnapshotErrorCode.PAYLOAD_TOO_LARGE,
                message = "اللقطة المفكوكة تتجاوز الحد الأقصى المسموح ($MAX_SNAPSHOT_CHARS حرف)."
            )
        }

        val expectedMeta = backend.readMetadata()
        if (expectedMeta != null) {
            val actualHash = AssetIntegrityChecker.sha256Hex(plainBytes)
            if (!actualHash.equals(expectedMeta.sha256, ignoreCase = true)) {
                return SnapshotResult.Error(
                    code = SnapshotErrorCode.CORRUPTED_DATA,
                    message = "فشل التحقق من سلامة اللقطة المشفرة بعد فك التشفير."
                )
            }
        }
        return SnapshotResult.Success(decoded)
    }

    fun getMetadata(): SnapshotMetadata? = try {
        backend.readMetadata()
    } catch (_: Exception) {
        null
    }

    fun clearSnapshot(): SnapshotResult<Unit> {
        return try {
            if (backend.delete()) {
                SnapshotResult.Success(Unit)
            } else {
                SnapshotResult.Error(
                    SnapshotErrorCode.IO_FAILURE,
                    "تعذر حذف ملف اللقطة المشفرة بالكامل."
                )
            }
        } catch (e: Exception) {
            SnapshotResult.Error(
                SnapshotErrorCode.IO_FAILURE,
                "خطأ أثناء حذف اللقطة المشفرة: ${e.message ?: "غير معروف"}",
                e
            )
        }
    }

    companion object {
        const val MAX_SNAPSHOT_CHARS = 2_000_000
    }
}
