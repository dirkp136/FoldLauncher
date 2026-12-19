package de.penne.foldlauncher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Apps grouped by category, each group as a grid of icons with names. Tap a heading to fold it. */
@Composable
fun CategoriesPage(state: LauncherState, visible: List<AppEntry>, wide: Boolean, onLongPress: (AppEntry) -> Unit) {
    val groups = remember(visible, state.overrides, state.renames) {
        visible.groupBy(state::category).toSortedMap(compareBy { it.ordinal })
    }
    var collapsed by remember { mutableStateOf(emptySet<Category>()) }
    val columns = if (wide) 6 else 4

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 16.dp)) {
        groups.forEach { (cat, apps) ->
            item(key = "h:" + cat.name) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                        .launcherClick(onClick = { collapsed = if (cat in collapsed) collapsed - cat else collapsed + cat }, onLongClick = {})
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                ) {
                    Text(cat.title, color = Fg, fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text(if (cat in collapsed) "${apps.size} ›" else "${apps.size}", color = Dim, fontSize = 14.sp)
                }
            }
            if (cat !in collapsed) {
                items(apps.chunked(columns), key = { "r:" + cat.name + ":" + it.first().key }) { row ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                        row.forEach { app -> GridCell(state, app, onLongPress, Modifier.weight(1f)) }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun GridCell(state: LauncherState, app: AppEntry, onLongPress: (AppEntry) -> Unit, modifier: Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .launcherClick(onClick = { state.apps.launch(app) }, onLongClick = { onLongPress(app) })
            .padding(vertical = 8.dp, horizontal = 4.dp),
    ) {
        AppIcon(state, app, 48.dp)
        Text(
            state.label(app), color = Fg, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp),
        )
    }
}
