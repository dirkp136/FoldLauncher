package de.penne.foldlauncher

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

/**
 * Home is the free widget canvas (with the vertical dock on the right when unfolded). The A–Z list is a
 * drawer: swipe up on the canvas or tap the search field at the bottom.
 */
@Composable
fun LauncherScreen(state: LauncherState, homePressed: Flow<Unit>, configure: (Int, (Boolean) -> Unit) -> Unit) {
    val context = LocalContext.current
    val all by state.apps.all.collectAsState()
    val notices by NotificationStore.byApp.collectAsState()
    val now = rememberNow()
    val slot = TimeSlot.of(now.toLocalTime())
    val visible = remember(all, state.hidden, state.renames) { Index.sort(all.filter { it.key !in state.hidden && !it.isPrivate }, state::label) }
    val privateApps = remember(all, state.hidden, state.renames) { Index.sort(all.filter { it.key !in state.hidden && it.isPrivate }, state::label) }
    val byKey = remember(all) { all.associateBy { it.key } }
    val favApps = state.shownFavorites(slot).mapNotNull { byKey[it] }
    val dockApps = state.dock.mapNotNull { byKey[it] }
    LaunchedEffect(all) { state.refreshPrivate() }

    val wide = LocalConfiguration.current.screenWidthDp >= 700
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    val focus = remember { FocusRequester() }

    var drawer by remember { mutableStateOf(false) }
    var focusSearch by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    var renaming by remember { mutableStateOf<AppEntry?>(null) }
    var settings by remember { mutableStateOf(false) }
    var swipeFor by remember { mutableStateOf<AppEntry?>(null) }
    var picking by remember { mutableStateOf(false) }
    val hits = remember(query, visible) { searchHits(state, visible, query) }

    fun closeDrawer() { drawer = false; query = ""; focusManager.clearFocus() }
    fun openDrawer(withKeyboard: Boolean) { editing = false; drawer = true; focusSearch = withKeyboard }

    // placing a new widget in the current layout, at the first free spot
    val addWidget = rememberWidgetAdder(state, configure) { id, _ -> state.addUnplaced(id) }

    LaunchedEffect(drawer, focusSearch) {
        if (drawer && focusSearch) { delay(150); runCatching { focus.requestFocus() } }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { closeDrawer(); editing = false }
    LaunchedEffect(homePressed) {
        homePressed.collect {
            menuFor = null; settings = false; picking = false
            if (drawer) closeDrawer() else editing = false
        }
    }
    BackHandler(enabled = drawer) { if (query.isNotEmpty()) { query = ""; focusManager.clearFocus() } else closeDrawer() }
    BackHandler(enabled = !drawer && editing) { editing = false }
    BackHandler(enabled = !drawer && !editing) { /* the home screen has nowhere to go back to */ }

    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.20f)).systemBarsPadding().imePadding()) {
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                HomeCanvas(
                    state, wide, now, favApps, notices, slot, editing, { editing = it },
                    onOpenDrawer = { openDrawer(false) }, onAppLongPress = { menuFor = it },
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 8.dp),
                )
                if (editing) EditBar(onAdd = { picking = true }, onSettings = { settings = true }, onDone = { editing = false })
                else SearchPill { openDrawer(true) }
            }
            if (wide || state.dockWhenFolded) VerticalDock(state, dockApps, notices) { menuFor = it }
        }

        AnimatedVisibility(drawer, enter = slideInVertically { it / 3 } + fadeIn(), exit = slideOutVertically { it / 3 } + fadeOut()) {
            AppDrawer(
                state, visible, privateApps, notices, listState, query, hits, focus,
                onQuery = { query = it }, onLongPress = { menuFor = it }, onClose = ::closeDrawer,
                onGo = { hits.firstOrNull()?.let { open(context, state, it) } },
            )
        }
    }

    menuFor?.let { app ->
        AppMenu(state, app, slot, onDismiss = { menuFor = null }, onRename = { renaming = app }, onSwipe = { swipeFor = app })
    }
    renaming?.let { app ->
        RenameDialog(state.label(app), app.label, onDismiss = { renaming = null }) { state.rename(app, it); renaming = null }
    }
    swipeFor?.let { app -> SwipePicker(state, app) { swipeFor = null } }
    if (settings) SettingsSheet(state, all) { settings = false }
    if (picking) WidgetPicker(
        state, onDismiss = { picking = false },
        onBuiltIn = { id -> picking = false; state.addUnplaced(id) },
        onPick = { picking = false; addWidget(it) },
    )
}

/** The A–Z list with search at the bottom; swipe down on the list top or Back closes it. */
@Composable
private fun AppDrawer(
    state: LauncherState,
    visible: List<AppEntry>,
    privateApps: List<AppEntry>,
    notices: Map<String, List<Notice>>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    query: String,
    hits: List<Hit>,
    focus: FocusRequester,
    onQuery: (String) -> Unit,
    onLongPress: (AppEntry) -> Unit,
    onClose: () -> Unit,
    onGo: () -> Unit,
) {
    val closePx = with(LocalDensity.current) { 80.dp.toPx() }
    Column(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.82f))) {
        Box(
            Modifier.fillMaxWidth().height(28.dp).pointerInput(Unit) {
                var dy = 0f
                detectVerticalDragGestures(onDragStart = { dy = 0f }, onVerticalDrag = { _, d -> dy += d }, onDragEnd = { if (dy > closePx) onClose() })
            },
            contentAlignment = Alignment.Center,
        ) { Box(Modifier.size(width = 40.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(Dim)) }
        Box(Modifier.weight(1f)) {
            if (query.isNotEmpty()) SearchResults(state, hits, onLongPress, onOpened = onClose)
            else ListPage(state, visible, emptyList(), privateApps, notices, header = false, listState, onLongPress, onSettings = {})
        }
        SearchBar(query, onQuery, onGo = onGo, focus = focus)
    }
}

@Composable
private fun SearchPill(onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.14f))
            .launcherClick(onClick = onClick, onLongClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) { Text("Apps suchen", color = Dim, fontSize = 16.sp) }
}

@Composable
private fun EditBar(onAdd: () -> Unit, onSettings: () -> Unit, onDone: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.18f)).padding(vertical = 4.dp),
    ) {
        listOf("+ Hinzufügen" to onAdd, "Einstellungen" to onSettings, "Fertig" to onDone).forEach { (t, a) ->
            Text(t, color = Fg, fontSize = 15.sp, modifier = Modifier.launcherClick(onClick = a, onLongClick = {}).padding(horizontal = 12.dp, vertical = 10.dp))
        }
    }
}
