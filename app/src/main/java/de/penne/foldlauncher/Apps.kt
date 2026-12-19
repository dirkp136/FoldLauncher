package de.penne.foldlauncher

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.os.UserHandle
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** All launchable apps of all visible profiles, kept current via LauncherApps.Callback. */
class Apps(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val _all = MutableStateFlow<List<AppEntry>>(emptyList())
    val all: StateFlow<List<AppEntry>> = _all
    private val icons = HashMap<String, Bitmap>()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = reload()
        override fun onPackageAdded(packageName: String, user: UserHandle) = reload()
        override fun onPackageChanged(packageName: String, user: UserHandle) = reload()
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
    }

    fun start() {
        launcherApps.registerCallback(callback)
        reload()
    }

    fun stop() = launcherApps.unregisterCallback(callback)

    fun reload() {
        icons.clear()
        val own = context.packageName
        _all.value = launcherApps.profiles.flatMap { user ->
            launcherApps.getActivityList(null, user).map {
                AppEntry(
                    key = "${it.componentName.flattenToShortString()}@${user.hashCode()}",
                    label = it.label.toString(),
                    component = it.componentName,
                    user = user,
                )
            }
        }.filter { it.component.packageName != own }
    }

    /** Badged icon (work profile marker included), cached until the next reload. */
    fun icon(app: AppEntry, sizePx: Int): Bitmap? = icons.getOrPut(app.key) {
        val user = app.user ?: return null
        val info = launcherApps.getActivityList(app.component.packageName, user)
            .firstOrNull { it.componentName == app.component } ?: return null
        info.getBadgedIcon(0).toBitmap(sizePx, sizePx)
    }

    fun launch(app: AppEntry) {
        val user = app.user ?: return
        runCatching { launcherApps.startMainActivity(app.component, user, null, null) }
    }

    fun openInfo(app: AppEntry) {
        val user = app.user ?: return
        runCatching { launcherApps.startAppDetailsActivity(app.component, user, null, null) }
    }
}
