# FoldLauncher

Eigener Android-Launcher für das Galaxy Z Fold 8 (Kotlin, Jetpack Compose), als Mischung aus Niagara
(schlanke Liste, Buchstabenleiste) und Smart Launcher (Widget-Seite). Kategorien wurden auf Dirks Wunsch
wieder entfernt (0.4.0).
Startbildschirm ist eine freie Widget-Fläche (Raster, eigene Anordnung zugeklappt und aufgeklappt), aufgeklappt
mit vertikalem Dock am rechten Rand. Die A–Z-Liste öffnet sich als Schublade (Wischen nach oben, Suchfeld).
Konzept und MVP-Umfang stehen in Notion („Fold-Launcher – Konzept und MVP“).

## Stand

MVP komplett (Schritte 1 bis 4 des Konzepts) plus Kontext-Favoriten, Benachrichtigungen in der Liste,
Wischgesten und privater Bereich. Auf dem Gerät noch nicht getestet. Offen: Kurzbefehle wie „f1“, Sportergebnisse.

## Aufbau

Logik (ohne UI, mit Unit-Tests):
- `Model.kt` `AppEntry` und `Index`: Buchstabe pro App (DIN 5007, # am Ende), Sortierung, Sprungziele
- `Search.kt` Trefferbewertung für die Suche
- `Calendar.kt` nächster Termin (CalendarContract) und seine Kurzform für die Info-Zeile
- `Grid.kt` Raster des Startbildschirms: `Cell`, `CanvasItem`, Platz finden, Verschieben, Größe, Kollision
- `TimeSlots.kt` Tageszeiten und Favoriten pro Tageszeit
- `Swipe.kt` Wischaktion pro App (Speicherformat, Standard, Ausführen) und die Geste selbst
- `Prefs.kt` Favoriten, Dock, Ausgeblendete, Namen, Wischaktionen, Startbildschirm (`canvas`); `Lists` zum Umsortieren

Android und UI:
- `Apps.kt` App-Liste über `LauncherApps` für alle Profile, Icons, App-Kurzbefehle, Starten
- `Widgets.kt` `AppWidgetHost`; `LongPressHostView` erkennt den langen Druck auf ein Widget
- `Notifications.kt` `NotificationService` (Notification-Listener) und `NotificationStore`
- `PrivateSpace.kt` privater Bereich: erkennen, sperren, entsperren (Android 15+, nur als Standard-Startbildschirm)
- `State.kt` `LauncherState`: UI-Zustand, jede Änderung geht sofort in `Prefs`
- `MainActivity.kt` HOME-Activity, Widget-Host, Rückmeldung der Widget-Konfiguration
- `LauncherScreen.kt` Startbildschirm, Schublade, Suche, Dialoge; aufgeklappt ab 700 dp Breite
- `HomeCanvas.kt` freie Fläche mit Bearbeiten-Modus; `WidgetPicker.kt` Widget hinzufügen und Auswahl
- `ListPage.kt` Liste mit Buchstabenleiste (in der Schublade); `Dock.kt` vertikales Dock
- `SearchUi.kt` Suchfeld, Ergebnisse, Einstellungsseiten; `Sheets.kt` App-Menü, Wischaktion, Einstellungen
- `Common.kt` Farben, Icon, Uhr mit Info-Zeile, Favoriten-Zeile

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
