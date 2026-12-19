package de.penne.foldlauncher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.os.Build
import android.os.UserHandle
import android.os.UserManager

/**
 * Android's private space (Android 15+). Visible to a launcher only if it is the default home app and
 * holds ACCESS_HIDDEN_PROFILES. Samsung's Secure Folder is a different mechanism and stays a normal app.
 */
class PrivateSpace(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)

    fun isPrivate(user: UserHandle?): Boolean {
        if (user == null || Build.VERSION.SDK_INT < 35) return false
        return runCatching { launcherApps.getLauncherUserInfo(user)?.userType == UserManager.USER_TYPE_PROFILE_PRIVATE }.getOrDefault(false)
    }

    fun profile(): UserHandle? = launcherApps.profiles.firstOrNull(::isPrivate)

    fun isLocked(user: UserHandle) = runCatching { userManager.isQuietModeEnabled(user) }.getOrDefault(true)

    /** Unlocking asks for the private space's lock; the result arrives as a profile broadcast. */
    fun setLocked(user: UserHandle, locked: Boolean) {
        runCatching { userManager.requestQuietModeEnabled(locked, user) }
    }

    /** Calls [onChange] when a profile is locked, unlocked, added or removed. */
    fun register(onChange: () -> Unit): BroadcastReceiver {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = onChange()
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_PROFILE_ADDED)
            addAction(Intent.ACTION_PROFILE_REMOVED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
        }
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        return receiver
    }
}
