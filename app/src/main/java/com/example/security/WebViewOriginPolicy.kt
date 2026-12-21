package com.example.security

import java.net.URI
import java.util.Locale

/**
 * Strict origin and navigation policy for the embedded BM Financial Intelligence engine.
 * Ensures the WebView can only load local packaged assets and never navigates externally,
 * and gates JavaScript bridge injection strictly to the approved local origin.
 */
object WebViewOriginPolicy {
    const val ALLOWED_SCHEME = "https"
    const val ALLOWED_HOST = "appassets.androidplatform.net"
    const val ALLOWED_ORIGIN = "$ALLOWED_SCHEME://$ALLOWED_HOST"
    const val ALLOWED_ASSET_PREFIX = "/assets/www/"
    const val ENGINE_ENTRY_URL = "${ALLOWED_ORIGIN}${ALLOWED_ASSET_PREFIX}index.html"

    /**
     * External hosts strictly allowed for read-only subresource requests (CDN scripts/fonts)
     * referenced verbatim by the unmodified index.html. Never allowed for top-level navigation
     * or JavaScript bridge injection.
     */
    val ALLOWED_CDN_HOSTS: Set<String> = setOf(
        "cdnjs.cloudflare.com",
        "fonts.googleapis.com",
        "fonts.gstatic.com"
    )

    fun isAllowedOrigin(rawUrl: String?): Boolean {
        val uri = parseSafeUri(rawUrl) ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        val port = uri.port
        if (scheme != ALLOWED_SCHEME) return false
        if (host != ALLOWED_HOST) return false
        if (port != -1 && port != 443) return false
        if (!uri.userInfo.isNullOrEmpty()) return false
        return true
    }

    fun isAllowedEngineUrl(rawUrl: String?): Boolean {
        if (!isAllowedOrigin(rawUrl)) return false
        val uri = parseSafeUri(rawUrl) ?: return false
        val path = uri.rawPath ?: return false
        if (path.contains("..") || path.contains("\\") || path.contains("%00", ignoreCase = true)) {
            return false
        }
        return path.startsWith(ALLOWED_ASSET_PREFIX)
    }

    fun isAllowedSubresourceUrl(rawUrl: String?): Boolean {
        if (isAllowedEngineUrl(rawUrl)) return true
        val uri = parseSafeUri(rawUrl) ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        val port = uri.port
        if (scheme != "https") return false
        if (port != -1 && port != 443) return false
        if (!uri.userInfo.isNullOrEmpty()) return false
        return host in ALLOWED_CDN_HOSTS
    }

    fun shouldBlockNavigation(rawUrl: String?): Boolean {
        return !isAllowedEngineUrl(rawUrl)
    }

    fun shouldInjectBridge(rawUrl: String?): Boolean {
        return isAllowedEngineUrl(rawUrl)
    }

    /**
     * Resolves a request URL to a relative Android asset path strictly beneath `www/`.
     * Returns null if the URL is outside the allowed origin/prefix or attempts path traversal.
     */
    fun resolveAssetPath(rawUrl: String?): String? {
        if (!isAllowedEngineUrl(rawUrl)) return null
        val uri = parseSafeUri(rawUrl) ?: return null
        val decodedPath = uri.path ?: return null
        if (!decodedPath.startsWith(ALLOWED_ASSET_PREFIX)) return null
        if (decodedPath.contains("..") || decodedPath.contains("\\") || decodedPath.indexOf('\u0000') >= 0) {
            return null
        }
        val relative = decodedPath.removePrefix("/assets/")
        if (!relative.startsWith("www/")) return null
        return relative
    }

    private fun parseSafeUri(rawUrl: String?): URI? {
        if (rawUrl.isNullOrBlank()) return null
        val trimmed = rawUrl.trim()
        return try {
            URI(trimmed)
        } catch (_: Exception) {
            null
        }
    }
}
