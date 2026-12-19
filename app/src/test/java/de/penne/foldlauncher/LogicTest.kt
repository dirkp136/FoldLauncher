package de.penne.foldlauncher

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class SearchTest {
    @Test fun ranksPrefixBeforeWordStartBeforeSubstring() {
        val names = listOf("Kalender", "Google Kalender", "Tagwerk", "DB Navigator", "Kicker")
        assertEquals(listOf("Kalender", "Google Kalender"), Search.rank(names, "kal") { it })
        assertEquals(listOf("Kicker"), Search.rank(names, "ki") { it })
    }

    @Test fun matchesInitialsUmlautsAndLooseLetters() {
        assertTrue(Search.score("DB Navigator", "dbn") > 0)
        assertTrue(Search.score("Öffi", "offi") > 0)
        assertTrue(Search.score("Straße", "strasse") > 0)
        assertTrue(Search.score("WhatsApp", "wtsp") > 0)
        assertEquals(0, Search.score("WhatsApp", "xyz"))
        assertEquals(0, Search.score("WhatsApp", " "))
    }
}

class CategorizerTest {
    @Test fun overrideWinsThenTableThenSystemThenName() {
        assertEquals(Category.GAMES, Categorizer.of("com.whatsapp", -1, false, Category.GAMES))
        assertEquals(Category.COMMUNICATION, Categorizer.of("com.whatsapp", ApplicationInfo.CATEGORY_SOCIAL, false))
        assertEquals(Category.NEWS, Categorizer.of("com.example.x", ApplicationInfo.CATEGORY_NEWS, false))
        assertEquals(Category.FINANCE, Categorizer.of("de.example.mybank", -1, false))
        assertEquals(Category.TOOLS, Categorizer.of("com.example.unknown", -1, true))
        assertEquals(Category.OTHER, Categorizer.of("com.example.unknown", -1, false))
    }

    @Test fun ownAppsAreOrganisation() {
        assertEquals(Category.PRODUCTIVITY, Categorizer.of("de.penne.kladde", -1, false))
    }
}

class ListsTest {
    @Test fun moveClampsAndKeepsAll() {
        assertEquals(listOf("b", "a", "c"), Lists.move(listOf("a", "b", "c"), 0, 1))
        assertEquals(listOf("b", "c", "a"), Lists.move(listOf("a", "b", "c"), 0, 9))
        assertEquals(listOf("c", "a", "b"), Lists.move(listOf("a", "b", "c"), 2, -3))
        assertEquals(listOf("a"), Lists.move(listOf("a"), 5, 0))
    }

    @Test fun toggleRespectsMaximum() {
        assertEquals(listOf("a", "b"), Lists.toggle(listOf("a"), "b", 2))
        assertEquals(listOf("a", "b"), Lists.toggle(listOf("a", "b"), "c", 2))
        assertEquals(listOf("b"), Lists.toggle(listOf("a", "b"), "a", 2))
    }

    @Test fun widgetSlotRoundTrip() {
        assertEquals(WidgetSlot(12, 160), WidgetSlot.parse(WidgetSlot(12, 160).format()))
        assertNull(WidgetSlot.parse("x:1"))
        assertNull(WidgetSlot.parse("12"))
    }
}

class CalendarTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private fun at(h: Int, m: Int = 0, day: Int = 19) = LocalDateTime.of(2026, 12, day, h, m).atZone(zone).toInstant().toEpochMilli()
    private fun allDay(day: Int) = LocalDateTime.of(2026, 12, day, 0, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private val now = at(9, 30)

    @Test fun skipsEndedAndPrefersTimedOverAllDaySameDay() {
        val ended = NextEvent(1, "Frühstück", at(8), at(9), false)
        val holiday = NextEvent(2, "Urlaub", allDay(19), allDay(20), true)
        val meeting = NextEvent(3, "Termin", at(14), at(15), false)
        assertEquals(meeting, Calendar.pick(listOf(ended, holiday, meeting), now, zone))
        assertEquals(holiday, Calendar.pick(listOf(ended, holiday), now, zone))
        assertNull(Calendar.pick(listOf(ended), now, zone))
    }

    @Test fun describesTodayTomorrowAndRunning() {
        assertEquals("14:00 · Termin", Calendar.describe(NextEvent(3, "Termin", at(14), at(15), false), now, zone))
        assertEquals("jetzt · Call", Calendar.describe(NextEvent(4, "Call", at(9), at(10), false), now, zone))
        assertEquals("Morgen 08:15 · Zug", Calendar.describe(NextEvent(5, "Zug", at(8, 15, 20), at(9, 0, 20), false), now, zone))
        assertEquals("Heute · Urlaub", Calendar.describe(NextEvent(2, "Urlaub", allDay(19), allDay(20), true), now, zone))
    }
}
