package de.penne.foldlauncher

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.os.UserHandle
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** All launchable apps of all visible profiles, kept current via LauncherApps.Callback. */
class Apps(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    val privateSpace = PrivateSpace(context)
    private val _all = MutableStateFlow<List<AppEntry>>(emptyList())
    val all: StateFlow<List<AppEntry>> = _all
    private val icons = HashMap<String, Bitmap>()
    private var shortcutCache: List<ShortcutInfo>? = null

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = reload()
        override fun onPackageAdded(packageName: String, user: UserHandle) = reload()
        override fun onPackageChanged(packageName: String, user: UserHandle) = reload()
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
        override fun onShortcutsChanged(packageName: String, shortcuts: MutableList<ShortcutInfo>, user: UserHandle) {
            shortcutCache = null
        }
    }

    fun start() {
        launcherApps.registerCallback(callback)
        reload()
    }

    fun stop() = launcherApps.unregisterCallback(callback)

    fun reload() {
        icons.clear()
        shortcutCache = null
        val own = context.packageName
        _all.value = launcherApps.profiles.flatMap { user ->
            val private = privateSpace.isPrivate(user)
            launcherApps.getActivityList(null, user).map {
                val ai = it.applicationInfo
                AppEntry(
                    key = "${it.componentName.flattenToShortString()}@${user.hashCode()}",
                    label = it.label.toString(),
                    component = it.componentName,
                    user = user,
                    systemCategory = ai.category,
                    isSystem = ai.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                    isPrivate = private,
                )
            }
        }.filter { it.component.packageName != own }
    }

    /** Badged icon (work profile marker included), cached per size until the next reload. */
    fun icon(app: AppEntry, sizePx: Int): Bitmap? = icons.getOrPut("${app.key}#$sizePx") {
        val user = app.user ?: return null
        val info = launcherApps.getActivityList(app.component.packageName, user)
            .firstOrNull { it.componentName == app.component } ?: return null
        info.getBadgedIcon(0).toBitmap(sizePx, sizePx)
    }

    fun shortcutIcon(s: ShortcutInfo, sizePx: Int): Bitmap? = icons.getOrPut("sc:${s.`package`}/${s.id}#$sizePx") {
        runCatching { launcherApps.getShortcutBadgedIconDrawable(s, 0)?.toBitmap(sizePx, sizePx) }.getOrNull() ?: return null
    }

    fun launch(app: AppEntry) {
        val user = app.user ?: return
        runCatching { launcherApps.startMainActivity(app.component, user, null, null) }
    }

    fun openInfo(app: AppEntry) {
        val user = app.user ?: return
        runCatching { launcherApps.startAppDetailsActivity(app.component, user, null, null) }
    }

    /** App shortcuts (static, dynamic, pinned). Only available while this app is the default home app. */
    fun shortcuts(): List<ShortcutInfo> = shortcutCache ?: run {
        val list = if (!runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)) emptyList()
        else {
            val q = LauncherApps.ShortcutQuery().setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
            )
            launcherApps.profiles.flatMap { u -> runCatching { launcherApps.getShortcuts(q, u) }.getOrNull().orEmpty() }
                .filter { it.isEnabled }
        }
        list.also { shortcutCache = it }
    }

    fun shortcutsOf(app: AppEntry): List<ShortcutInfo> =
        shortcuts().filter { it.`package` == app.component.packageName && it.userHandle == app.user }.sortedBy { it.rank }

    fun launch(s: ShortcutInfo) {
        runCatching { launcherApps.startShortcut(s, null, null) }
    }
}
