package com.example

import com.example.io.DocumentIoHelper
import com.example.security.AssetIntegrityChecker
import com.example.security.IntegrityResult
import com.example.security.SecureSnapshotStore
import com.example.security.SnapshotCipher
import com.example.security.SnapshotErrorCode
import com.example.security.SnapshotMetadata
import com.example.security.SnapshotResult
import com.example.security.SnapshotStorageBackend
import com.example.security.WebViewOriginPolicy
import com.example.ui.model.BmSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class BmSecurityAndStorageTest {

    private class InMemoryAesGcmCipher : SnapshotCipher {
        private val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

        override fun encrypt(plaintext: ByteArray): ByteArray {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plaintext)
            return ByteBuffer.allocate(1 + iv.size + encrypted.size)
                .put(iv.size.toByte())
                .put(iv)
                .put(encrypted)
                .array()
        }

        override fun decrypt(envelope: ByteArray): ByteArray {
            val buffer = ByteBuffer.wrap(envelope)
            val ivLen = buffer.get().toInt() and 0xFF
            val iv = ByteArray(ivLen)
            buffer.get(iv)
            val encrypted = ByteArray(buffer.remaining())
            buffer.get(encrypted)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            return cipher.doFinal(encrypted)
        }
    }

    private class InMemoryBackend : SnapshotStorageBackend {
        var bytes: ByteArray? = null
        var meta: SnapshotMetadata? = null

        override fun writeAtomically(data: ByteArray, metadata: SnapshotMetadata): SnapshotResult<Unit> {
            bytes = data.copyOf()
            meta = metadata
            return SnapshotResult.Success(Unit)
        }

        override fun readAll(): ByteArray? = bytes?.copyOf()
        override fun readMetadata(): SnapshotMetadata? = meta
        override fun delete(): Boolean {
            bytes = null
            meta = null
            return true
        }
    }

    @Test
    fun `origin policy strictly allows only local engine URL and blocks external domains`() {
        assertTrue(WebViewOriginPolicy.isAllowedEngineUrl("https://appassets.androidplatform.net/assets/www/index.html"))
        assertTrue(WebViewOriginPolicy.shouldInjectBridge("https://appassets.androidplatform.net/assets/www/index.html"))
        assertFalse(WebViewOriginPolicy.shouldBlockNavigation("https://appassets.androidplatform.net/assets/www/index.html"))
        assertEquals(
            "www/index.html",
            WebViewOriginPolicy.resolveAssetPath("https://appassets.androidplatform.net/assets/www/index.html")
        )

        val blockedUrls = listOf(
            "https://evil.example.com/assets/www/index.html",
            "http://appassets.androidplatform.net/assets/www/index.html",
            "https://appassets.androidplatform.net/assets/www/../../secret.txt",
            "https://appassets.androidplatform.net/assets/other/file.html",
            "https://cdnjs.cloudflare.com/ajax/libs/Chart.js/4.4.1/chart.umd.min.js",
            "javascript:alert(1)",
            "file:///android_asset/www/index.html",
            "https://user@appassets.androidplatform.net/assets/www/index.html"
        )
        for (url in blockedUrls) {
            assertTrue("Expected navigation blocked for $url", WebViewOriginPolicy.shouldBlockNavigation(url))
            assertFalse("Expected bridge blocked for $url", WebViewOriginPolicy.shouldInjectBridge(url))
            assertNull("Expected asset resolution rejected for $url", WebViewOriginPolicy.resolveAssetPath(url))
        }

        assertTrue(
            WebViewOriginPolicy.isAllowedSubresourceUrl(
                "https://cdnjs.cloudflare.com/ajax/libs/xlsx/0.18.5/xlsx.full.min.js"
            )
        )
        assertFalse(WebViewOriginPolicy.isAllowedSubresourceUrl("https://tracker.example.com/x.js"))
    }

    @Test
    fun `asset integrity checker detects matching and tampered hashes`() {
        val original = "BM Financial Intelligence Engine".toByteArray(Charsets.UTF_8)
        val expectedHash = AssetIntegrityChecker.sha256Hex(original)

        val okResult = AssetIntegrityChecker.verify(original, expectedHash)
        assertTrue(okResult is IntegrityResult.Verified)

        val tampered = "BM Financial Intelligence Engin!".toByteArray(Charsets.UTF_8)
        val failResult = AssetIntegrityChecker.verify(tampered, expectedHash)
        assertTrue(failResult is IntegrityResult.Failed)
    }

    @Test
    fun `secure snapshot store encrypts round trip and enforces 2M char limit explicitly`() {
        val store = SecureSnapshotStore(
            cipher = InMemoryAesGcmCipher(),
            backend = InMemoryBackend(),
            clockMs = { 1766340000000L }
        )

        val sample = "{\"company\":\"BM\",\"revenue\":186000000}"
        val saveOk = store.saveSnapshot(sample)
        assertTrue(saveOk is SnapshotResult.Success)
        val loaded = store.loadSnapshot()
        assertTrue(loaded is SnapshotResult.Success)
        assertEquals(sample, (loaded as SnapshotResult.Success).value)
        assertNotNull(store.getMetadata())

        val emptyRes = store.saveSnapshot("")
        assertTrue(emptyRes is SnapshotResult.Error)
        assertEquals(SnapshotErrorCode.EMPTY_PAYLOAD, (emptyRes as SnapshotResult.Error).code)

        val oversized = "a".repeat(SecureSnapshotStore.MAX_SNAPSHOT_CHARS + 1)
        val oversizedRes = store.saveSnapshot(oversized)
        assertTrue(oversizedRes is SnapshotResult.Error)
        assertEquals(SnapshotErrorCode.PAYLOAD_TOO_LARGE, (oversizedRes as SnapshotResult.Error).code)
    }

    @Test
    fun `secure snapshot store returns explicit error when ciphertext is tampered`() {
        val backend = InMemoryBackend()
        val store = SecureSnapshotStore(cipher = InMemoryAesGcmCipher(), backend = backend)
        assertTrue(store.saveSnapshot("{\"ok\":true}") is SnapshotResult.Success)

        val corrupted = backend.bytes!!.copyOf()
        corrupted[corrupted.lastIndex] = (corrupted[corrupted.lastIndex].toInt() xor 0xFF).toByte()
        backend.bytes = corrupted

        val loadRes = store.loadSnapshot()
        assertTrue(loadRes is SnapshotResult.Error)
        assertEquals(SnapshotErrorCode.CRYPTO_FAILURE, (loadRes as SnapshotResult.Error).code)
    }

    @Test
    fun `document io helper accepts only xlsx xls and xlsm extensions`() {
        assertTrue(DocumentIoHelper.isAllowedExcelFileName("trial_balance.xlsx"))
        assertTrue(DocumentIoHelper.isAllowedExcelFileName("report.XLS"))
        assertTrue(DocumentIoHelper.isAllowedExcelFileName("macro_workbook.xlsm"))
        assertFalse(DocumentIoHelper.isAllowedExcelFileName("malware.exe"))
        assertFalse(DocumentIoHelper.isAllowedExcelFileName("notes.csv"))
        assertFalse(DocumentIoHelper.isAllowedExcelFileName("index.html"))
        assertFalse(DocumentIoHelper.isAllowedExcelFileName(""))
    }

    @Test
    fun `navigation sections include all six required modules`() {
        assertEquals(6, BmSection.entries.size)
        val ids = BmSection.entries.map { it.id }.toSet()
        assertTrue(ids.containsAll(setOf("statements", "trial_balance", "ratios", "debts", "budgets", "reports")))
    }
}
