package com.nowshowing.tv.ui.player

import com.nowshowing.tv.privacy.HardBlockedHosts
import java.net.URI

/**
 * Navigation policy for provider WebViews.
 *
 * The provider may need cross-origin HTTPS subframes for its actual player, but
 * known hostile/ad-redirect hosts must never become a main frame or resource.
 */
internal object WebEmbedPolicy {
    fun isBlockedHost(host: String?): Boolean = HardBlockedHosts.matches(host)

    fun allowNavigation(root: String, target: String, mainFrame: Boolean, isolate: Boolean): Boolean =
        try {
            val origin = URI(root)
            val uri = URI(target)
            uri.scheme.equals("https", true) &&
                !uri.host.isNullOrBlank() &&
                uri.userInfo == null &&
                !isBlockedHost(uri.host) &&
                (!mainFrame || !isolate || uri.host.equals(origin.host, true))
        } catch (_: Exception) {
            false
        }
}
