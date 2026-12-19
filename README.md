# FoldLauncher

Eigener Android-Launcher für das Galaxy Z Fold 8 (Kotlin, Jetpack Compose), als Mischung aus Niagara
(schlanke Liste, Buchstabenleiste) und Smart Launcher (automatische Kategorien, Widget-Seite).
Zugeklappt eine Liste für eine Hand, aufgeklappt zwei Spalten mit vertikalem Dock am rechten Rand.
Konzept und MVP-Umfang stehen in Notion („Fold-Launcher – Konzept und MVP“).

## Stand

Schritt 1 von 4: Grundgerüst und Liste. Aufgeklapptes Layout, Dock, Kategorien, Suche, Widgets und
Info-Zeile folgen.

## Aufbau

- `Model.kt` `AppEntry` und `Index`: Buchstabe pro App (DIN 5007, # am Ende), Sortierung, Sprungziele
- `Apps.kt` App-Liste über `LauncherApps` für alle sichtbaren Profile, Icons, Starten, App-Info
- `Prefs.kt` Favoriten, ausgeblendete Apps, eigene Namen (SharedPreferences)
- `MainActivity.kt` HOME-Activity; erneutes Drücken von Home scrollt nach oben
- `LauncherScreen.kt` Uhr, Favoriten, Liste, Buchstabenleiste, Menü beim langen Druck

## Bauen

```
./gradlew testDebugUnitTest assembleDebug
```

Jeder Push auf `main` baut eine Debug-APK (Actions > Lauf > Artifacts). Ein signiertes Release entsteht,
wenn sich `versionName` ändert und die Secrets `KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_ALIAS` und
`KEY_PASSWORD` gesetzt sind (wie bei Tagwerk und Kladde).

## Als Launcher nutzen

APK installieren, dann Einstellungen > Apps > Standard-Apps > Startbildschirm > FoldLauncher.
Gesten und die Übersicht der letzten Apps bleiben bei One UI Home; bei fremden Launchern fehlt unter
One UI die Animation beim Schließen einer App.
