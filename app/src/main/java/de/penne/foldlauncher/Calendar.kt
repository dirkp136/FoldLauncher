package de.penne.foldlauncher

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class NextEvent(val eventId: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean)

/** Next appointment from all visible calendars (READ_CALENDAR), for the info line. */
object Calendar {
    fun allowed(context: Context) =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** The next event that has not ended yet, within the next two days; timed events before all-day ones of the same day. */
    fun next(context: Context, now: Long = System.currentTimeMillis()): NextEvent? {
        if (!allowed(context)) return null
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, now - 24 * 3600_000L)
            ContentUris.appendId(it, now + 2 * 24 * 3600_000L)
        }.build()
        val cols = arrayOf(
            CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY,
        )
        val events = runCatching {
            context.contentResolver.query(uri, cols, "${CalendarContract.Instances.VISIBLE} = 1", null, null)?.use { c ->
                buildList {
                    while (c.moveToNext()) add(NextEvent(c.getLong(0), c.getString(1) ?: "(ohne Titel)", c.getLong(2), c.getLong(3), c.getInt(4) == 1))
                }
            }
        }.getOrNull().orEmpty()
        return pick(events, now)
    }

    /** Pure selection logic, see [next]. All-day events are stored in UTC and only count on their own day. */
    fun pick(events: List<NextEvent>, now: Long, zone: ZoneId = ZoneId.systemDefault()): NextEvent? {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        fun dayOf(e: NextEvent): LocalDate =
            if (e.allDay) Instant.ofEpochMilli(e.begin).atZone(ZoneId.of("UTC")).toLocalDate()
            else Instant.ofEpochMilli(e.begin).atZone(zone).toLocalDate()
        return events
            .filter { if (it.allDay) dayOf(it) >= today else it.end > now }
            .sortedWith(compareBy<NextEvent> { dayOf(it) }.thenBy { if (it.allDay) 1 else 0 }.thenBy { it.begin })
            .firstOrNull()
    }

    fun describe(e: NextEvent, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val start = if (e.allDay) Instant.ofEpochMilli(e.begin).atZone(ZoneId.of("UTC")) else Instant.ofEpochMilli(e.begin).atZone(zone)
        val day = when (start.toLocalDate()) {
            today -> if (e.allDay) "Heute" else ""
            today.plusDays(1) -> "Morgen"
            else -> start.format(DateTimeFormatter.ofPattern("EEEE", Locale.GERMAN))
        }
        val time = when {
            e.allDay -> ""
            e.begin <= now -> "jetzt"
            else -> start.format(DateTimeFormatter.ofPattern("HH:mm"))
        }
        return listOf(day, time).filter { it.isNotEmpty() }.joinToString(" ") + " · " + e.title
    }

    fun open(context: Context, e: NextEvent) {
        val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.eventId)
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, uri)
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin)
                    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
