package de.penne.foldlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GridTest {
    @Test fun overlapAndBounds() {
        val a = Cell(0, 0, 2, 2)
        assertTrue(a.overlaps(Cell(1, 1, 2, 2)))
        assertFalse(a.overlaps(Cell(2, 0, 2, 2)))
        assertFalse(a.overlaps(Cell(0, 2, 4, 1)))
        assertTrue(Grid.fits(Cell(2, 0, 2, 2), listOf(a), 4, 6))
        assertFalse(Grid.fits(Cell(3, 0, 2, 2), listOf(a), 4, 6))
        assertFalse(Grid.fits(Cell(0, 5, 1, 2), emptyList(), 4, 6))
    }

    @Test fun firstFreeFillsRowByRow() {
        val taken = listOf(Cell(0, 0, 4, 2), Cell(0, 2, 2, 2))
        assertEquals(Cell(2, 2, 2, 2), Grid.firstFree(2, 2, taken, 4, 6))
        assertEquals(Cell(0, 4, 4, 2), Grid.firstFree(4, 2, taken, 4, 6))
        assertNull(Grid.firstFree(4, 3, taken, 4, 6))
        assertEquals(Cell(0, 2, 4, 1), Grid.firstFree(9, 1, listOf(Cell(0, 0, 4, 2)), 4, 6))
    }

    @Test fun snapMoveAndResize() {
        val c = Cell(1, 1, 2, 2)
        assertEquals(Cell(2, 0, 2, 2), Grid.moved(c, 110f, -60f, 100f, 100f))
        assertEquals(Cell(1, 1, 3, 1), Grid.resized(c, 60f, -140f, 100f, 100f))
        assertEquals(Cell(1, 1, 1, 1), Grid.resized(c, -500f, -500f, 100f, 100f))
    }

    @Test fun spanFromMinimumSize() {
        assertEquals(Pair(3, 2), Grid.span(250f, 110f, 90f, 90f, 4, 8))
        assertEquals(Pair(4, 1), Grid.span(900f, 40f, 90f, 90f, 4, 8))
    }

    @Test fun formatRoundTrip() {
        val i = CanvasItem(42, Cell(0, 1, 2, 3), null)
        assertEquals(i, CanvasItem.parse(i.format()))
        assertEquals(CanvasItem(-1, null, Cell(1, 2, 3, 4)), CanvasItem.parse("-1||1,2,3,4"))
        assertNull(CanvasItem.parse("x||"))
    }
}
