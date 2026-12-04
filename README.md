<div align="center">

# PocketNews

**Die wichtigsten News des Tages – gebündelt, eingeordnet und direkt auf dem Gerät zusammengefasst.**

Android · iPhone · ohne Konto · ohne Tracking · ohne KI-Dienst

![PocketNews in vier Designs](docs/screenshots/hero.jpg)

</div>

## Was PocketNews macht

PocketNews liest rund 70 öffentliche Nachrichten-Feeds, erkennt, welche Artikel verschiedener Redaktionen
über **dieselbe Geschichte** berichten, und macht daraus eine kurze, nach Relevanz sortierte Liste.
Alles läuft auf dem Gerät: Kein Server, kein Konto, keine Daten verlassen das Telefon.

- **Gebündelt statt doppelt:** eine Meldung pro Geschichte, mit Anzahl Quellen
- **Zusammenfassung aus allen Quellen:** die wichtigsten Fakten, Zahlen und Stichworte
- **Einordnung:** Thema, Inland/International und das Links-Rechts-Spektrum der berichtenden Medien
- **Blindspot:** Geschichten, über die nur eine politische Seite berichtet
- **Tagesbericht:** das Wichtigste aus dem eigenen Land und der Welt, plus Börse
- **Stichwort-Alarm:** Benachrichtigung, sobald ein Begriff in den News auftaucht
- **Archiv & Suche:** die letzten 7 Tage, Merkliste, Teilen
- **7 Länder, 4 Sprachen:** CH, DE, AT, FR, IT, UK, US – App auf Deutsch, Englisch, Französisch, Italienisch

![Zusammenfassung, Tagesbericht und Einstellungen](docs/screenshots/features.jpg)

## Vier Designs

Unter *Einstellungen → Design*, jeweils hell und dunkel:

| Design | Stil |
|---|---|
| **Kontrast** | blaue Kopfleiste, farbiger Themen-Streifen, fette Titel |
| **Feuilleton** | Zeitungsstil mit Serifenschrift und feinen Trennlinien |
| **Magazin** | abgerundete, farbig getönte Karten, Nummern-Badges |
| **Terminal** | grüne Schreibmaschinenschrift auf Schwarz |

![Die Designs in der jeweils anderen Helligkeit](docs/screenshots/designs-alt.jpg)

## Datenschutz & Sicherheit

- Kein Konto, kein eigener Server, keine Analytics- oder Werbe-Bibliotheken
- Internet nur für Feeds, Artikelseiten, Vorschaubilder (abschaltbar) und Börsenkurse
- Nur HTTPS, keine Cookies, Grössen- und Zeitlimits, nur Web-Links aus Feeds
- Daten nur im privaten App-Ordner, kein Cloud-Backup

Details: [docs/SICHERHEIT.md](docs/SICHERHEIT.md)

## Installation

**Android:** APK aus den [Releases](../../releases) installieren (Android 9 oder neuer).

**iPhone:** Der GitHub-Actions-Workflow *iOS* baut bei jedem Tag `v*` eine unsignierte `.ipa`.
Installation per Sideloadly/AltStore mit einer kostenlosen Apple-ID – siehe [docs/IOS.md](docs/IOS.md).

## Technik

| | |
|---|---|
| Sprache | Kotlin Multiplatform, Compose Multiplatform (gemeinsame Oberfläche) |
| Gemeinsamer Code | `shared/src/commonMain/` – Algorithmus, Feeds, Speicher, UI |
| Android | `app/` – Activity, Hintergrund-Abruf (WorkManager), Widget |
| iPhone | `iosApp/` – SwiftUI-Hülle, BGTaskScheduler, Benachrichtigungen |
| Algorithmus | TF-IDF-Clustering, Ranking, extraktive Zusammenfassung – [docs/ALGORITHMUS.md](docs/ALGORITHMUS.md) |

```bash
scripts/release_check.sh   # Tests, Layout-Audit (alle Designs, Sprachen, Bildschirmgrössen), Lint, iOS-Kompilierung, Release-APK
```

Weitere Doku: [Release](docs/RELEASE.md) · [Roadmap](docs/ROADMAP.md) · [Gerätetest](docs/GERAETETEST.md)
