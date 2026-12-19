package de.penne.foldlauncher

import android.content.Context
import androidx.core.content.edit

/** Favorites (ordered), hidden apps and custom names, kept in SharedPreferences. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    var favorites: List<String>
        get() = sp.getString(FAV, "")!!.split(SEP).filter { it.isNotEmpty() }
        set(v) = sp.edit { putString(FAV, v.joinToString(SEP)) }

    var hidden: Set<String>
        get() = sp.getStringSet(HIDDEN, emptySet())!!.toSet()
        set(v) = sp.edit { putStringSet(HIDDEN, v) }

    fun renames(): Map<String, String> =
        sp.all.filterKeys { it.startsWith(NAME) }.mapKeys { it.key.removePrefix(NAME) }.mapValues { it.value as String }

    fun rename(key: String, name: String?) = sp.edit {
        if (name.isNullOrBlank()) remove(NAME + key) else putString(NAME + key, name.trim())
    }

    companion object {
        const val MAX_FAVORITES = 7
        private const val FAV = "favorites"
        private const val HIDDEN = "hidden"
        private const val NAME = "name:"
        private const val SEP = "\n"
    }
}
