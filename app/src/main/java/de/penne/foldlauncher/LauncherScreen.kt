package de.penne.foldlauncher

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

private val pages = listOf("Apps", "Kategorien", "Widgets")

/**
 * Folded (under 700 dp): one column with clock, favorites and list; pages for categories and widgets.
 * Unfolded: clock, info line and favorites on the left, the pages in the middle, the vertical dock on the right.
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
    LaunchedEffect(all) { state.refreshPrivate() }
    val dockApps = state.dock.mapNotNull { byKey[it] }

    val wide = LocalConfiguration.current.screenWidthDp >= 700
    val pager = rememberPagerState(initialPage = if (wide) state.widePage else 0) { pages.size }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val focus = remember { FocusRequester() }

    var query by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    var renaming by remember { mutableStateOf<AppEntry?>(null) }
    var categoryFor by remember { mutableStateOf<AppEntry?>(null) }
    var settings by remember { mutableStateOf(false) }
    var swipeFor by remember { mutableStateOf<AppEntry?>(null) }
    val hits = remember(query, visible) { searchHits(state, visible, query) }

    fun resetSearch() { query = ""; focusManager.clearFocus() }

    LaunchedEffect(pager.currentPage, wide) { if (wide) state.changeWidePage(pager.currentPage) }
    LaunchedEffect(homePressed) {
        homePressed.collect {
            menuFor = null; settings = false
            if (query.isNotEmpty()) resetSearch()
            else {
                if (!wide && pager.currentPage != 0) pager.animateScrollToPage(0)
                listState.animateScrollToItem(0)
            }
        }
    }
    BackHandler(enabled = query.isNotEmpty()) { resetSearch() }
    BackHandler(enabled = query.isEmpty()) { /* the home screen has nowhere to go back to */ }

    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.30f)).systemBarsPadding().imePadding()) {
        Row(Modifier.fillMaxSize()) {
            if (wide) {
                Column(Modifier.width(360.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(top = 24.dp, start = 24.dp)) {
                    ClockAndInfo(now) { settings = true }
                    Spacer(Modifier.height(24.dp))
                    if (state.contextFavorites) Text("Favoriten · ${slot.adverb}", color = Dim, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp))
                    favApps.forEach { FavoriteRow(state, it, notices[it.noticeKey].orEmpty()) { a -> menuFor = a } }
                    if (favApps.isEmpty()) Text("Langer Druck auf eine App › Zu Favoriten", color = Dim, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 24.dp))
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                if (query.isEmpty()) PageTabs(pager.currentPage) { scope.launch { pager.animateScrollToPage(it) } }
                Box(Modifier.weight(1f)) {
                    if (query.isNotEmpty()) SearchResults(state, hits, { menuFor = it }, onOpened = ::resetSearch)
                    else HorizontalPager(pager, beyondViewportPageCount = 1) { page ->
                        when (page) {
                            0 -> ListPage(state, visible, favApps, privateApps, notices, header = !wide, listState, { menuFor = it }, { settings = true })
                            1 -> CategoriesPage(state, visible, wide) { menuFor = it }
                            else -> WidgetsPage(state, configure)
                        }
                    }
                }
                SearchBar(query, { query = it }, onGo = {
                    hits.firstOrNull()?.let { open(context, state, it); resetSearch() }
                }, focus)
            }
            if (wide || state.dockWhenFolded) VerticalDock(state, dockApps, notices) { menuFor = it }
        }
    }

    menuFor?.let { app ->
        AppMenu(state, app, slot, onDismiss = { menuFor = null }, onRename = { renaming = app }, onCategory = { categoryFor = app }, onSwipe = { swipeFor = app })
    }
    renaming?.let { app ->
        RenameDialog(state.label(app), app.label, onDismiss = { renaming = null }) { state.rename(app, it); renaming = null }
    }
    categoryFor?.let { app -> CategoryPicker(state, app) { categoryFor = null } }
    swipeFor?.let { app -> SwipePicker(state, app) { swipeFor = null } }
    if (settings) SettingsSheet(state, all) { settings = false }
}

@Composable
private fun PageTabs(current: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        pages.forEachIndexed { i, title ->
            Text(
                title, fontSize = 15.sp,
                color = if (i == current) Fg else Dim,
                fontWeight = if (i == current) FontWeight.Medium else FontWeight.Normal,
                modifier = Modifier.launcherClick(onClick = { onSelect(i) }, onLongClick = {}).padding(vertical = 4.dp),
            )
        }
    }
}
