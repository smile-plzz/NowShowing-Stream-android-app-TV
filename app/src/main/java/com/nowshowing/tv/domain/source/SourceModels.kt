package com.nowshowing.tv.domain.source

/**
 * Web player provider definition rendered inside the sandboxed [com.nowshowing.tv.ui.player.WebEmbedScreen].
 */
data class VideoSource(
    val id: String = "",
    val name: String,
    val url: String? = null,
    val tvUrl: String? = null,
    val description: String = ""
)
