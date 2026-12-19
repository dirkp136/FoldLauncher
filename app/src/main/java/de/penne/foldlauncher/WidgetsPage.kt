package de.penne.foldlauncher

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.Bundle
import android.util.SizeF
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap

/** Widget page: any installed widget, stacked vertically, height adjustable in 40 dp steps. */
@Composable
fun WidgetsPage(state: LauncherState, configure: (Int, (Boolean) -> Unit) -> Unit) {
    val density = LocalDensity.current.density
    var picking by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pair<Int, AppWidgetProviderInfo>?>(null) }
    var menuFor by remember { mutableStateOf<Int?>(null) }

    fun place(id: Int, info: AppWidgetProviderInfo) {
        val done = { ok: Boolean ->
            if (ok) state.addWidget(WidgetSlot(id, Widgets.defaultHeightDp(info, density))) else state.widgets.delete(id)
        }
        if (info.configure != null) configure(id, done) else done(true)
    }

    val bind = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val (id, info) = pending ?: return@rememberLauncherForActivityResult
        pending = null
        if (r.resultCode == Activity.RESULT_OK) place(id, info) else state.widgets.delete(id)
    }

    fun add(info: AppWidgetProviderInfo) {
        val id = state.widgets.allocate()
        if (state.widgets.bindIfAllowed(id, info.provider, info.profile)) place(id, info)
        else {
            pending = id to info
            bind.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
            )
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(state.widgetSlots, key = { _, s -> s.id }) { _, slot ->
            Column {
                WidgetView(state, slot)
                Text(
                    "•••", color = Dim, fontSize = 14.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                        .launcherClick(onClick = { menuFor = slot.id }, onLongClick = { menuFor = slot.id })
                        .padding(horizontal = 24.dp, vertical = 4.dp),
                )
            }
        }
        item(key = "add") {
            TextButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                Text("+ Widget hinzufügen", color = Soft, fontSize = 16.sp)
            }
        }
    }

    if (picking) WidgetPicker(state, onDismiss = { picking = false }, onPick = { picking = false; add(it) })
    menuFor?.let { id ->
        val index = state.widgetSlots.indexOfFirst { it.id == id }
        val slot = state.widgetSlots.getOrNull(index)
        if (slot != null) WidgetMenu(
            onDismiss = { menuFor = null },
            onBigger = { state.resizeWidget(id, slot.heightDp + 40) },
            onSmaller = { state.resizeWidget(id, slot.heightDp - 40) },
            onUp = { state.moveWidget(index, index - 1) },
            onDown = { state.moveWidget(index, index + 1) },
            onRemove = { state.removeWidget(id) },
        )
    }
}

@Composable
private fun WidgetView(state: LauncherState, slot: WidgetSlot) {
    val density = LocalDensity.current.density
    AndroidView(
        factory = { ctx -> state.widgets.createView(slot.id) ?: android.widget.TextView(ctx).apply { text = "Widget nicht verfügbar" } },
        modifier = Modifier.fillMaxWidth().height(slot.heightDp.dp).clip(RoundedCornerShape(20.dp))
            .onSizeChanged { size ->
                (state.widgets.createdViews[slot.id])?.updateAppWidgetSize(
                    Bundle(), listOf(SizeF(size.width / density, size.height / density))
                )
            },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetPicker(state: LauncherState, onDismiss: () -> Unit, onPick: (AppWidgetProviderInfo) -> Unit) {
    val context = LocalContext.current
    val pm = context.packageManager
    val byApp = remember { state.widgets.providers().groupBy { it.provider.packageName } }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text("Widget wählen", fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 560.dp)) {
            byApp.forEach { (pkg, infos) ->
                val appLabel = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
                item(key = "a:$pkg") {
                    Text(appLabel, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 24.dp, top = 12.dp))
                }
                items(infos, key = { "w:" + it.provider.flattenToShortString() + it.profile.hashCode() }) { info ->
                    val icon = remember(info) { runCatching { info.loadIcon(context, 0)?.toBitmap(96, 96)?.asImageBitmap() }.getOrNull() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().launcherClick(onClick = { onPick(info) }, onLongClick = {})
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                    ) {
                        if (icon != null) Image(icon, null, Modifier.size(32.dp)) else Spacer(Modifier.size(32.dp))
                        Spacer(Modifier.width(16.dp))
                        val cells = "${(info.minWidth / context.resources.displayMetrics.density).toInt()}×${(info.minHeight / context.resources.displayMetrics.density).toInt()} dp"
                        Column {
                            Text(info.loadLabel(pm), fontSize = 16.sp)
                            Text(cells, fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetMenu(onDismiss: () -> Unit, onBigger: () -> Unit, onSmaller: () -> Unit, onUp: () -> Unit, onDown: () -> Unit, onRemove: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        MenuItem("Höher", onDismiss, action = onBigger)
        MenuItem("Niedriger", onDismiss, action = onSmaller)
        MenuItem("Nach oben", onDismiss, action = onUp)
        MenuItem("Nach unten", onDismiss, action = onDown)
        MenuItem("Entfernen", onDismiss, action = onRemove)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun MenuItem(text: String, onDismiss: () -> Unit, enabled: Boolean = true, action: () -> Unit) {
    TextButton(onClick = { action(); onDismiss() }, enabled = enabled, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Text(text, fontSize = 16.sp, modifier = Modifier.fillMaxWidth())
    }
}
