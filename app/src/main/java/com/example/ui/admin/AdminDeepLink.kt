package com.example.ui.admin

import android.content.Intent
import android.net.Uri

/**
 * Strict parser for the unlinked private admin deep link:
 * `bdtrading://secure-admin-panel`
 */
object AdminDeepLink {
    const val SCHEME = "bdtrading"
    const val HOST = "secure-admin-panel"
    const val URI_STRING = "$SCHEME://$HOST"

    fun isAdminDeepLink(intent: Intent?): Boolean {
        if (intent == null || intent.action != Intent.ACTION_VIEW) return false
        return isAdminUri(intent.data)
    }

    fun isAdminUri(uri: Uri?): Boolean {
        if (uri == null) return false
        val schemeMatches = uri.scheme?.equals(SCHEME, ignoreCase = true) == true
        val hostMatches = uri.host?.equals(HOST, ignoreCase = true) == true
        val path = uri.path
        val pathMatches = path.isNullOrEmpty() || path == "/"
        return schemeMatches && hostMatches && pathMatches
    }
}
