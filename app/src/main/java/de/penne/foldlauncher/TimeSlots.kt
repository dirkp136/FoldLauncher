package de.penne.foldlauncher

import java.time.LocalTime

/** Parts of the day for context favorites. Boundaries: 5, 11, 17 and 23 o'clock. */
enum class TimeSlot(val title: String, val adverb: String) {
    MORNING("Morgen", "morgens"),
    DAY("Tag", "tagsüber"),
    EVENING("Abend", "abends"),
    NIGHT("Nacht", "nachts");

    companion object {
        fun of(time: LocalTime): TimeSlot = when (time.hour) {
            in 5..10 -> MORNING
            in 11..16 -> DAY
            in 17..22 -> EVENING
            else -> NIGHT
        }
    }
}

/**
 * Favorites per part of the day. A slot nobody edited yet shows the general list; the first change to a
 * slot starts from a copy of the general list, so nothing disappears when switching the feature on.
 */
object ContextFavorites {
    fun shown(general: List<String>, bySlot: Map<TimeSlot, List<String>>, slot: TimeSlot, enabled: Boolean): List<String> =
        if (!enabled) general else bySlot[slot] ?: general

    fun toggle(general: List<String>, bySlot: Map<TimeSlot, List<String>>, slot: TimeSlot, key: String, max: Int): Map<TimeSlot, List<String>> =
        bySlot + (slot to Lists.toggle(bySlot[slot] ?: general, key, max))
}
