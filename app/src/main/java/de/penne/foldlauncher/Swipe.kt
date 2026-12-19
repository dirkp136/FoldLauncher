package de.penne.foldlauncher

import android.content.Intent
import android.content.pm.ShortcutInfo
import android.os.Process
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** What a swipe to the right on an app does. Stored as "none", "split" or "sc:<shortcut id>". */
sealed interface SwipeAction {
    data object None : SwipeAction
    data object Split : SwipeAction
    data class Shortcut(val id: String) : SwipeAction

    fun format() = when (this) { None -> "none"; Split -> "split"; is Shortcut -> "sc:$id" }

    companion object {
        fun parse(s: String?): SwipeAction? = when {
            s == null -> null
            s == "none" -> None
            s == "split" -> Split
            s.startsWith("sc:") -> Shortcut(s.removePrefix("sc:"))
            else -> null
        }

        /** Not set: the app's first shortcut if it has one, else nothing. */
        fun effective(stored: SwipeAction?, firstShortcutId: String?): SwipeAction =
            stored ?: firstShortcutId?.let { Shortcut(it) } ?: None
    }
}

fun describe(action: SwipeAction, shortcuts: List<ShortcutInfo>): String = when (action) {
    SwipeAction.None -> "nichts"
    SwipeAction.Split -> "im geteilten Bildschirm öffnen"
    is SwipeAction.Shortcut -> shortcuts.firstOrNull { it.id == action.id }?.let { (it.shortLabel ?: it.longLabel ?: it.id).toString() } ?: "Kurzbefehl fehlt"
}

/** Runs the swipe action of [app]. Split screen only works for apps of the main profile. */
fun runSwipe(state: LauncherState, app: AppEntry, context: android.content.Context) {
    val shortcuts = state.apps.shortcutsOf(app)
    when (val a = SwipeAction.effective(state.swipeAction(app), shortcuts.firstOrNull()?.id)) {
        SwipeAction.None -> Unit
        SwipeAction.Split -> {
            if (app.user == null || app.user == Process.myUserHandle()) runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app.component)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                )
            } else state.apps.launch(app)
        }
        is SwipeAction.Shortcut -> shortcuts.firstOrNull { it.id == a.id }?.let(state.apps::launch)
    }
}

/**
 * Swipe to the right past 72 dp triggers [onSwipe]. Only rightward drags are consumed, so a swipe to the
 * left still reaches the pager.
 */
@Composable
fun Modifier.swipeRight(onSwipe: () -> Unit): Modifier {
    val view = LocalView.current
    val slop = LocalViewConfiguration.current.touchSlop
    var offset by remember { mutableStateOf(0f) }
    val threshold = with(androidx.compose.ui.platform.LocalDensity.current) { 72.dp.toPx() }
    return this
        .graphicsLayer { translationX = offset.coerceIn(0f, threshold * 1.3f) }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val id = awaitRightwardSlop(down.id, slop) ?: return@awaitEachGesture
                var armed = false
                horizontalDrag(id) { change ->
                    offset = (offset + change.positionChange().x).coerceAtLeast(0f)
                    change.consume()
                    if (!armed && offset >= threshold) { armed = true; view.performHapticFeedback(HapticFeedbackConstants.CONFIRM) }
                    if (armed && offset < threshold) armed = false
                }
                if (armed) onSwipe()
                offset = 0f
            }
        }
}

/** Waits until the pointer has moved past the slop; returns it only if that movement is mainly to the right. */
private suspend fun AwaitPointerEventScope.awaitRightwardSlop(id: PointerId, slop: Float): PointerId? {
    var dx = 0f; var dy = 0f
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: return null
        if (!change.pressed || change.isConsumed) return null
        val d = change.positionChange()
        dx += d.x; dy += d.y
        if (abs(dx) > slop || abs(dy) > slop) {
            return if (dx > 0 && abs(dx) > abs(dy) * 1.5f) { change.consume(); id } else null
        }
    }
}
