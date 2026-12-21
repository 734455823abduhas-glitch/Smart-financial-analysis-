package com.example.webview

import android.util.Base64
import android.webkit.JavascriptInterface
import com.example.security.WebViewOriginPolicy

interface BmBridgeListener {
    fun onStateChangedJson(json: String)
    fun onExportFile(fileName: String, mimeType: String, bytes: ByteArray)
    fun onRequestPrint(jobName: String)
    fun onSaveSnapshot(jsonPayload: String)
    fun onInfo(message: String)
    fun onError(message: String)
}

/**
 * Restricted JavaScript bridge exposed as `BMAndroid`.
 * Every call checks [currentUrlProvider] against [WebViewOriginPolicy.shouldInjectBridge]
 * so untrusted origins can never invoke native file, snapshot, or print handlers.
 */
class BmJsBridge(
    private val currentUrlProvider: () -> String?,
    private val listener: BmBridgeListener
) {
    private fun isTrustedCaller(): Boolean {
        val url = currentUrlProvider()
        return WebViewOriginPolicy.shouldInjectBridge(url)
    }

    @JavascriptInterface
    fun onStateChanged(json: String) {
        if (!isTrustedCaller()) return
        listener.onStateChangedJson(json)
    }

    @JavascriptInterface
    fun onExportFile(fileName: String, mimeType: String, base64Data: String) {
        if (!isTrustedCaller()) return
        try {
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            listener.onExportFile(fileName, mimeType, bytes)
        } catch (e: Exception) {
            listener.onError("فشل فك ترميز الملف المصدَّر: ${e.message ?: "خطأ غير معروف"}")
        }
    }

    @JavascriptInterface
    fun requestPrint(jobName: String) {
        if (!isTrustedCaller()) return
        listener.onRequestPrint(jobName)
    }

    @JavascriptInterface
    fun saveSnapshot(jsonPayload: String) {
        if (!isTrustedCaller()) return
        listener.onSaveSnapshot(jsonPayload)
    }

    @JavascriptInterface
    fun onInfo(message: String) {
        if (!isTrustedCaller()) return
        listener.onInfo(message)
    }

    @JavascriptInterface
    fun onError(message: String) {
        if (!isTrustedCaller()) return
        listener.onError(message)
    }
}
