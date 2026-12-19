package de.penne.foldlauncher

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** UI state backed by [Prefs]; every change is written through immediately. */
class LauncherState(val apps: Apps, val widgets: Widgets, private val prefs: Prefs) {
    var favorites by mutableStateOf(prefs.favorites); private set
    var dock by mutableStateOf(prefs.dock); private set
    var hidden by mutableStateOf(prefs.hidden); private set
    var renames by mutableStateOf(prefs.renames()); private set
    var overrides by mutableStateOf(prefs.categoryOverrides()); private set
    var dockWhenFolded by mutableStateOf(prefs.dockWhenFolded); private set
    var widePage by mutableStateOf(prefs.widePage); private set
    var widgetSlots by mutableStateOf(prefs.widgets); private set
    var contextFavorites by mutableStateOf(prefs.contextFavorites); private set
    var favoritesBySlot by mutableStateOf(prefs.favoritesBySlot); private set
    var swipeActions by mutableStateOf(prefs.swipeActions()); private set

    /** Private space: its user (if there is one) and whether it is locked; refreshed on profile broadcasts. */
    var privateUser by mutableStateOf<android.os.UserHandle?>(null); private set
    var privateLocked by mutableStateOf(true); private set

    fun refreshPrivate() {
        privateUser = apps.privateSpace.profile()
        privateLocked = privateUser?.let(apps.privateSpace::isLocked) ?: true
    }

    fun lockPrivate(locked: Boolean) { privateUser?.let { apps.privateSpace.setLocked(it, locked) } }

    fun shownFavorites(slot: TimeSlot) = ContextFavorites.shown(favorites, favoritesBySlot, slot, contextFavorites)
    fun isFavorite(a: AppEntry, slot: TimeSlot) = a.key in shownFavorites(slot)

    fun toggleFavorite(a: AppEntry, slot: TimeSlot) {
        if (contextFavorites) {
            favoritesBySlot = ContextFavorites.toggle(favorites, favoritesBySlot, slot, a.key, Prefs.MAX_FAVORITES)
            prefs.favoritesBySlot = favoritesBySlot
        } else toggleFavorite(a)
    }

    fun changeContextFavorites(on: Boolean) { contextFavorites = on; prefs.contextFavorites = on }

    fun swipeAction(a: AppEntry) = swipeActions[a.key]
    fun setSwipeAction(a: AppEntry, action: SwipeAction?) { prefs.setSwipeAction(a.key, action); swipeActions = prefs.swipeActions() }

    fun label(a: AppEntry) = renames[a.key] ?: a.label
    fun category(a: AppEntry) =
        Categorizer.of(a.component.packageName, a.systemCategory, a.isSystem, overrides[a.key])

    fun toggleFavorite(a: AppEntry) { favorites = Lists.toggle(favorites, a.key, Prefs.MAX_FAVORITES); prefs.favorites = favorites }
    fun moveFavorite(from: Int, to: Int) { favorites = Lists.move(favorites, from, to); prefs.favorites = favorites }
    fun toggleDock(a: AppEntry) { dock = Lists.toggle(dock, a.key, Prefs.MAX_DOCK); prefs.dock = dock }
    fun moveDock(from: Int, to: Int) { dock = Lists.move(dock, from, to); prefs.dock = dock }
    fun hide(a: AppEntry) { hidden = hidden + a.key; prefs.hidden = hidden }
    fun unhide(key: String) { hidden = hidden - key; prefs.hidden = hidden }

    fun rename(a: AppEntry, name: String) {
        prefs.rename(a.key, name.takeIf { it.isNotBlank() && it != a.label })
        renames = prefs.renames()
    }

    fun setCategory(a: AppEntry, c: Category?) { prefs.setCategory(a.key, c); overrides = prefs.categoryOverrides() }
    fun changeDockWhenFolded(on: Boolean) { dockWhenFolded = on; prefs.dockWhenFolded = on }
    fun changeWidePage(p: Int) { widePage = p; prefs.widePage = p }

    fun addWidget(slot: WidgetSlot) { widgetSlots = widgetSlots + slot; prefs.widgets = widgetSlots }
    fun removeWidget(id: Int) { widgets.delete(id); widgetSlots = widgetSlots.filter { it.id != id }; prefs.widgets = widgetSlots }
    fun resizeWidget(id: Int, heightDp: Int) {
        widgetSlots = widgetSlots.map { if (it.id == id) it.copy(heightDp = heightDp.coerceIn(80, 800)) else it }
        prefs.widgets = widgetSlots
    }
    fun moveWidget(from: Int, to: Int) { widgetSlots = Lists.move(widgetSlots, from, to); prefs.widgets = widgetSlots }
}
