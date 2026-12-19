package de.penne.foldlauncher

import android.os.Bundle
import android.util.SizeF
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.time.LocalDateTime

/**
 * The home screen: a grid on which widgets, the clock and the favorites are placed freely.
 * Long press (empty space or a widget) starts editing: drag to move, drag the corner to resize, × removes.
 * Swipe up opens the app list.
 */
@Composable
fun HomeCanvas(
    state: LauncherState,
    wide: Boolean,
    now: LocalDateTime,
    favApps: List<AppEntry>,
    notices: Map<String, List<Notice>>,
    slot: TimeSlot,
    editing: Boolean,
    onEditing: (Boolean) -> Unit,
    onOpenDrawer: () -> Unit,
    onAppLongPress: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    SideEffect { state.widgets.onWidgetLongPress = { if (!editing) onEditing(true) } }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val cols = Grid.columns(wide)
        val rows = Grid.rows(maxHeight.value)
        val cellW = maxWidth / cols
        val cellH = maxHeight / rows
        val cellWPx = with(density) { cellW.toPx() }
        val cellHPx = with(density) { cellH.toPx() }
        val swipePx = with(density) { 80.dp.toPx() }

        LaunchedEffect(wide, cols, rows, state.canvas) {
            state.autoPlace(wide, cols, rows) { item ->
                when (item.id) {
                    CanvasItem.CLOCK -> Pair(cols.coerceAtMost(4), 2)
                    CanvasItem.FAVORITES -> Pair(cols.coerceAtMost(3), 4)
                    else -> state.widgets.info(item.id)?.let {
                        Grid.span(it.minWidth / density.density, it.minHeight / density.density, cellW.value, cellH.value, cols, rows)
                    } ?: Pair(2, 2)
                }
            }
        }

        // empty space: long press edits, swipe up opens the app list, tap ends editing
        Box(
            Modifier.fillMaxSize()
                .pointerInput(editing) {
                    detectTapGestures(
                        onTap = { if (editing) onEditing(false) },
                        onLongPress = { if (!editing) { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); onEditing(true) } },
                    )
                }
                .pointerInput(editing) {
                    var dy = 0f
                    detectVerticalDragGestures(
                        onDragStart = { dy = 0f },
                        onVerticalDrag = { _, d -> dy += d },
                        onDragEnd = { if (!editing && dy < -swipePx) onOpenDrawer() },
                    )
                }
        ) {
            if (editing) GridDots(cols, rows, cellW, cellH)
        }

        val items = state.canvas.filter { it.cell(wide) != null }
        items.forEach { item ->
            key(item.id) {
                val cell = item.cell(wide)!!
                val others = items.filter { it.id != item.id }.mapNotNull { it.cell(wide) }
                PlacedItem(
                    cell = cell, cellW = cellW, cellH = cellH, editing = editing,
                    onDrop = { moved ->
                        if (moved != cell && Grid.fits(moved, others, cols, rows)) {
                            state.place(item.id, wide, moved); view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        } else if (moved != cell) view.performHapticFeedback(HapticFeedbackConstants.REJECT)
                    },
                    move = { c, dx, dy -> Grid.moved(c, dx, dy, cellWPx, cellHPx) },
                    resize = { c, dx, dy -> Grid.resized(c, dx, dy, cellWPx, cellHPx) },
                    onRemove = { state.removeItem(item.id) },
                ) {
                    when (item.id) {
                        CanvasItem.CLOCK -> ClockAndInfo(now) { if (!editing) onEditing(true) }
                        CanvasItem.FAVORITES -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            if (state.contextFavorites) Text("Favoriten · ${slot.adverb}", color = Dim, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp))
                            favApps.forEach { FavoriteRow(state, it, notices[it.noticeKey].orEmpty(), onAppLongPress) }
                            if (favApps.isEmpty()) Text("Langer Druck auf eine App in der Liste › Zu Favoriten", color = Dim, fontSize = 14.sp, modifier = Modifier.padding(24.dp))
                        }
                        else -> WidgetView(state, item.id)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlacedItem(
    cell: Cell,
    cellW: Dp,
    cellH: Dp,
    editing: Boolean,
    onDrop: (Cell) -> Unit,
    move: (Cell, Float, Float) -> Cell,
    resize: (Cell, Float, Float) -> Cell,
    onRemove: () -> Unit,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    var drag by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var grow by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val growW = with(density) { grow.x.toDp() }
    val growH = with(density) { grow.y.toDp() }

    Box(
        Modifier
            .offset(x = cellW * cell.col, y = cellH * cell.row)
            .size(width = (cellW * cell.w + growW).coerceAtLeast(cellW), height = (cellH * cell.h + growH).coerceAtLeast(cellH))
            .graphicsLayer { translationX = drag.x; translationY = drag.y }
            .padding(4.dp)
    ) {
        content()
        if (editing) {
            Box(
                Modifier.fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .pointerInput(cell) {
                        detectDragGestures(
                            onDrag = { ch, d -> ch.consume(); drag += d },
                            onDragEnd = { onDrop(move(cell, drag.x, drag.y)); drag = androidx.compose.ui.geometry.Offset.Zero },
                            onDragCancel = { drag = androidx.compose.ui.geometry.Offset.Zero },
                        )
                    }
            )
            Handle("×", Modifier.align(Alignment.TopEnd)) { detectTapGestures(onTap = { onRemove() }) }
            Handle("⤡", Modifier.align(Alignment.BottomEnd)) {
                detectDragGestures(
                    onDrag = { ch, d -> ch.consume(); grow += d },
                    onDragEnd = { onDrop(resize(cell, grow.x, grow.y)); grow = androidx.compose.ui.geometry.Offset.Zero },
                    onDragCancel = { grow = androidx.compose.ui.geometry.Offset.Zero },
                )
            }
        }
    }
}

@Composable
private fun Handle(symbol: String, modifier: Modifier, gestures: suspend androidx.compose.ui.input.pointer.PointerInputScope.() -> Unit) {
    Box(
        modifier.size(36.dp).padding(4.dp).clip(CircleShape).background(Fg).pointerInput(Unit, gestures),
        contentAlignment = Alignment.Center,
    ) { Text(symbol, color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun GridDots(cols: Int, rows: Int, cellW: Dp, cellH: Dp) {
    for (r in 0..rows) for (c in 0..cols) {
        Box(Modifier.offset(x = cellW * c - 1.5.dp, y = cellH * r - 1.5.dp).size(3.dp).clip(CircleShape).background(Dim))
    }
}

@Composable
private fun WidgetView(state: LauncherState, id: Int) {
    val density = LocalDensity.current.density
    AndroidView(
        factory = { ctx -> state.widgets.createView(id) ?: android.widget.TextView(ctx).apply { text = "Widget nicht verfügbar" } },
        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp))
            .onSizeChanged { size ->
                state.widgets.createdViews[id]?.updateAppWidgetSize(Bundle(), listOf(SizeF(size.width / density, size.height / density)))
            },
    )
}
