package com.nowshowing.tv.ui.home

import android.content.Context
import com.nowshowing.tv.data.repository.MediaRepository

/** Home shelves a user can hide (PRD N-2). Ids are stable; labels are shown in Settings. */
data class HomeShelfOption(val id: String, val label: String)

object HomeShelves {
    const val TRENDING = "trending"
    const val POP_MOVIES = "pop_movies"
    const val POP_TV = "pop_tv"

    fun options(): List<HomeShelfOption> =
        listOf(HomeShelfOption(TRENDING, "Featured picks")) +
            MediaRepository.GENRE_ROWS.take(3).map { HomeShelfOption(it.id, it.label) } +
            listOf(HomeShelfOption(POP_MOVIES, "Curated Movies"), HomeShelfOption(POP_TV, "Curated TV Shows"))

    /** Reconciles a saved order with the current shelves: drops unknown ids, appends new ones. */
    fun orderedIds(saved: List<String>): List<String> {
        val all = options().map { it.id }
        return saved.filter { it in all }.distinct() + all.filter { it !in saved }
    }

    fun visibleOrder(saved: List<String>, hidden: Set<String>): List<String> = orderedIds(saved).filter { it !in hidden }

    /** Moves [id] by [delta] positions (negative = earlier), clamped. */
    fun moved(order: List<String>, id: String, delta: Int): List<String> {
        val list = orderedIds(order).toMutableList()
        val from = list.indexOf(id)
        if (from < 0) return list
        val to = (from + delta).coerceIn(0, list.lastIndex)
        list.add(to, list.removeAt(from))
        return list
    }

    /** Returns [hidden] with [id] flipped. Pure, so it is unit-testable. */
    fun toggled(hidden: Set<String>, id: String): Set<String> = if (id in hidden) hidden - id else hidden + id
}

class HomeShelfPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("home_shelves", Context.MODE_PRIVATE)

    fun hidden(): Set<String> {
        val valid = HomeShelves.options().map { it.id }.toSet()
        return prefs.getStringSet("hidden", emptySet()).orEmpty().filter { it in valid }.toSet()
    }

    fun order(): List<String> = HomeShelves.orderedIds(prefs.getString("order", "").orEmpty().split(',').filter { it.isNotBlank() })

    fun move(id: String, delta: Int): List<String> {
        val next = HomeShelves.moved(order(), id, delta)
        prefs.edit().putString("order", next.joinToString(",")).apply()
        return next
    }

    fun toggle(id: String): Set<String> {
        val next = HomeShelves.toggled(hidden(), id)
        prefs.edit().putStringSet("hidden", next).apply()
        return next
    }
}
