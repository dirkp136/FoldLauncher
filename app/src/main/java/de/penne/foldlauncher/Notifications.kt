package de.penne.foldlauncher

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** One notification as the list shows it. */
data class Notice(val key: String, val title: String, val text: String, val time: Long, val intent: PendingIntent?) {
    val line get() = listOf(title, text).filter { it.isNotBlank() }.joinToString(": ")
}

/** Current notifications per app ("package@user"), newest first. Filled by [NotificationService]. */
object NotificationStore {
    private val _byApp = MutableStateFlow<Map<String, List<Notice>>>(emptyMap())
    val byApp: StateFlow<Map<String, List<Notice>>> = _byApp

    fun appKey(pkg: String, userHash: Int) = "$pkg@$userHash"

    internal fun set(map: Map<String, List<Notice>>) { _byApp.value = map }

    fun allowed(context: Context) = context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    fun openSettings(context: Context) {
        val intent = android.content.Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, ComponentName(context, NotificationService::class.java).flattenToString())
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            context.startActivity(android.content.Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Ongoing notifications (music, navigation, downloads) and group summaries are left out. */
    fun relevant(ongoing: Boolean, groupSummary: Boolean) = !ongoing && !groupSummary
}

/** Reads the notifications for dots and previews in the list. Needs the user's approval in the system settings. */
class NotificationService : NotificationListenerService() {
    override fun onListenerConnected() = refresh()
    override fun onListenerDisconnected() = NotificationStore.set(emptyMap())
    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()

    private fun refresh() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        NotificationStore.set(
            active.filter {
                NotificationStore.relevant(it.isOngoing, it.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0)
            }.groupBy { NotificationStore.appKey(it.packageName, it.user.hashCode()) }
                .mapValues { (_, list) ->
                    list.sortedByDescending { it.postTime }.map {
                        val ex = it.notification.extras
                        Notice(
                            key = it.key,
                            title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
                            text = (ex.getCharSequence(Notification.EXTRA_TEXT) ?: ex.getCharSequence(Notification.EXTRA_BIG_TEXT))?.toString().orEmpty(),
                            time = it.postTime,
                            intent = it.notification.contentIntent,
                        )
                    }
                }
        )
    }
}
