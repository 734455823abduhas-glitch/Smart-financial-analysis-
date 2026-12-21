package com.example.webview

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.ConsoleMessage
import android.webkit.JsResult
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.security.WebViewOriginPolicy
import java.io.ByteArrayInputStream
import java.util.Locale

data class WebViewCallbacks(
    val onPageReady: () -> Unit,
    val onExternalUrlBlocked: (String) -> Unit,
    val onRequestExcelPicker: (ValueCallback<Array<Uri>>) -> Unit,
    val onEngineError: (String) -> Unit,
    val onJsConfirm: (message: String, onDecision: (Boolean) -> Unit) -> Unit
)

/**
 * Configures and owns the isolated WebView running the unmodified `assets/www/index.html` engine.
 */
class BmEngineWebViewController(
    private val context: Context,
    private val bridgeListener: BmBridgeListener,
    private val callbacks: WebViewCallbacks
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var webView: WebView? = null
    @Volatile
    private var currentTrustedUrl: String? = null
    private var bridgeScriptCache: String? = null

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(): WebView {
        webView?.let { return it }

        val wv = WebView(context).apply {
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                @Suppress("DEPRECATION")
                allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                allowUniversalAccessFromFileURLs = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                setSupportMultipleWindows(false)
                javaScriptCanOpenWindowsAutomatically = false
                builtInZoomControls = false
                displayZoomControls = false
                useWideViewPort = true
                loadWithOverviewMode = true
                textZoom = 100
                cacheMode = WebSettings.LOAD_DEFAULT
            }

            // Bridge is registered for the local engine and gated by WebViewOriginPolicy inside every method.
            addJavascriptInterface(
                BmJsBridge(
                    currentUrlProvider = { currentTrustedUrl },
                    listener = bridgeListener
                ),
                BRIDGE_NAME
            )

            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val url = request?.url?.toString() ?: return blockedResponse()
                    // Serve local packaged assets strictly from assets/www/.
                    val assetPath = WebViewOriginPolicy.resolveAssetPath(url)
                    if (assetPath != null) {
                        return serveLocalAsset(assetPath)
                    }
                    // Allow read-only CDN subresources declared verbatim in index.html (Chart.js, xlsx, jsPDF, html2canvas, Google Fonts).
                    if (request.isForMainFrame) {
                        return blockedResponse()
                    }
                    if (WebViewOriginPolicy.isAllowedSubresourceUrl(url)) {
                        return null
                    }
                    return blockedResponse()
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val url = request?.url?.toString()
                    return if (WebViewOriginPolicy.shouldBlockNavigation(url)) {
                        mainHandler.post {
                            callbacks.onExternalUrlBlocked(url.orEmpty())
                        }
                        true
                    } else {
                        false
                    }
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    currentTrustedUrl = if (WebViewOriginPolicy.shouldInjectBridge(url)) url else null
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (view == null || !WebViewOriginPolicy.shouldInjectBridge(url)) {
                        currentTrustedUrl = null
                        return
                    }
                    currentTrustedUrl = url
                    injectBridgeScript(view)
                    mainHandler.post {
                        callbacks.onPageReady()
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    super.onReceivedError(view, request, error)
                    if (request?.isForMainFrame == true) {
                        val desc = error?.description?.toString().orEmpty()
                        mainHandler.post {
                            callbacks.onEngineError("خطأ في تحميل المحرك المالي: $desc")
                        }
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    if (filePathCallback == null) return false
                    if (!WebViewOriginPolicy.shouldInjectBridge(currentTrustedUrl)) {
                        filePathCallback.onReceiveValue(null)
                        return false
                    }
                    mainHandler.post {
                        callbacks.onRequestExcelPicker(filePathCallback)
                    }
                    return true
                }

                override fun onJsConfirm(
                    view: WebView?,
                    url: String?,
                    message: String?,
                    result: JsResult?
                ): Boolean {
                    if (result == null) return false
                    if (!WebViewOriginPolicy.shouldInjectBridge(url)) {
                        result.cancel()
                        return true
                    }
                    callbacks.onJsConfirm(message.orEmpty()) { confirmed ->
                        if (confirmed) result.confirm() else result.cancel()
                    }
                    return true
                }

                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    return true
                }
            }
        }

        webView = wv
        wv.loadUrl(WebViewOriginPolicy.ENGINE_ENTRY_URL)
        return wv
    }

    fun getWebView(): WebView? = webView

    fun reloadEngine() {
        webView?.let { wv ->
            currentTrustedUrl = null
            wv.loadUrl(WebViewOriginPolicy.ENGINE_ENTRY_URL)
        }
    }

    fun openPage(pageId: String, compareMode: String? = null) {
        val safePage = pageId.replace(Regex("[^a-zA-Z0-9_]"), "")
        val compareArg = if (compareMode != null) {
            "'${compareMode.replace(Regex("[^a-zA-Z0-9_]"), "")}'"
        } else {
            "null"
        }
        evaluateTrusted("window.BMHost && window.BMHost.openPage('$safePage', $compareArg);")
    }

    fun setCompany(companyId: String) {
        val safeId = jsQuote(companyId)
        evaluateTrusted("window.BMHost && window.BMHost.setCompany($safeId);")
    }

    fun setPeriod(periodType: String, periodValue: Int) {
        val safeType = jsQuote(periodType)
        evaluateTrusted("window.BMHost && window.BMHost.setPeriod($safeType, $periodValue);")
    }

    fun setCompare(compareMode: String) {
        val safeMode = jsQuote(compareMode)
        evaluateTrusted("window.BMHost && window.BMHost.setCompare($safeMode);")
    }

    fun setCurrency(currencyCode: String) {
        val safeCurrency = jsQuote(currencyCode)
        evaluateTrusted("window.BMHost && window.BMHost.setCurrency($safeCurrency);")
    }

    fun exportExcel() {
        evaluateTrusted("window.BMHost && window.BMHost.exportExcel();")
    }

    fun downloadTemplate() {
        evaluateTrusted("window.BMHost && window.BMHost.downloadTemplate();")
    }

    fun exportCurrentPdf() {
        evaluateTrusted("window.BMHost && window.BMHost.exportCurrentPdf();")
    }

    fun captureSnapshot() {
        evaluateTrusted("window.BMHost && window.BMHost.captureSnapshot();")
    }

    fun restoreSnapshot(jsonPayload: String) {
        val quoted = jsQuote(jsonPayload)
        evaluateTrusted("window.BMHost && window.BMHost.restoreSnapshot($quoted);")
    }

    fun destroy() {
        webView?.let { wv ->
            currentTrustedUrl = null
            wv.removeJavascriptInterface(BRIDGE_NAME)
            wv.stopLoading()
            wv.destroy()
        }
        webView = null
    }

    private fun evaluateTrusted(script: String) {
        val wv = webView ?: return
        if (!WebViewOriginPolicy.shouldInjectBridge(currentTrustedUrl)) return
        mainHandler.post {
            if (WebViewOriginPolicy.shouldInjectBridge(currentTrustedUrl)) {
                wv.evaluateJavascript(script, null)
            }
        }
    }

    private fun injectBridgeScript(view: WebView) {
        val script = bridgeScriptCache ?: try {
            context.assets.open(BRIDGE_SCRIPT_ASSET_PATH).use {
                it.bufferedReader(Charsets.UTF_8).readText()
            }.also { bridgeScriptCache = it }
        } catch (e: Exception) {
            mainHandler.post {
                callbacks.onEngineError("تعذر تحميل سكربت التكامل المحلي: ${e.message ?: "خطأ غير معروف"}")
            }
            return
        }
        view.evaluateJavascript(script, null)
    }

    private fun serveLocalAsset(assetPath: String): WebResourceResponse {
        return try {
            val stream = context.assets.open(assetPath)
            val mime = guessMimeType(assetPath)
            WebResourceResponse(mime, "UTF-8", 200, "OK", emptyMap(), stream)
        } catch (_: Exception) {
            blockedResponse(404, "Not Found")
        }
    }

    private fun blockedResponse(status: Int = 403, reason: String = "Blocked by origin policy"): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "UTF-8",
            status,
            reason,
            emptyMap(),
            ByteArrayInputStream(ByteArray(0))
        )
    }

    private fun guessMimeType(path: String): String {
        return when (path.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "html" -> "text/html"
            "js" -> "application/javascript"
            "css" -> "text/css"
            "json" -> "application/json"
            "svg" -> "image/svg+xml"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "woff2" -> "font/woff2"
            "ttf" -> "font/ttf"
            else -> "application/octet-stream"
        }
    }

    private fun jsQuote(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\u2028' -> sb.append("\\u2028")
                '\u2029' -> sb.append("\\u2029")
                else -> sb.append(ch)
            }
        }
        sb.append('"')
        return sb.toString()
    }

    companion object {
        const val BRIDGE_NAME = "BMAndroid"
        const val BRIDGE_SCRIPT_ASSET_PATH = "www/bm_android_bridge.js"
    }
}
