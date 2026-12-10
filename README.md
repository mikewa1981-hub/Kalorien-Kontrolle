# KalorienFoto

Android-App zum Kalorien-Tracken per Foto und/oder Notiz.

## Funktionen
- **📷 Foto**: Kamera öffnet sich direkt, das Foto wird automatisch per KI geschätzt (wenn ein API-Schlüssel eingetragen ist)
- **✎ Notiz**: z. B. „2 Semmeln mit Butter und Schinken“ – geht auch ohne Foto, oder als Ergänzung zum Foto
- KI liefert Bezeichnung, kcal, Eiweiß, Kohlenhydrate, Fett und die angenommene Portionsgröße; alles bleibt editierbar
- Tagesansicht mit Ziel, Fortschrittsbalken, Restkalorien und Makros; Tage wechseln per ‹ › oder Datum antippen
- Verlauf der letzten 30 Tage mit Ø 7/30 Tage
- Ohne API-Schlüssel nutzbar (Werte manuell eintragen)
- Alle Daten bleiben lokal (SQLite + Fotos im App-Speicher)

## KI-Schätzung
Einstellungen → Anthropic API-Schlüssel eintragen (console.anthropic.com). Modell standardmäßig `claude-sonnet-5-5`,
günstiger z. B. `claude-haiku-5-5`.

## Bauen
Keine externen Bibliotheken – nur Android Gradle Plugin 8.7.3, compileSdk 35, minSdk 26 (Android 8+).

**Lokal** (Android SDK + Gradle 8.9+ und JDK 17+):
```
gradle assembleRelease
```
APK: `app/build/outputs/apk/release/app-release.apk`

**Ohne eigenes SDK über GitHub:** Projekt in ein GitHub-Repository hochladen. Der Workflow
`.github/workflows/build.yml` baut die APK automatisch; sie liegt danach unter
*Actions → letzter Lauf → Artifacts → KalorienFoto-apk*.

Hinweis: Die APK ist mit einem Debug-Schlüssel signiert. Wird sie auf einem anderen Rechner/Lauf neu gebaut,
muss die alte Version vor dem Installieren evtl. deinstalliert werden (Daten gehen dabei verloren).

## Installieren
APK aufs Handy kopieren → antippen → „Installation aus unbekannten Quellen“ für die Datei-App erlauben.
