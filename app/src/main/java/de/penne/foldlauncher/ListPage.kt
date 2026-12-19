package de.penne.foldlauncher

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private sealed interface Row {
    val key: String
    data object Header : Row { override val key = "header" }
    data class Favorite(val app: AppEntry) : Row { override val key = "fav:" + app.key }
    data object Gap : Row { override val key = "gap" }
    data class App(val app: AppEntry, val showLetter: Boolean) : Row { override val key = "app:" + app.key }
}

/**
 * The alphabetical list with the letter strip. Folded it also carries clock, info line and favorites
 * at the top ([header] true); unfolded those sit in the left column.
 */
@Composable
fun ListPage(
    state: LauncherState,
    visible: List<AppEntry>,
    favorites: List<AppEntry>,
    header: Boolean,
    listState: LazyListState,
    onLongPress: (AppEntry) -> Unit,
    onSettings: () -> Unit,
) {
    val now = rememberNow()
    val rows = remember(visible, favorites, header, state.renames) {
        buildList {
            if (header) {
                add(Row.Header)
                favorites.forEach { add(Row.Favorite(it)) }
                add(Row.Gap)
            }
            var last: Char? = null
            visible.forEach { a ->
                val l = Index.letterOf(state.label(a))
                add(Row.App(a, l != last)); last = l
            }
        }
    }
    val offset = if (header) 2 + favorites.size else 0
    val letterRows = remember(rows) { Index.firstPositions(visible.map(state::label)).mapValues { it.value + offset } }

    Row(Modifier.fillMaxSize()) {
        LazyColumn(state = listState, modifier = Modifier.weight(1f), contentPadding = PaddingValues(vertical = 16.dp)) {
            items(rows, key = { it.key }) { row ->
                when (row) {
                    Row.Header -> ClockAndInfo(now, onSettings)
                    Row.Gap -> Spacer(Modifier.height(24.dp))
                    is Row.Favorite -> FavoriteRow(state, row.app, onLongPress)
                    is Row.App -> AppRow(state, row.app, row.showLetter, onLongPress)
                }
            }
        }
        AlphabetBar(present = letterRows.keys, listState = listState, letterRows = letterRows)
    }
}

@Composable
fun AppRow(state: LauncherState, app: AppEntry, showLetter: Boolean?, onLongPress: (AppEntry) -> Unit) {
    val label = state.label(app)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
            .launcherClick(onClick = { state.apps.launch(app) }, onLongClick = { onLongPress(app) })
            .padding(start = if (showLetter == null) 24.dp else 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
    ) {
        if (showLetter != null) {
            Text(if (showLetter) Index.letterOf(label).toString() else "", color = Dim, fontSize = 14.sp, modifier = Modifier.width(24.dp))
        }
        AppIcon(state, app, 36.dp)
        Spacer(Modifier.width(16.dp))
        Text(label, color = Fg, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Letter strip on the right edge: tap or drag to jump, a tick per letter change, empty letters faded. */
@Composable
private fun AlphabetBar(present: Set<Char>, listState: LazyListState, letterRows: Map<Char, Int>) {
    val view = LocalView.current
    var active by remember { mutableStateOf<Char?>(null) }
    val target = active?.let { Index.resolve(it, present) }

    LaunchedEffect(target) {
        val row = target?.let { letterRows[it] } ?: return@LaunchedEffect
        listState.scrollToItem(row)
        val tick = if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK
        view.performHapticFeedback(tick)
    }

    Box {
        if (active != null) {
            Text(
                (target ?: active).toString(),
                color = Color.Black, fontSize = 32.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center).offset(x = (-56).dp)
                    .clip(CircleShape).background(Fg).padding(horizontal = 18.dp, vertical = 6.dp),
            )
        }
        Column(
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxHeight().width(32.dp).padding(vertical = 24.dp)
                .pointerInput(present) {
                    fun at(y: Float): Char {
                        val i = (y / size.height * Index.letters.size).toInt().coerceIn(0, Index.letters.lastIndex)
                        return Index.letters[i]
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        active = at(down.position.y)
                        do {
                            val change = awaitPointerEvent().changes.first()
                            active = at(change.position.y)
                            change.consume()
                        } while (change.pressed)
                        active = null
                    }
                },
        ) {
            Index.letters.forEach { l -> Text(l.toString(), fontSize = 12.sp, color = if (l in present) Fg else Dim) }
        }
    }
}
