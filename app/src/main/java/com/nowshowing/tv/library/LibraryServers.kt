package com.nowshowing.tv.library

import android.content.Context
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.URI
import java.util.UUID

/** A Jellyfin or Emby-compatible server the viewer has signed in to. */
data class LibraryServer(val id: String, val name: String, val url: String, val userId: String, val token: String) {
    override fun toString() = "LibraryServer($name)" // Keeps the token out of logs and crash reports.
}

object ServerAddress {
    /** Returns a clean base URL, or null when it is not one the app will connect to. */
    fun normalize(input: String): String? {
        val text = input.trim().trimEnd('/')
        if (text.isEmpty()) return null
        val explicit = text.contains("://")
        val uri = runCatching { URI(if (explicit) text else "http://$text") }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (uri.userInfo != null || uri.query != null || uri.fragment != null) return null
        val local = isLocal(host)
        val scheme = if (explicit) uri.scheme.lowercase() else if (local) "http" else "https"
        // A password must never cross the internet unencrypted.
        if (scheme != "https" && !(scheme == "http" && local)) return null
        val port = when {
            uri.port != -1 -> ":${uri.port}"
            !explicit && local -> ":$DEFAULT_PORT"
            else -> ""
        }
        return "$scheme://$host$port${uri.path.orEmpty()}"
    }

    fun isLocal(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".local")) return true
        val parts = host.split('.').map { it.toIntOrNull() ?: return false }
        if (parts.size != 4 || parts.any { it !in 0..255 }) return false
        return parts[0] == 10 || parts[0] == 127 || (parts[0] == 192 && parts[1] == 168) ||
            (parts[0] == 172 && parts[1] in 16..31)
    }

    private const val DEFAULT_PORT = 8096
}

/** Servers live in their own preferences file, which is excluded from Android backup because it holds tokens. */
class LibraryServerStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    val deviceId: String
        get() = prefs.getString("device_id", null)
            ?: UUID.randomUUID().toString().also { prefs.edit().putString("device_id", it).apply() }

    /** Move on to the next server without asking when one fails. */
    var autoSwitch: Boolean
        get() = prefs.getBoolean("auto_switch", true)
        set(value) { prefs.edit().putBoolean("auto_switch", value).apply() }

    fun servers(): List<LibraryServer> = runCatching {
        JsonParser.parseString(prefs.getString("servers", "[]")).asJsonArray.map { element ->
            val o = element.asJsonObject
            fun text(name: String) = o.get(name).asString
            LibraryServer(text("id"), text("name"), text("url"), text("userId"), text("token"))
        }
    }.getOrDefault(emptyList())

    /** Signing in again to the same server replaces the old entry and keeps its place. */
    fun save(server: LibraryServer) {
        val current = servers()
        write(if (current.any { it.id == server.id }) current.map { if (it.id == server.id) server else it } else current + server)
    }

    fun remove(id: String) = write(servers().filterNot { it.id == id })

    fun moveUp(id: String) {
        val list = servers().toMutableList()
        val from = list.indexOfFirst { it.id == id }
        if (from > 0) { list.add(from - 1, list.removeAt(from)); write(list) }
    }

    private fun write(servers: List<LibraryServer>) {
        val array = JsonArray()
        servers.forEach { server ->
            array.add(JsonObject().apply {
                addProperty("id", server.id); addProperty("name", server.name); addProperty("url", server.url)
                addProperty("userId", server.userId); addProperty("token", server.token)
            })
        }
        prefs.edit().putString("servers", array.toString()).apply()
    }

    companion object { const val FILE = "library_servers" }
}
