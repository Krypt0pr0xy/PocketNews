# Sicherheit & Datenschutz (Stand 1.0.0)

- **Kein Konto, kein Server, kein Tracking**, keine Analytics-/Werbe-Bibliotheken. Internet nur für RSS-Feeds,
- **Börse**: Kurse von Yahoo Finance (inoffizielle, öffentliche Schnittstelle, ohne Konto); eigene Aktien-Kürzel werden nur als Kürzel an Yahoo gesendet.
  Artikelseiten (beim Öffnen einer Meldung) und Vorschaubilder (abschaltbar).
- **Feeds sind nicht vertrauenswürdig**: nur `http(s)`-Links werden übernommen, geöffnet oder geladen
  (`Http.isWebUrl`, auch bei Weiterleitungen); `file:`, `content:`, `intent:`, `javascript:` werden verworfen.
- **Kein Klartext-HTTP** (`usesCleartextTraffic=false`), max. 5 Weiterleitungen, Timeouts, Grössenlimits
  (Seiten 4 MB, Bilder 3 MB, Bilder > 100 MP werden nicht dekodiert, verkleinert per `inSampleSize`).
- **XML**: jsoup löst keine externen Entities auf (kein XXE) – Test `SafetyTest`.
- **Daten** nur im privaten App-Ordner; Backup/Gerätetransfer ausgeschaltet. Gelesen-Liste 7 Tage, Archiv 7 Tage,
  Artikeltexte 3 Tage.
- **Komponenten**: nur die Start-Activity ist exportiert; Widget-Empfänger nicht exportiert; Bibliotheks-Dienste
  (WorkManager, ProfileInstaller) nur mit System-Berechtigungen (`BIND_JOB_SERVICE`, `DUMP`).
  PendingIntents sind `FLAG_IMMUTABLE`.
- **Repo**: Signier-Schlüssel, Passwörter, APKs per `.gitignore` ausgeschlossen; Test-HTML ohne Skripte/Tracking-Schlüssel.

Release-Check: `scripts/release_check.sh` (Tests inkl. `SafetyTest`, Layout-Audit, Lint) und vor dem Taggen
`aapt2 dump badging` (Berechtigungen) + `apksigner verify --print-certs` (Schlüssel CN=PocketNews).
