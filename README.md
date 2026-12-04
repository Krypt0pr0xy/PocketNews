# PocketNews

App für Android und iPhone (Kotlin Multiplatform, Compose Multiplatform): die wichtigsten News des Tages kompakt. Liest öffentliche RSS-Feeds
(Schweiz + deutschsprachig international, optional englisch), **bündelt gleiche Meldungen verschiedener
Quellen**, sortiert nach Relevanz und fasst sie direkt auf dem Gerät zusammen – ohne KI-Dienst, ohne Konto.

- Liste: Kurztitel + Tags (Thema, Schweiz/International, Links–Rechts der berichtenden Quellen), Anzahl Quellen
- Detail: Zusammenfassung aus allen Quellen, Stichworte, Links-Rechts-Spektrum, Quellenliste mit Links
- Einstellungen: Quellen, Zeitraum, Themen, tägliche Benachrichtigung

Build: `scripts/release_check.sh` (Tests, Layout-Audit, Lint, Release-APK nach `releases/`).
Gemeinsamer Code (Algorithmus, Feeds, Speicher, Oberfläche): `shared/src/commonMain/`; Android: `app/`; iPhone: `iosApp/` (siehe `docs/IOS.md`).
Algorithmus: `shared/src/commonMain/kotlin/app/pocketnews/algo/` (Digest = Bündeln/Ranking, Summarizer, ShortTitle, Classifier).
Doku: `docs/`.
