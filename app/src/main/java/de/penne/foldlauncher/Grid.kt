package de.penne.foldlauncher

import kotlin.math.ceil
import kotlin.math.roundToInt

/** A rectangle on the home grid, in cells. */
data class Cell(val col: Int, val row: Int, val w: Int, val h: Int) {
    fun overlaps(o: Cell) = col < o.col + o.w && o.col < col + w && row < o.row + o.h && o.row < row + h
    fun inside(cols: Int, rows: Int) = col >= 0 && row >= 0 && w >= 1 && h >= 1 && col + w <= cols && row + h <= rows
    fun format() = "$col,$row,$w,$h"

    companion object {
        fun parse(s: String): Cell? {
            val n = s.split(',').map { it.toIntOrNull() ?: return null }
            return if (n.size == 4) Cell(n[0], n[1], n[2], n[3]) else null
        }
    }
}

/**
 * Something on the home screen: an Android widget (id >= 0) or a built-in element ([CLOCK], [FAVORITES]).
 * Folded and unfolded have their own grid, so each item has a place per layout; a missing place is
 * filled in automatically the first time that layout is shown.
 */
data class CanvasItem(val id: Int, val compact: Cell?, val wide: Cell?) {
    val isWidget get() = id >= 0
    fun cell(wideLayout: Boolean) = if (wideLayout) wide else compact
    fun with(wideLayout: Boolean, c: Cell?) = if (wideLayout) copy(wide = c) else copy(compact = c)
    fun format() = "$id|${compact?.format().orEmpty()}|${wide?.format().orEmpty()}"

    companion object {
        const val CLOCK = -1
        const val FAVORITES = -2

        fun parse(s: String): CanvasItem? {
            val p = s.split('|')
            if (p.size != 3) return null
            return CanvasItem(p[0].toIntOrNull() ?: return null, Cell.parse(p[1]), Cell.parse(p[2]))
        }
    }
}

object Grid {
    fun columns(wide: Boolean) = if (wide) 8 else 4

    /** Rows that fit the height with cells of at least [minCellDp]; never fewer than 4. */
    fun rows(heightDp: Float, minCellDp: Float = 88f) = (heightDp / minCellDp).toInt().coerceAtLeast(4)

    /** True if [c] lies on the grid and does not touch any of [others]. */
    fun fits(c: Cell, others: List<Cell>, cols: Int, rows: Int) = c.inside(cols, rows) && others.none { it.overlaps(c) }

    /** First free place for a w×h item, row by row from the top left; null if the grid is full. */
    fun firstFree(w: Int, h: Int, others: List<Cell>, cols: Int, rows: Int): Cell? {
        val ww = w.coerceIn(1, cols); val hh = h.coerceIn(1, rows)
        for (r in 0..rows - hh) for (c in 0..cols - ww) {
            val cell = Cell(c, r, ww, hh)
            if (fits(cell, others, cols, rows)) return cell
        }
        return null
    }

    /** Cells a widget needs from its minimum size in dp. */
    fun span(minWidthDp: Float, minHeightDp: Float, cellWDp: Float, cellHDp: Float, cols: Int, rows: Int) = Pair(
        ceil(minWidthDp / cellWDp).toInt().coerceIn(1, cols),
        ceil(minHeightDp / cellHDp).toInt().coerceIn(1, rows),
    )

    /** Moved by a drag of (dx, dy) pixels, snapped to whole cells. */
    fun moved(c: Cell, dx: Float, dy: Float, cellW: Float, cellH: Float) =
        c.copy(col = c.col + (dx / cellW).roundToInt(), row = c.row + (dy / cellH).roundToInt())

    /** Resized by a drag of the bottom-right handle, at least 1×1. */
    fun resized(c: Cell, dx: Float, dy: Float, cellW: Float, cellH: Float) =
        c.copy(w = (c.w + (dx / cellW).roundToInt()).coerceAtLeast(1), h = (c.h + (dy / cellH).roundToInt()).coerceAtLeast(1))

    /** Default home screen: clock across the top, favorites below. */
    fun defaults(): List<CanvasItem> = listOf(
        CanvasItem(CanvasItem.CLOCK, Cell(0, 0, 4, 2), Cell(0, 0, 4, 2)),
        CanvasItem(CanvasItem.FAVORITES, Cell(0, 2, 4, 4), Cell(0, 2, 3, 4)),
    )
}
