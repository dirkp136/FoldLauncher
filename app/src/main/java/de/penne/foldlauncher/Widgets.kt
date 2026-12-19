package de.penne.foldlauncher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.UserHandle

/** Thin wrapper around AppWidgetHost for the widget page. */
class Widgets(private val context: Context) {
    val manager: AppWidgetManager = AppWidgetManager.getInstance(context)
    val host = AppWidgetHost(context, HOST_ID)

    fun providers(): List<AppWidgetProviderInfo> =
        manager.installedProviders.sortedBy { it.loadLabel(context.packageManager).lowercase() }

    fun allocate(): Int = host.allocateAppWidgetId()

    /** True if the system lets us bind without asking; otherwise the bind dialog has to be shown. */
    fun bindIfAllowed(id: Int, provider: ComponentName, user: UserHandle?): Boolean =
        runCatching {
            if (user != null) manager.bindAppWidgetIdIfAllowed(id, user, provider, null)
            else manager.bindAppWidgetIdIfAllowed(id, provider)
        }.getOrDefault(false)

    fun info(id: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(id)

    /** Views created so far, to report their size back to the provider. */
    val createdViews = HashMap<Int, AppWidgetHostView>()

    fun createView(id: Int): AppWidgetHostView? {
        val info = info(id) ?: return null
        return host.createView(context.applicationContext, id, info).also { createdViews[id] = it }
    }

    fun delete(id: Int) {
        createdViews.remove(id)
        host.deleteAppWidgetId(id)
    }

    /** Ids the host holds that are not placed anywhere (e.g. after a cancelled bind), freed on start. */
    fun cleanUp(placed: Set<Int>) = host.appWidgetIds.filter { it !in placed }.forEach { host.deleteAppWidgetId(it) }

    companion object {
        const val HOST_ID = 4711

        /** Starting height in dp from the provider's minimum, rounded to a 40 dp grid. */
        fun defaultHeightDp(info: AppWidgetProviderInfo, density: Float): Int {
            val dp = (info.minHeight / density).toInt().coerceAtLeast(80)
            return ((dp + 39) / 40) * 40
        }
    }
}
