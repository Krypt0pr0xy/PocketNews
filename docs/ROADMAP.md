# Roadmap

- 0.1.0 (02.12.2026): Feeds CH/DE/AT(+EN optional), Bündeln, Ranking, Kurztitel, Tags, Links-Rechts,
  Zusammenfassung on-device, Einstellungen, tägliche Benachrichtigung, 34 Tests inkl. Layout-Audit (7 Bildschirme).
- Ideen: Suche, Merkliste, Teilen, Bilder in der Liste, Widget, weitere Quellen (Blick, Weltwoche, Nebelspalter
  haben keinen funktionierenden RSS-Feed), Verlauf „gestern“.
- 0.2.0 (02.12.2026): Blindspot-Filter, Fortsetzungen über Tage („Neu seit …“, „Bisher“), 7-Tage-Archiv + Suche,
  Merkliste, Teilen, Vorschaubilder (abschaltbar), Homescreen-Widget (Top 5, alle 3 h aktualisiert),
  bessere Zusammenfassung (Satzkürzung, Synonyme/Schreibvarianten, Bezugswörter, „Zahlen“ aus ≥ 2 Quellen). 42 Tests.
- Bewusst nicht: Personalisierung, Eigentümer/Paywall-Infos, Regionalnews, Vorlesen.
- 1.0.0 (02.12.2026): Aufräumen + Sicherheitsprüfung (nur Web-Links aus Feeds, kein Klartext-HTTP, Bild-Limits,
  XXE-Test, Test-HTML ohne Tracker), Cache-Aufräumen beim Start. 45 Tests.
- 1.1.0 (02.12.2026): Tagesbericht (In Kürze, Schweiz, Welt, Börse, Blindspot, Geht weiter; teilbar, Benachrichtigung öffnet ihn),
  Börse (SMI, DAX, S&P 500, Nasdaq, EUR/CHF, USD/CHF, Gold, Öl, Bitcoin + eigene Aktien), getrennte Rangliste
  „Schweiz“ (Schweizer Redaktionen) und „Welt“ (Länder + englische Medien), Suchfeld im Bericht. 53 Tests.
- 1.2.0 (02.12.2026): Darstellung System/Hell/Dunkel; App auf Deutsch, Englisch, Französisch, Italienisch
  (tools/i18n_source.py → tools/i18n_build.py, I18nTest); Länder CH/DE/AT/FR/IT/UK/US mit eigenen Quellen (≈ 70),
  Inland-Rangliste und Börse; mehrsprachige Textverarbeitung (Stoppwörter/Stemmer de/en/fr/it), Länder-Erkennung,
  Bündeln über Sprachgrenzen per gemeinsamen Namen; Fallback-User-Agent bei 403/429. 64 Tests, Layout-Audit in 4 Sprachen.
- 1.3.0 (02.12.2026): Stichwort-Alarm – Begriffe/Wortteile in den Einstellungen; tägliche Hintergrund-Aktualisierung zur
  gewählten Zeit (z. B. 06:00) mit Benachrichtigung bei neuen Treffern (jede Meldung nur einmal, 7 Tage gemerkt);
  🔔-Tag und Filter „Meine Stichworte“ in der Liste; Hintergrundlauf aktualisiert auch Archiv und Widget. 68 Tests.
- 1.4.0 (04.12.2026): iPhone-Version per Kotlin Multiplatform – gemeinsamer Code inkl. Oberfläche (Compose Multiplatform),
  iOS-Hintergrundabruf und Benachrichtigungen, CI-Build einer unsignierten .ipa (GitHub Actions).
- 2.0.0 (04.12.2026): Vier Designs (Kontrast, Feuilleton, Magazin, Terminal) mit eigenen Farben, Schriften, Listen- und
  Tag-Stil; Layout-Audit für alle Designs; Code-Cleanup, Sicherheits-/Datenschutz-Check (keine Cookies auf iOS). 72 Tests.
