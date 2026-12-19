package de.penne.foldlauncher

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Fg = Color.White
private val Dim = Color.White.copy(alpha = 0.35f)

/** Rows before the app list: clock, favorites, gap. */
private sealed interface Row {
    data object Clock : Row
    data class Favorite(val app: AppEntry) : Row
    data object Gap : Row
    data class App(val app: AppEntry, val showLetter: Boolean) : Row
}

@Composable
fun LauncherScreen(apps: Apps, prefs: Prefs, homePressed: Flow<Unit>) {
    val all by apps.all.collectAsState()
    var favorites by remember { mutableStateOf(prefs.favorites) }
    var hidden by remember { mutableStateOf(prefs.hidden) }
    var renames by remember { mutableStateOf(prefs.renames()) }
    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    var renaming by remember { mutableStateOf<AppEntry?>(null) }
    val listState = rememberLazyListState()

    fun labelOf(a: AppEntry) = renames[a.key] ?: a.label

    val visible = remember(all, hidden, renames) { Index.sort(all.filter { it.key !in hidden }, ::labelOf) }
    val byKey = remember(all) { all.associateBy { it.key } }
    val favApps = favorites.mapNotNull { byKey[it] }

    val rows = remember(visible, favApps) {
        buildList {
            add(Row.Clock)
            favApps.forEach { add(Row.Favorite(it)) }
            add(Row.Gap)
            var last: Char? = null
            visible.forEach { a ->
                val l = Index.letterOf(labelOf(a))
                add(Row.App(a, l != last)); last = l
            }
        }
    }
    val firstRowOfApps = 2 + favApps.size
    val letterRows = remember(rows) { Index.firstPositions(visible.map(::labelOf)).mapValues { it.value + firstRowOfApps } }

    LaunchedEffect(homePressed) { homePressed.collect { listState.animateScrollToItem(0) } }
    BackHandler { /* the home screen has nowhere to go back to */ }

    val wide = LocalConfiguration.current.screenWidthDp >= 700
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.30f)).systemBarsPadding()) {
        Row(Modifier.fillMaxSize()) {
            AppList(
                rows = rows,
                state = listState,
                labelOf = ::labelOf,
                apps = apps,
                onLongPress = { menuFor = it },
                modifier = Modifier.weight(1f).then(if (wide) Modifier.padding(start = 48.dp) else Modifier),
            )
            AlphabetBar(present = letterRows.keys, listState = listState, letterRows = letterRows)
        }
    }

    menuFor?.let { app ->
        AppMenu(
            app = app,
            label = labelOf(app),
            isFavorite = app.key in favorites,
            canAddFavorite = favorites.size < Prefs.MAX_FAVORITES,
            onDismiss = { menuFor = null },
            onToggleFavorite = {
                favorites = if (app.key in favorites) favorites - app.key else favorites + app.key
                prefs.favorites = favorites
            },
            onRename = { renaming = app },
            onHide = { hidden = hidden + app.key; prefs.hidden = hidden },
            onInfo = { apps.openInfo(app) },
        )
    }
    renaming?.let { app ->
        RenameDialog(
            current = labelOf(app),
            original = app.label,
            onDismiss = { renaming = null },
            onSave = { name ->
                prefs.rename(app.key, name.takeIf { it != app.label })
                renames = prefs.renames()
                renaming = null
            },
        )
    }
}

@Composable
private fun AppList(
    rows: List<Row>,
    state: LazyListState,
    labelOf: (AppEntry) -> String,
    apps: Apps,
    onLongPress: (AppEntry) -> Unit,
    modifier: Modifier,
) {
    LazyColumn(state = state, modifier = modifier, contentPadding = PaddingValues(vertical = 24.dp)) {
        itemsIndexed(rows, key = { i, r ->
            when (r) {
                is Row.Favorite -> "fav:" + r.app.key
                is Row.App -> "app:" + r.app.key
                else -> "row:$i"
            }
        }) { _, row ->
            when (row) {
                Row.Clock -> Clock()
                Row.Gap -> Spacer(Modifier.height(24.dp))
                is Row.Favorite -> Text(
                    labelOf(row.app),
                    color = Fg, fontSize = 28.sp, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                        .combinedClickable(onClick = { apps.launch(row.app) }, onLongClick = { onLongPress(row.app) })
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                )
                is Row.App -> AppRow(row.app, labelOf(row.app), row.showLetter, apps, onLongPress)
            }
        }
    }
}

@Composable
private fun AppRow(app: AppEntry, label: String, showLetter: Boolean, apps: Apps, onLongPress: (AppEntry) -> Unit) {
    val sizePx = with(LocalDensity.current) { 36.dp.roundToPx() }
    val icon = remember(app.key) { apps.icon(app, sizePx)?.asImageBitmap() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
            .combinedClickable(onClick = { apps.launch(app) }, onLongClick = { onLongPress(app) })
            .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Text(
            if (showLetter) Index.letterOf(label).toString() else "",
            color = Dim, fontSize = 14.sp, modifier = Modifier.width(24.dp),
        )
        if (icon != null) Image(icon, null, Modifier.size(36.dp)) else Spacer(Modifier.size(36.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, color = Fg, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Clock() {
    val now by produceState(LocalDateTime.now()) {
        while (true) { value = LocalDateTime.now(); delay(60_000L - (System.currentTimeMillis() % 60_000L)) }
    }
    Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
        Text(now.format(DateTimeFormatter.ofPattern("HH:mm")), color = Fg, fontSize = 56.sp, fontWeight = FontWeight.Light)
        Text(now.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)), color = Fg.copy(alpha = 0.8f), fontSize = 16.sp)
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
                            val event = awaitPointerEvent()
                            val change = event.changes.first()
                            active = at(change.position.y)
                            change.consume()
                        } while (change.pressed)
                        active = null
                    }
                },
        ) {
            Index.letters.forEach { l ->
                Text(l.toString(), fontSize = 12.sp, color = if (l in present) Fg else Dim)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppMenu(
    app: AppEntry,
    label: String,
    isFavorite: Boolean,
    canAddFavorite: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onHide: () -> Unit,
    onInfo: () -> Unit,
) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(label, fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        fun item(text: String, enabled: Boolean = true, action: () -> Unit) = @Composable {
            TextButton(onClick = { action(); onDismiss() }, enabled = enabled, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                Text(text, fontSize = 16.sp, modifier = Modifier.fillMaxWidth())
            }
        }
        when {
            isFavorite -> item("Aus Favoriten entfernen", action = onToggleFavorite)()
            canAddFavorite -> item("Zu Favoriten", action = onToggleFavorite)()
            else -> item("Favoriten voll (max. ${Prefs.MAX_FAVORITES})", enabled = false) {}()
        }
        item("Umbenennen", action = onRename)()
        item("Ausblenden", action = onHide)()
        item("App-Info", action = onInfo)()
        item("Deinstallieren") {
            context.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.component.packageName)))
        }()
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun RenameDialog(current: String, original: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Umbenennen") },
        text = { OutlinedTextField(text, { text = it }, singleLine = true, supportingText = { Text("Original: $original") }) },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Speichern") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}
