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
fun WidgetsPage(state: LauncherState, configure: (Int, (Boolean) -> Unit) -> Unit, header: (@Composable () -> Unit)? = null) {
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
        if (header != null) item(key = "header") { Box(Modifier.offset(x = (-16).dp)) { header() } }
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

/** One app that offers widgets. */
private data class WidgetApp(val pkg: String, val label: String, val widgets: List<AppWidgetProviderInfo>)

/**
 * Compact picker: first the apps (one line each, with the number of widgets), then the widgets of the
 * chosen app. Apps with a single widget add it directly. The search field filters apps and widgets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetPicker(state: LauncherState, onDismiss: () -> Unit, onPick: (AppWidgetProviderInfo) -> Unit) {
    val context = LocalContext.current
    val pm = context.packageManager
    val density = context.resources.displayMetrics.density
    val apps = remember {
        state.widgets.providers().groupBy { it.provider.packageName }.map { (pkg, infos) ->
            WidgetApp(pkg, runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg), infos)
        }.sortedBy { Search.normalize(it.label) }
    }
    var open by remember { mutableStateOf<WidgetApp?>(null) }
    var query by remember { mutableStateOf("") }
    fun name(i: AppWidgetProviderInfo) = i.loadLabel(pm).toString()
    fun size(i: AppWidgetProviderInfo) = "${(i.minWidth / density).toInt()} × ${(i.minHeight / density).toInt()} dp"

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 600.dp)) {
            val app = open
            if (app == null) {
                OutlinedTextField(
                    query, { query = it }, singleLine = true, placeholder = { Text("App oder Widget suchen") },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().launcherClick(onClick = { open = null }, onLongClick = {}).padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text("‹", fontSize = 24.sp, modifier = Modifier.padding(end = 12.dp))
                    Text(app.label, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                }
            }
            LazyColumn(Modifier.fillMaxWidth()) {
                when {
                    app != null -> items(app.widgets, key = { "w:" + it.provider.flattenToShortString() }) { info ->
                        PickerRow(icon = { WidgetAppIcon(pm, app.pkg) }, title = name(info), sub = size(info)) { onPick(info) }
                    }
                    query.isNotBlank() -> {
                        val hits = apps.flatMap { a -> a.widgets.map { a to it } }
                            .map { (a, w) -> Triple(a, w, maxOf(Search.score(name(w), query), Search.score(a.label, query))) }
                            .filter { it.third > 0 }.sortedByDescending { it.third }
                        items(hits, key = { "s:" + it.second.provider.flattenToShortString() }) { (a, w, _) ->
                            PickerRow(icon = { WidgetAppIcon(pm, a.pkg) }, title = name(w), sub = a.label + " · " + size(w)) { onPick(w) }
                        }
                        if (hits.isEmpty()) item { Text("Nichts gefunden", color = Color.Gray, modifier = Modifier.padding(24.dp)) }
                    }
                    else -> items(apps, key = { "a:" + it.pkg }) { a ->
                        val one = a.widgets.singleOrNull()
                        PickerRow(
                            icon = { WidgetAppIcon(pm, a.pkg) }, title = a.label,
                            sub = if (one != null) name(one) else "${a.widgets.size} Widgets",
                            trailing = if (one == null) "›" else "+",
                        ) { if (one != null) onPick(one) else open = a }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun WidgetAppIcon(pm: android.content.pm.PackageManager, pkg: String) {
    val icon = remember(pkg) { runCatching { pm.getApplicationIcon(pkg).toBitmap(72, 72).asImageBitmap() }.getOrNull() }
    if (icon != null) Image(icon, null, Modifier.size(28.dp)) else Spacer(Modifier.size(28.dp))
}

@Composable
private fun PickerRow(icon: @Composable () -> Unit, title: String, sub: String, trailing: String = "+", onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().launcherClick(onClick = onClick, onLongClick = {}).padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        icon()
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(sub, fontSize = 12.sp, color = Color.Gray, maxLines = 1)
        }
        Text(trailing, fontSize = 20.sp, color = Color.Gray)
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
