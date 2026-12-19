package de.penne.foldlauncher

import android.content.Context
import androidx.core.content.edit

/** Everything the user configures, kept in SharedPreferences. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    var favorites: List<String>
        get() = list(FAV)
        set(v) = putList(FAV, v)

    var dock: List<String>
        get() = list(DOCK)
        set(v) = putList(DOCK, v)

    /** Favorites per part of the day; a slot without an entry falls back to [favorites]. */
    var favoritesBySlot: Map<TimeSlot, List<String>>
        get() = TimeSlot.entries.filter { sp.contains(FAV + ":" + it.name) }.associateWith { list(FAV + ":" + it.name) }
        set(v) = sp.edit {
            TimeSlot.entries.forEach { s -> v[s]?.let { putString(FAV + ":" + s.name, it.joinToString(SEP)) } ?: remove(FAV + ":" + s.name) }
        }

    var contextFavorites: Boolean
        get() = sp.getBoolean(CONTEXT_FAV, false)
        set(v) = sp.edit { putBoolean(CONTEXT_FAV, v) }

    var hidden: Set<String>
        get() = sp.getStringSet(HIDDEN, emptySet())!!.toSet()
        set(v) = sp.edit { putStringSet(HIDDEN, v) }

    var dockWhenFolded: Boolean
        get() = sp.getBoolean(DOCK_FOLDED, false)
        set(v) = sp.edit { putBoolean(DOCK_FOLDED, v) }

    /**
     * Everything on the home screen. First start: clock and favorites; widgets from the old widget page
     * (up to 0.4.0) are taken over and placed automatically.
     */
    var canvas: List<CanvasItem>
        get() = if (!sp.contains(CANVAS)) Grid.defaults() + list(WIDGETS).mapNotNull(WidgetSlot::parse).map { CanvasItem(it.id, null, null) }
        else list(CANVAS).mapNotNull(CanvasItem::parse)
        set(v) = putList(CANVAS, v.map(CanvasItem::format))

    fun renames(): Map<String, String> = prefixed(NAME)
    fun rename(key: String, name: String?) = putPrefixed(NAME, key, name?.trim())


    fun swipeActions(): Map<String, SwipeAction> = prefixed(SWIPE).mapNotNull { (k, v) -> SwipeAction.parse(v)?.let { k to it } }.toMap()
    fun setSwipeAction(key: String, action: SwipeAction?) = putPrefixed(SWIPE, key, action?.format())

    private fun list(name: String) = sp.getString(name, "")!!.split(SEP).filter { it.isNotEmpty() }
    private fun putList(name: String, v: List<String>) = sp.edit { putString(name, v.joinToString(SEP)) }

    private fun prefixed(prefix: String): Map<String, String> =
        sp.all.filterKeys { it.startsWith(prefix) }.mapKeys { it.key.removePrefix(prefix) }.mapValues { it.value as String }

    private fun putPrefixed(prefix: String, key: String, value: String?) = sp.edit {
        if (value.isNullOrBlank()) remove(prefix + key) else putString(prefix + key, value)
    }

    companion object {
        const val MAX_FAVORITES = 7
        const val MAX_DOCK = 6
        private const val FAV = "favorites"
        private const val DOCK = "dock"
        private const val HIDDEN = "hidden"
        private const val DOCK_FOLDED = "dockWhenFolded"
        private const val CANVAS = "canvas"
        private const val WIDGETS = "widgets"
        private const val NAME = "name:"
        private const val SWIPE = "swipe:"
        private const val CONTEXT_FAV = "contextFavorites"
        private const val SEP = "\n"
    }
}

/** Widget of the old widget page (up to 0.4.0); only read once to take it over. */
data class WidgetSlot(val id: Int, val heightDp: Int) {
    fun format() = "$id:$heightDp"

    companion object {
        fun parse(s: String): WidgetSlot? {
            val (a, b) = s.split(':').takeIf { it.size == 2 } ?: return null
            return WidgetSlot(a.toIntOrNull() ?: return null, b.toIntOrNull() ?: return null)
        }
    }
}

/** Small list helpers shared by favorites, dock and widgets. */
object Lists {
    /** Moves the element at [from] to [to], both clamped to the list. */
    fun <T> move(list: List<T>, from: Int, to: Int): List<T> {
        if (from !in list.indices) return list
        val m = list.toMutableList()
        val item = m.removeAt(from)
        m.add(to.coerceIn(0, m.size), item)
        return m
    }

    /** Adds [item] at the end if there is room and it is not there yet, removes it otherwise. */
    fun <T> toggle(list: List<T>, item: T, max: Int): List<T> = when {
        item in list -> list - item
        list.size < max -> list + item
        else -> list
    }
}
