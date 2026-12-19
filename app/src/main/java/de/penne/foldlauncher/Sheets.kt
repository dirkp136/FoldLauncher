package de.penne.foldlauncher

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Long-press menu: app shortcuts first, then favorite, dock, rename, category, hide, info, uninstall. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppMenu(state: LauncherState, app: AppEntry, onDismiss: () -> Unit, onRename: () -> Unit, onCategory: () -> Unit) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { 24.dp.roundToPx() }
    val shortcuts = remember(app.key) { state.apps.shortcutsOf(app).take(5) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                AppIcon(state, app, 32.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(state.label(app), fontSize = 20.sp, fontWeight = FontWeight.Medium)
                    Text(state.category(app).title, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            shortcuts.forEach { s ->
                val icon = remember(s.id) { state.apps.shortcutIcon(s, px)?.asImageBitmap() }
                TextButton(onClick = { state.apps.launch(s); onDismiss() }, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    if (icon != null) Image(icon, null, Modifier.size(24.dp)) else Spacer(Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Text((s.shortLabel ?: s.longLabel ?: s.id).toString(), fontSize = 16.sp, modifier = Modifier.fillMaxWidth())
                }
            }
            if (shortcuts.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 4.dp))

            val fav = app.key in state.favorites
            when {
                fav -> MenuItem("Aus Favoriten entfernen", onDismiss) { state.toggleFavorite(app) }
                state.favorites.size < Prefs.MAX_FAVORITES -> MenuItem("Zu Favoriten", onDismiss) { state.toggleFavorite(app) }
                else -> MenuItem("Favoriten voll (max. ${Prefs.MAX_FAVORITES})", onDismiss, enabled = false) {}
            }
            val docked = app.key in state.dock
            when {
                docked -> MenuItem("Aus dem Dock", onDismiss) { state.toggleDock(app) }
                state.dock.size < Prefs.MAX_DOCK -> MenuItem("Ins Dock", onDismiss) { state.toggleDock(app) }
                else -> MenuItem("Dock voll (max. ${Prefs.MAX_DOCK})", onDismiss, enabled = false) {}
            }
            MenuItem("Umbenennen", onDismiss, action = onRename)
            MenuItem("Kategorie ändern", onDismiss, action = onCategory)
            MenuItem("Ausblenden", onDismiss) { state.hide(app) }
            MenuItem("App-Info", onDismiss) { state.apps.openInfo(app) }
            MenuItem("Deinstallieren", onDismiss) {
                context.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.component.packageName)))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun RenameDialog(current: String, original: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Umbenennen") },
        text = { OutlinedTextField(text, { text = it }, singleLine = true, supportingText = { Text("Original: $original") }) },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Speichern") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryPicker(state: LauncherState, app: AppEntry, onDismiss: () -> Unit) {
    val current = state.category(app)
    val automatic = Categorizer.of(app.component.packageName, app.systemCategory, app.isSystem)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text("Kategorie für ${state.label(app)}", fontSize = 18.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        LazyColumn {
            item { MenuItem("Automatisch (${automatic.title})", onDismiss) { state.setCategory(app, null) } }
            items(Category.entries) { c ->
                MenuItem((if (c == current) "✓ " else "") + c.title, onDismiss) { state.setCategory(app, c) }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

/** Settings: dock when folded, hidden apps, default home app. Opened by long press on the clock. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(state: LauncherState, all: List<AppEntry>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val hiddenApps = all.filter { it.key in state.hidden }.sortedBy { state.label(it).lowercase() }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text("Einstellungen", fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                Text("Dock auch zugeklappt zeigen", fontSize = 16.sp, modifier = Modifier.weight(1f))
                Switch(checked = state.dockWhenFolded, onCheckedChange = state::changeDockWhenFolded)
            }
            MenuItem("Standard-Startbildschirm wählen", onDismiss) {
                context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            MenuItem("Hintergrundbild ändern", onDismiss) {
                runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Hintergrund")) }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text(
                if (hiddenApps.isEmpty()) "Keine ausgeblendeten Apps" else "Ausgeblendet (antippen zum Einblenden)",
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            hiddenApps.forEach { app ->
                TextButton(onClick = { state.unhide(app.key) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    AppIcon(state, app, 24.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(state.label(app), fontSize = 16.sp, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
