package de.penne.foldlauncher

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

val Fg = Color.White
val Dim = Color.White.copy(alpha = 0.35f)
val Soft = Color.White.copy(alpha = 0.75f)

@Composable
fun AppIcon(state: LauncherState, app: AppEntry, size: Dp) {
    val px = with(LocalDensity.current) { size.roundToPx() }
    val icon = remember(app.key, px) { state.apps.icon(app, px)?.asImageBitmap() }
    if (icon != null) Image(icon, null, Modifier.size(size)) else Spacer(Modifier.size(size))
}

/** Current minute, updated on the minute and whenever the screen comes back. */
@Composable
fun rememberNow(): LocalDateTime {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) { delay(60_000L - (System.currentTimeMillis() % 60_000L)); now = LocalDateTime.now() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { now = LocalDateTime.now() }
    return now
}

/** Clock, date and the next appointment. Long press opens the settings. */
@Composable
fun ClockAndInfo(now: LocalDateTime, onLongPress: () -> Unit) {
    Column(Modifier.launcherClick(onClick = {}, onLongClick = onLongPress).padding(horizontal = 24.dp, vertical = 16.dp)) {
        Text(now.format(DateTimeFormatter.ofPattern("HH:mm")), color = Fg, fontSize = 56.sp, fontWeight = FontWeight.Light)
        Text(now.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)), color = Soft, fontSize = 16.sp)
        InfoLine(now)
    }
}

@Composable
private fun InfoLine(now: LocalDateTime) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Calendar.allowed(context)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    val event = remember(now, allowed) { if (allowed) Calendar.next(context) else null }
    val text = when {
        !allowed -> "Kalender freigeben, um den nächsten Termin zu sehen"
        event == null -> "Keine Termine bis übermorgen"
        else -> Calendar.describe(event)
    }
    Text(
        text, color = if (allowed) Soft else Dim, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 6.dp).clickable {
            when {
                !allowed -> ask.launch(Manifest.permission.READ_CALENDAR)
                event != null -> Calendar.open(context, event)
            }
        },
    )
}

/** Favorites as large text, Niagara style, with a dot for notifications. Swipe right runs the swipe action. */
@Composable
fun FavoriteRow(state: LauncherState, app: AppEntry, notices: List<Notice>, onLongPress: (AppEntry) -> Unit) {
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
            .swipeRight { runSwipe(state, app, context) }
            .launcherClick(onClick = { state.apps.launch(app) }, onLongClick = { onLongPress(app) })
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Text(
            state.label(app), color = Fg, fontSize = 28.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
        )
        if (notices.isNotEmpty()) NoticeDot(Modifier.padding(start = 10.dp), notices.size)
    }
}

@Composable
fun NoticeDot(modifier: Modifier = Modifier, count: Int = 0) {
    Box(modifier.size(if (count > 1) 18.dp else 9.dp).clip(CircleShape).background(Fg), contentAlignment = Alignment.Center) {
        if (count > 1) Text(if (count > 9) "9+" else "$count", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

/** Opens what the notification points to; the launcher is in front, so starting an activity is allowed. */
fun openNotice(context: android.content.Context, n: Notice, fallback: () -> Unit) {
    val pi = n.intent ?: return fallback()
    runCatching {
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            val opts = android.app.ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            pi.send(context, 0, null, null, null, null, opts.toBundle())
        } else pi.send()
    }.onFailure { fallback() }
}

/** Tap and long press without the ripple, which looks out of place on the wallpaper. */
@Composable
fun Modifier.launcherClick(onClick: () -> Unit, onLongClick: () -> Unit): Modifier =
    combinedClickable(
        interactionSource = remember { MutableInteractionSource() }, indication = null,
        onClick = onClick, onLongClick = onLongClick,
    )
