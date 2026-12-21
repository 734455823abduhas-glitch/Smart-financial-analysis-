package com.example.security

import android.content.Context
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale

sealed class IntegrityResult {
    data class Verified(
        val actualSha256: String,
        val expectedSha256: String
    ) : IntegrityResult()

    data class Failed(
        val reason: String,
        val actualSha256: String?,
        val expectedSha256: String?
    ) : IntegrityResult()
}

/**
 * Verifies the SHA-256 checksum of `assets/www/index.html` against `assets/www/index.html.sha256`
 * before initializing the embedded financial engine.
 */
object AssetIntegrityChecker {
    const val ENGINE_ASSET_PATH = "www/index.html"
    const val ENGINE_SHA256_ASSET_PATH = "www/index.html.sha256"

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.toHexStringLower()
    }

    fun sha256Hex(input: InputStream): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            md.update(buffer, 0, read)
        }
        return md.digest().toHexStringLower()
    }

    fun verify(actualBytes: ByteArray, expectedHashRaw: String): IntegrityResult {
        val expected = parseExpectedHash(expectedHashRaw)
            ?: return IntegrityResult.Failed(
                reason = "ملف البصمة index.html.sha256 غير صالح أو فارغ.",
                actualSha256 = null,
                expectedSha256 = expectedHashRaw.trim().ifEmpty { null }
            )
        val actual = sha256Hex(actualBytes)
        return if (actual.equals(expected, ignoreCase = true)) {
            IntegrityResult.Verified(actualSha256 = actual, expectedSha256 = expected)
        } else {
            IntegrityResult.Failed(
                reason = "عدم تطابق بصمة index.html! المتوقع: $expected — الفعلي: $actual",
                actualSha256 = actual,
                expectedSha256 = expected
            )
        }
    }

    fun verifyAssets(
        context: Context,
        assetPath: String = ENGINE_ASSET_PATH,
        shaAssetPath: String = ENGINE_SHA256_ASSET_PATH
    ): IntegrityResult {
        val expectedRaw = try {
            context.assets.open(shaAssetPath).use { it.bufferedReader(Charsets.UTF_8).readText() }
        } catch (e: Exception) {
            return IntegrityResult.Failed(
                reason = "تعذر قراءة ملف البصمة $shaAssetPath: ${e.message ?: "خطأ غير معروف"}",
                actualSha256 = null,
                expectedSha256 = null
            )
        }

        val expected = parseExpectedHash(expectedRaw)
            ?: return IntegrityResult.Failed(
                reason = "صيغة البصمة في $shaAssetPath غير صالحة.",
                actualSha256 = null,
                expectedSha256 = expectedRaw.trim().ifEmpty { null }
            )

        val actual = try {
            context.assets.open(assetPath).use { sha256Hex(it) }
        } catch (e: Exception) {
            return IntegrityResult.Failed(
                reason = "تعذر قراءة ملف المحرك $assetPath: ${e.message ?: "خطأ غير معروف"}",
                actualSha256 = null,
                expectedSha256 = expected
            )
        }

        return if (actual.equals(expected, ignoreCase = true)) {
            IntegrityResult.Verified(actualSha256 = actual, expectedSha256 = expected)
        } else {
            IntegrityResult.Failed(
                reason = "فشل التحقق من بصمة $assetPath — الملف لا يطابق البصمة المعتمدة.",
                actualSha256 = actual,
                expectedSha256 = expected
            )
        }
    }

    internal fun parseExpectedHash(raw: String): String? {
        val firstToken = raw.trim().split(Regex("\\s+")).firstOrNull()?.lowercase(Locale.ROOT)
            ?: return null
        return if (firstToken.length == 64 && firstToken.all { it in '0'..'9' || it in 'a'..'f' }) {
            firstToken
        } else {
            null
        }
    }

    private fun ByteArray.toHexStringLower(): String {
        val chars = "0123456789abcdef"
        val out = StringBuilder(size * 2)
        for (b in this) {
            val v = b.toInt() and 0xFF
            out.append(chars[v ushr 4])
            out.append(chars[v and 0x0F])
        }
        return out.toString()
    }
}
