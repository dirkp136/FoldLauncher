package de.penne.foldlauncher

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A system settings page that search can open; [words] are extra search terms. */
data class SettingEntry(val title: String, val action: String, val words: List<String> = emptyList())

val settingEntries = listOf(
    SettingEntry("WLAN", Settings.ACTION_WIFI_SETTINGS, listOf("wifi", "wlan", "internet")),
    SettingEntry("Bluetooth", Settings.ACTION_BLUETOOTH_SETTINGS, listOf("kopfhörer", "buds")),
    SettingEntry("Verbindungen", Settings.ACTION_WIRELESS_SETTINGS, listOf("mobilfunk", "flugmodus", "hotspot", "daten")),
    SettingEntry("NFC und Bezahlen", Settings.ACTION_NFC_SETTINGS, listOf("nfc", "kontaktlos", "wallet")),
    SettingEntry("Anzeige", Settings.ACTION_DISPLAY_SETTINGS, listOf("helligkeit", "display", "dunkelmodus", "bildschirm")),
    SettingEntry("Töne und Vibration", Settings.ACTION_SOUND_SETTINGS, listOf("ton", "lautstärke", "klingelton", "vibration")),
    SettingEntry("Benachrichtigungen", "android.settings.ALL_APPS_NOTIFICATION_SETTINGS", listOf("mitteilungen")),
    SettingEntry("Akku", Intent.ACTION_POWER_USAGE_SUMMARY, listOf("batterie", "energie", "laden")),
    SettingEntry("Apps", Settings.ACTION_APPLICATION_SETTINGS, listOf("anwendungen")),
    SettingEntry("Standard-Apps", Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, listOf("startbildschirm", "launcher", "browser")),
    SettingEntry("Standort", Settings.ACTION_LOCATION_SOURCE_SETTINGS, listOf("gps", "ortung")),
    SettingEntry("Datenschutz", Settings.ACTION_PRIVACY_SETTINGS, listOf("berechtigungen", "privacy")),
    SettingEntry("Sicherheit", Settings.ACTION_SECURITY_SETTINGS, listOf("sperrbildschirm", "fingerabdruck", "pin")),
    SettingEntry("Speicher", Settings.ACTION_INTERNAL_STORAGE_SETTINGS, listOf("speicherplatz", "storage")),
    SettingEntry("Konten und Sicherung", Settings.ACTION_SYNC_SETTINGS, listOf("konto", "sync", "backup")),
    SettingEntry("Datum und Uhrzeit", Settings.ACTION_DATE_SETTINGS, listOf("zeit", "zeitzone")),
    SettingEntry("Sprache und Tastatur", Settings.ACTION_LOCALE_SETTINGS, listOf("sprache", "tastatur")),
    SettingEntry("Barrierefreiheit", Settings.ACTION_ACCESSIBILITY_SETTINGS, listOf("bedienungshilfen")),
    SettingEntry("Entwickleroptionen", Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, listOf("entwickler", "usb debugging")),
    SettingEntry("Einstellungen", Settings.ACTION_SETTINGS, listOf("settings", "system")),
)

sealed interface Hit {
    data class App(val app: AppEntry) : Hit
    data class Shortcut(val info: ShortcutInfo) : Hit
    data class Setting(val entry: SettingEntry) : Hit
}

/** Apps first (max 8), then app shortcuts (max 5), then settings pages (max 4). */
fun searchHits(state: LauncherState, visible: List<AppEntry>, query: String): List<Hit> {
    if (query.isBlank()) return emptyList()
    val apps = Search.rank(visible, query, state::label).take(8).map { Hit.App(it) }
    val shortcuts = Search.rank(state.apps.shortcuts(), query) { (it.shortLabel ?: it.longLabel ?: "").toString() }
        .take(5).map { Hit.Shortcut(it) }
    val settings = settingEntries
        .map { e -> e to (listOf(e.title) + e.words).maxOf { Search.score(it, query) } }
        .filter { it.second > 0 }.sortedByDescending { it.second }.take(4).map { Hit.Setting(it.first) }
    return apps + shortcuts + settings
}

fun open(context: Context, state: LauncherState, hit: Hit) = when (hit) {
    is Hit.App -> state.apps.launch(hit.app)
    is Hit.Shortcut -> state.apps.launch(hit.info)
    is Hit.Setting -> runCatching { context.startActivity(Intent(hit.entry.action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.let {}
}

@Composable
fun SearchResults(state: LauncherState, hits: List<Hit>, onLongPress: (AppEntry) -> Unit, onOpened: () -> Unit) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { 36.dp.roundToPx() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 16.dp)) {
        if (hits.isEmpty()) item { Text("Nichts gefunden", color = Dim, fontSize = 16.sp, modifier = Modifier.padding(24.dp)) }
        items(hits) { hit ->
            when (hit) {
                is Hit.App -> AppRow(state, hit.app, null, emptyList(), onLongPress)
                else -> {
                    val (title, sub) = when (hit) {
                        is Hit.Shortcut -> (hit.info.shortLabel ?: hit.info.longLabel ?: "").toString() to
                            (state.apps.all.value.firstOrNull { it.component.packageName == hit.info.`package` }?.let(state::label) ?: hit.info.`package`)
                        is Hit.Setting -> hit.entry.title to "Einstellungen"
                        else -> "" to ""
                    }
                    val icon = remember(hit) { (hit as? Hit.Shortcut)?.let { state.apps.shortcutIcon(it.info, px)?.asImageBitmap() } }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                            .launcherClick(onClick = { open(context, state, hit); onOpened() }, onLongClick = {})
                            .padding(horizontal = 24.dp, vertical = 6.dp),
                    ) {
                        if (icon != null) Image(icon, null, Modifier.size(36.dp))
                        else Text("⚙", color = Soft, fontSize = 24.sp, modifier = Modifier.width(36.dp))
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(title, color = Fg, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(sub, color = Dim, fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** Search field at the bottom; the keyboard only opens on tap. Enter opens the first hit. */
@Composable
fun SearchBar(query: String, onQuery: (String) -> Unit, onGo: () -> Unit, focus: FocusRequester) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text("Apps, Kurzbefehle, Einstellungen", color = Dim, fontSize = 16.sp)
            BasicTextField(
                value = query, onValueChange = onQuery, singleLine = true,
                textStyle = TextStyle(color = Fg, fontSize = 16.sp), cursorBrush = SolidColor(Fg),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onGo() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        if (query.isNotEmpty()) {
            Text("×", color = Soft, fontSize = 22.sp, modifier = Modifier.launcherClick(onClick = { onQuery("") }, onLongClick = {}).padding(start = 12.dp))
        }
    }
}
