package de.penne.foldlauncher

import android.content.ComponentName
import android.os.UserHandle
import java.text.Collator
import java.util.Locale

/** One launchable activity; [key] is stable across restarts and identifies the app in settings. */
data class AppEntry(
    val key: String,
    val label: String,
    val component: ComponentName,
    val user: UserHandle?,
    /** ApplicationInfo.category as set by the developer, -1 if none. */
    val systemCategory: Int = -1,
    val isSystem: Boolean = false,
    /** App of Android's private space; listed in its own section, not in the letter index. */
    val isPrivate: Boolean = false,
) {
    /** Key for notifications, which only know package and user. */
    val noticeKey get() = NotificationStore.appKey(component.packageName, user?.hashCode() ?: 0)
}

/** Letter index of the list: A..Z, then # for digits and everything else (as in the phone book). */
object Index {
    val letters: List<Char> = ('A'..'Z').toList() + '#'

    private val collator: Collator = Collator.getInstance(Locale.GERMAN).apply { strength = Collator.PRIMARY }

    /** DIN 5007: umlauts sort under their base letter, ß under S. */
    fun letterOf(label: String): Char {
        val c = label.trimStart().firstOrNull()?.uppercaseChar() ?: return '#'
        val base = when (c) {
            'Ä' -> 'A'; 'Ö' -> 'O'; 'Ü' -> 'U'; 'ß' -> 'S'
            else -> java.text.Normalizer.normalize(c.toString(), java.text.Normalizer.Form.NFD).first().uppercaseChar()
        }
        return if (base in 'A'..'Z') base else '#'
    }

    /** Letters first in German order, the # group at the end. */
    fun sort(apps: List<AppEntry>, labelOf: (AppEntry) -> String = { it.label }): List<AppEntry> =
        apps.sortedWith(
            compareBy<AppEntry> { if (letterOf(labelOf(it)) == '#') 1 else 0 }
                .thenComparator { a, b -> collator.compare(labelOf(a), labelOf(b)) }
        )

    /** Position of the first app per letter in a sorted list. */
    fun firstPositions(sorted: List<String>): Map<Char, Int> {
        val map = LinkedHashMap<Char, Int>()
        sorted.forEachIndexed { i, label -> map.putIfAbsent(letterOf(label), i) }
        return map
    }

    /** Target for a touched letter: the letter itself or, if it has no apps, the next one that has. */
    fun resolve(letter: Char, present: Set<Char>): Char? {
        val from = letters.indexOf(letter).coerceAtLeast(0)
        return letters.drop(from).firstOrNull { it in present } ?: letters.take(from).lastOrNull { it in present }
    }
}
