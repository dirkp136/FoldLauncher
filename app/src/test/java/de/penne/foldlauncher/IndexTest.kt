package de.penne.foldlauncher

import android.content.ComponentName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IndexTest {
    @Test fun umlautsGoUnderBaseLetter() {
        assertEquals('A', Index.letterOf("Ärzte"))
        assertEquals('O', Index.letterOf("Öffi"))
        assertEquals('U', Index.letterOf("Übersetzer"))
        assertEquals('E', Index.letterOf("éclair"))
    }

    @Test fun digitsAndSymbolsGoUnderHash() {
        assertEquals('#', Index.letterOf("1Password"))
        assertEquals('#', Index.letterOf("@home"))
        assertEquals('#', Index.letterOf(""))
    }

    @Test fun firstPositionsPerLetter() {
        assertEquals(mapOf('A' to 0, 'B' to 2, '#' to 3), Index.firstPositions(listOf("Amazon", "Ärzte", "Bahn", "1Password")))
    }

    @Test fun sortsGermanWithHashGroupLast() {
        fun app(l: String) = AppEntry(l, l, ComponentName("p", l), null)
        val sorted = Index.sort(listOf(app("Zoom"), app("1Password"), app("Öffi"), app("Bahn"), app("Obsidian")))
        assertEquals(listOf("Bahn", "Obsidian", "Öffi", "Zoom", "1Password"), sorted.map { it.label })
    }

    @Test fun emptyLetterResolvesToNextPresentOne() {
        val present = setOf('B', 'K', '#')
        assertEquals('K', Index.resolve('C', present))
        assertEquals('#', Index.resolve('Z', present))
        assertEquals('B', Index.resolve('A', present))
        assertNull(Index.resolve('A', emptySet()))
    }
}
