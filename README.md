<p align="center">
  <img src="docs/icon.png" width="96" alt="PocketNews-Icon">
</p>

<h1 align="center">PocketNews</h1>

<p align="center">
  <b>Die wichtigsten News des Tages: gebündelt, eingeordnet und direkt auf dem Gerät zusammengefasst.</b><br>
  Kein Konto, kein Server, kein KI-Dienst: Alles läuft und bleibt auf deinem Handy.
</p>

<p align="center">
  <a href="https://github.com/Krypt0pr0xy/PocketNews/raw/apk/PocketNews.apk"><img src="https://img.shields.io/badge/Download-APK-2EA66F?style=for-the-badge&logo=android&logoColor=white" alt="APK herunterladen"></a>
  <img src="https://img.shields.io/badge/Android-9%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 9+">
  <img src="https://img.shields.io/badge/iPhone-Sideload-000000?style=for-the-badge&logo=apple&logoColor=white" alt="iPhone">
  <img src="https://img.shields.io/badge/Kotlin-Compose%20Multiplatform-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin">
</p>

<p align="center">
  <img src="docs/screens.png" alt="Startseite, Meldung mit Zusammenfassung, Tagesbericht, Suche und Einstellungen">
</p>

## Funktionen

| | |
|---|---|
| 🧩 **Gebündelt statt doppelt** | Rund 70 Feeds, eine Meldung pro Geschichte, mit Anzahl berichtender Quellen |
| 📝 **Zusammenfassung** | Die wichtigsten Fakten, Zahlen und Stichworte aus allen Quellen, offline auf dem Gerät berechnet |
| 🏷️ **Einordnung** | Thema (Politik, Wirtschaft, Wissenschaft …), Inland/International und Links-Rechts-Spektrum der Medien |
| 👁️ **Blindspot** | Geschichten, über die nur eine politische Seite berichtet |
| 📰 **Tagesbericht** | Das Wichtigste aus dem eigenen Land und der Welt, plus Börse (SMI, DAX, Währungen, Bitcoin) |
| 🔔 **Stichwort-Alarm** | Täglicher Abruf zur gewünschten Uhrzeit, Meldung sobald ein Begriff in den News auftaucht |
| 🔎 **Archiv & Suche** | Die letzten 7 Tage durchsuchen, Fortsetzungen über mehrere Tage, Merkliste, Teilen |
| 🌍 **7 Länder, 4 Sprachen** | CH, DE, AT, FR, IT, UK, US · App auf Deutsch, Englisch, Französisch, Italienisch |
| 📱 **Widget** | Die Top-Meldungen auf dem Startbildschirm |
| 🎨 **4 Designs** | Kontrast, Feuilleton, Magazin, Terminal, jeweils hell und dunkel, gleich wie in allen Pocket-Apps |
| ⬆️ **Update in der App** | *Einstellungen → Nach Updates suchen* lädt die neue Version direkt herunter |

## Designs

<p align="center">
  <img src="docs/themes.png" alt="Die vier Designs in hell und dunkel">
</p>

## Installation

**Android**

1. [**PocketNews.apk**](https://github.com/Krypt0pr0xy/PocketNews/raw/apk/PocketNews.apk) auf dem Handy herunterladen und öffnen.
2. Falls gefragt: *Installation aus unbekannten Quellen* erlauben.
3. Spätere Versionen bietet die App selbst an.

**iPhone:** Der Workflow *iOS* (GitHub Actions) baut bei jeder Version eine unsignierte `.ipa`.
Installation per Sideloadly/AltStore mit einer kostenlosen Apple-ID, siehe [docs/IOS.md](docs/IOS.md).

## Funktionsweise

Die App liest öffentliche RSS-Feeds direkt auf dem Gerät, erkennt per TF-IDF-Clustering, welche Artikel
über dieselbe Geschichte berichten, sortiert nach Relevanz und fasst extraktiv zusammen
([docs/ALGORITHMUS.md](docs/ALGORITHMUS.md)). Es gibt keine Werbung, kein Tracking und kein Konto.

- Internet nur für Feeds, Artikelseiten, Vorschaubilder (abschaltbar) und Börsenkurse
- Nur HTTPS, keine Cookies, Grössen- und Zeitlimits, nur Web-Links aus Feeds
- Daten nur im privaten App-Ordner, kein Cloud-Backup · Details: [docs/SICHERHEIT.md](docs/SICHERHEIT.md)

## Für Entwickler

```bash
./gradlew :app:testDebugUnitTest      # Algorithmus-, Feed- und UI-Tests (Screenshots in app/build/theme-preview)
./gradlew :app:assembleRelease        # -> app/build/outputs/apk/release/app-release.apk
scripts/release_check.sh              # Tests, Layout-Audit, Lint, iOS-Kompilierung, Release-APK
scripts/publish-apk.sh                # bauen und auf Branch apk veröffentlichen (version.json fürs Update)
```

```
app/      Android: MainActivity, Hintergrundabruf (WorkManager), Widget, Update, Tests
shared/   gemeinsamer Code für Android und iPhone (Compose Multiplatform)
  algo/   Clustering, Ranking, Zusammenfassung
  data/   Quellen, Speicher, Tagesbericht, Börse, Stichwort-Alarm
  ui/     Startseite, Meldung, Tagesbericht, Suche, Einstellungen
iosApp/   SwiftUI-Hülle, Hintergrundabruf, Benachrichtigungen
```

Neue Quelle: ein Eintrag in `shared/src/commonMain/kotlin/app/pocketnews/data/Sources.kt`.
Weitere Doku: [Release](docs/RELEASE.md) · [Roadmap](docs/ROADMAP.md) · [Gerätetest](docs/GERAETETEST.md)
