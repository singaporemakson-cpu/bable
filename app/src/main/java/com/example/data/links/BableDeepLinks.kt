package com.example.data.links

import android.net.Uri

/**
 * Target destination decoded from a shareable Bable link (`https://bable.app/@username`,
 * `https://bable.app/p/{postId}`, or `bable://...`).
 */
sealed interface BableDeepLinkTarget {
    data class Profile(val username: String) : BableDeepLinkTarget
    data class Post(val postId: String) : BableDeepLinkTarget
}

/**
 * Canonical Instagram-style shareable URL generator & parser shared between
 * the Bable Android app and the Bable Web companion app.
 */
object BableDeepLinks {
    const val WEB_ORIGIN = "https://bable.app"
    const val CUSTOM_SCHEME = "bable"

    /** Shareable profile link, e.g. `https://bable.app/@sora`. */
    fun profileUrl(username: String): String {
        val clean = username.trim().removePrefix("@").lowercase()
        return "$WEB_ORIGIN/@$clean"
    }

    /** Shareable post link, e.g. `https://bable.app/p/abc123xyz`. */
    fun postUrl(postId: String): String {
        val clean = postId.trim()
        return "$WEB_ORIGIN/p/$clean"
    }

    /** Direct Android app deep-link URI for a profile. */
    fun profileAppUri(username: String): String {
        val clean = username.trim().removePrefix("@").lowercase()
        return "$CUSTOM_SCHEME://u/$clean"
    }

    /** Direct Android app deep-link URI for a post. */
    fun postAppUri(postId: String): String {
        val clean = postId.trim()
        return "$CUSTOM_SCHEME://p/$clean"
    }

    /** Parses an incoming Android Intent Uri into a [BableDeepLinkTarget]. */
    fun parse(uri: Uri?): BableDeepLinkTarget? {
        if (uri == null) return null
        return parseUrl(uri.toString())
    }

    /**
     * Pure-Kotlin URL parser (also unit-testable without Android Uri mocking).
     * Supports:
     * - `https://bable.app/@username`
     * - `https://bable.app/u/username`
     * - `https://bable.app/p/{postId}`
     * - `https://bable.app/#/@username` or `https://bable.app/#/p/{postId}`
     * - `https://bable.app/?u=username` or `https://bable.app/?p={postId}`
     * - `bable://u/username`, `bable://@username`, `bable://p/{postId}`
     */
    fun parseUrl(rawUrl: String?): BableDeepLinkTarget? {
        val raw = rawUrl?.trim().orEmpty()
        if (raw.isEmpty()) return null

        // Custom scheme: bable://u/username or bable://p/postId or bable://@username
        if (raw.startsWith("$CUSTOM_SCHEME://", ignoreCase = true)) {
            val rest = raw.substring("$CUSTOM_SCHEME://".length)
                .substringBefore('?')
                .substringBefore('#')
                .trim('/')
            val parts = rest.split('/').filter { it.isNotBlank() }
            if (parts.isEmpty()) return null
            val first = parts[0]
            if (first.startsWith("@") && first.length > 1) {
                return BableDeepLinkTarget.Profile(first.removePrefix("@").lowercase())
            }
            if ((first.equals("u", true) || first.equals("user", true)) && parts.size >= 2) {
                return BableDeepLinkTarget.Profile(parts[1].removePrefix("@").lowercase())
            }
            if ((first.equals("p", true) || first.equals("post", true)) && parts.size >= 2) {
                return BableDeepLinkTarget.Post(parts[1])
            }
            return null
        }

        // Standard HTTPS / HTTP links (including web hash routes & query fallbacks)
        if (!raw.startsWith("https://", ignoreCase = true) && !raw.startsWith("http://", ignoreCase = true)) {
            return null
        }

        val withoutScheme = raw.substringAfter("://")
        val afterHost = withoutScheme.substringAfter('/', missingDelimiterValue = "")

        // Check hash route first: #/@username or #/p/postId
        val hashPart = afterHost.substringAfter('#', missingDelimiterValue = "").trim('/')
        if (hashPart.isNotEmpty()) {
            parsePathSegments(hashPart.substringBefore('?'))?.let { return it }
        }

        // Check query parameters: ?u=username or ?p=postId
        val queryPart = afterHost.substringBefore('#').substringAfter('?', missingDelimiterValue = "")
        if (queryPart.isNotEmpty()) {
            val params = queryPart.split('&').mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) null else pair.substring(0, idx) to pair.substring(idx + 1)
            }.toMap()
            params["p"]?.takeIf { it.isNotBlank() }?.let { return BableDeepLinkTarget.Post(it) }
            params["post"]?.takeIf { it.isNotBlank() }?.let { return BableDeepLinkTarget.Post(it) }
            params["u"]?.takeIf { it.isNotBlank() }?.let {
                return BableDeepLinkTarget.Profile(it.removePrefix("@").lowercase())
            }
        }

        // Check clean path: /@username, /u/username, /p/{postId}
        val cleanPath = afterHost.substringBefore('#').substringBefore('?').trim('/')
        return parsePathSegments(cleanPath)
    }

    private fun parsePathSegments(path: String): BableDeepLinkTarget? {
        val parts = path.split('/').filter { it.isNotBlank() }
        if (parts.isEmpty()) return null
        val first = parts[0]
        if (first.startsWith("@") && first.length > 1) {
            return BableDeepLinkTarget.Profile(first.removePrefix("@").lowercase())
        }
        if ((first.equals("u", true) || first.equals("user", true)) && parts.size >= 2) {
            return BableDeepLinkTarget.Profile(parts[1].removePrefix("@").lowercase())
        }
        if ((first.equals("p", true) || first.equals("post", true)) && parts.size >= 2) {
            return BableDeepLinkTarget.Post(parts[1])
        }
        return null
    }
}
