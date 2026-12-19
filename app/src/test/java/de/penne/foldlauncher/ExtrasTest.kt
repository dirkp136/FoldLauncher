package de.penne.foldlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class TimeSlotTest {
    @Test fun boundaries() {
        assertEquals(TimeSlot.NIGHT, TimeSlot.of(LocalTime.of(4, 59)))
        assertEquals(TimeSlot.MORNING, TimeSlot.of(LocalTime.of(5, 0)))
        assertEquals(TimeSlot.DAY, TimeSlot.of(LocalTime.of(11, 0)))
        assertEquals(TimeSlot.EVENING, TimeSlot.of(LocalTime.of(17, 0)))
        assertEquals(TimeSlot.NIGHT, TimeSlot.of(LocalTime.of(23, 0)))
    }

    @Test fun untouchedSlotShowsGeneralList() {
        val general = listOf("mail", "kalender")
        assertEquals(general, ContextFavorites.shown(general, emptyMap(), TimeSlot.EVENING, enabled = true))
        assertEquals(general, ContextFavorites.shown(general, mapOf(TimeSlot.EVENING to listOf("dazn")), TimeSlot.EVENING, enabled = false))
    }

    @Test fun firstEditCopiesGeneralList() {
        val general = listOf("mail", "kalender")
        val by = ContextFavorites.toggle(general, emptyMap(), TimeSlot.EVENING, "dazn", 7)
        assertEquals(listOf("mail", "kalender", "dazn"), ContextFavorites.shown(general, by, TimeSlot.EVENING, true))
        assertEquals(general, ContextFavorites.shown(general, by, TimeSlot.MORNING, true))
        val removed = ContextFavorites.toggle(general, by, TimeSlot.EVENING, "mail", 7)
        assertEquals(listOf("kalender", "dazn"), removed[TimeSlot.EVENING])
    }
}

class SwipeActionTest {
    @Test fun roundTripAndDefault() {
        listOf(SwipeAction.None, SwipeAction.Split, SwipeAction.Shortcut("compose")).forEach {
            assertEquals(it, SwipeAction.parse(it.format()))
        }
        assertNull(SwipeAction.parse("weird"))
        assertEquals(SwipeAction.Shortcut("a"), SwipeAction.effective(null, "a"))
        assertEquals(SwipeAction.None, SwipeAction.effective(null, null))
        assertEquals(SwipeAction.Split, SwipeAction.effective(SwipeAction.Split, "a"))
    }
}

class NoticeTest {
    @Test fun filtersAndFormats() {
        assertTrue(NotificationStore.relevant(ongoing = false, groupSummary = false))
        assertFalse(NotificationStore.relevant(ongoing = true, groupSummary = false))
        assertFalse(NotificationStore.relevant(ongoing = false, groupSummary = true))
        assertEquals("Anna: Bin gleich da", Notice("k", "Anna", "Bin gleich da", 0, null).line)
        assertEquals("Neue Mail", Notice("k", "", "Neue Mail", 0, null).line)
    }
}

class PageOrderTest {
    @Test fun defaultsAndRepairs() {
        assertEquals(listOf(Page.APPS, Page.WIDGETS), Page.order(null))
        assertEquals(listOf(Page.WIDGETS, Page.APPS), Page.order("WIDGETS,APPS"))
        assertEquals(listOf(Page.WIDGETS, Page.APPS), Page.order("WIDGETS,CATEGORIES"))
        assertEquals(listOf(Page.APPS, Page.WIDGETS), Page.order("APPS,APPS"))
    }
}
