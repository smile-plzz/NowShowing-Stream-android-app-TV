package com.nowshowing.tv.privacy

import java.util.Locale

/**
 * Single source of truth for confirmed hostile redirect and verified QR-CAPTCHA/push
 * delivery hosts, shared by [ContentBlockEngine] and [com.nowshowing.tv.ui.player.WebEmbedPolicy].
 *
 * Generic push services and broader ad networks belong in downloadable filter lists
 * so user shield preferences continue to govern them.
 */
internal object HardBlockedHosts {
    val DOMAINS: Set<String> = setOf(
        // Confirmed hostile redirect / QR-CAPTCHA landing hosts
        "unswung.gurlleviter.cyou",
        "gurlleviter.cyou",
        // Verified Monetag and in-page push delivery networks
        "monetag.com",
        "inpageads.com",
        "ad-stir.com"
    )

    fun matches(host: String?): Boolean {
        val normalized = host?.trim()?.trimEnd('.')?.lowercase(Locale.ROOT) ?: return false
        if (normalized.isEmpty()) return false
        return DOMAINS.any { normalized == it || normalized.endsWith(".$it") }
    }
}
