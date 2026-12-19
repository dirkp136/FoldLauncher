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
    /** Long press on a widget enters the edit mode; set by the home screen. */
    var onWidgetLongPress: (Int) -> Unit = {}

    val host = object : AppWidgetHost(context, HOST_ID) {
        override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView =
            LongPressHostView(context) { onWidgetLongPress(appWidgetId) }
    }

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
    }
}

/**
 * Host view that reports a long press without breaking the widget's own taps and scrolling: the press is
 * watched in onInterceptTouchEvent and only taken over once the long-press time has passed without movement.
 */
class LongPressHostView(context: Context, private val onLongPress: () -> Unit) : AppWidgetHostView(context) {
    private val slop = android.view.ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var fired = false
    private val check = Runnable { fired = true; performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); onLongPress() }

    override fun onInterceptTouchEvent(ev: android.view.MotionEvent): Boolean {
        when (ev.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                downX = ev.x; downY = ev.y; fired = false
                postDelayed(check, android.view.ViewConfiguration.getLongPressTimeout().toLong())
            }
            android.view.MotionEvent.ACTION_MOVE ->
                if (kotlin.math.abs(ev.x - downX) > slop || kotlin.math.abs(ev.y - downY) > slop) removeCallbacks(check)
            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> removeCallbacks(check)
        }
        return fired
    }

    override fun onTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (fired) {
            if (ev.actionMasked == android.view.MotionEvent.ACTION_UP || ev.actionMasked == android.view.MotionEvent.ACTION_CANCEL) fired = false
            return true
        }
        return super.onTouchEvent(ev)
    }
}
