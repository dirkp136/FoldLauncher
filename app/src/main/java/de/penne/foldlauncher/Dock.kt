package de.penne.foldlauncher

import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val ItemSize = 52.dp
private val IconSize = 44.dp

/**
 * Vertical dock on the right edge, after the dock of the iPhone Duo but with up to [Prefs.MAX_DOCK] apps.
 * Tap opens, long press and drag reorders, long press without moving opens the app menu.
 */
@Composable
fun VerticalDock(state: LauncherState, apps: List<AppEntry>, notices: Map<String, List<Notice>>, onLongPress: (AppEntry) -> Unit) {
    val view = LocalView.current
    val context = LocalContext.current
    val itemPx = with(LocalDensity.current) { ItemSize.toPx() }
    var dragging by remember { mutableStateOf(-1) }
    var dragOffset by remember { mutableStateOf(0f) }

    Box(Modifier.fillMaxHeight().width(ItemSize + 20.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp),
            modifier = Modifier.clip(RoundedCornerShape(28.dp)).background(Color.White.copy(alpha = 0.14f)).padding(vertical = 8.dp),
        ) {
            if (apps.isEmpty()) {
                Box(
                    Modifier.size(ItemSize).pointerInput(Unit) {
                        detectTapGestures {
                            Toast.makeText(context, "Langer Druck auf eine App › Ins Dock", Toast.LENGTH_SHORT).show()
                        }
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+", color = Dim, fontSize = 24.sp, modifier = Modifier.clip(CircleShape))
                }
            }
            apps.forEachIndexed { i, app ->
                val lifted = i == dragging
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(ItemSize)
                        .graphicsLayer {
                            translationY = if (lifted) dragOffset else 0f
                            scaleX = if (lifted) 1.15f else 1f; scaleY = scaleX
                        }
                        .pointerInput(app.key) { detectTapGestures(onTap = { state.apps.launch(app) }, onLongPress = {}) }
                        .pointerInput(app.key, apps.size) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    dragging = i; dragOffset = 0f
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                },
                                onDrag = { change, amount -> change.consume(); dragOffset += amount.y },
                                onDragEnd = {
                                    val steps = (dragOffset / itemPx).roundToInt()
                                    if (steps == 0) onLongPress(app) else state.moveDock(i, i + steps)
                                    dragging = -1; dragOffset = 0f
                                },
                                onDragCancel = { dragging = -1; dragOffset = 0f },
                            )
                        },
                ) {
                    AppIcon(state, app, IconSize)
                    if (notices[app.noticeKey].orEmpty().isNotEmpty()) NoticeDot(Modifier.align(Alignment.TopEnd).padding(2.dp))
                }
            }
        }
    }
}
