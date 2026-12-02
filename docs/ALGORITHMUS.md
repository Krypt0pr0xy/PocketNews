# So packt PocketNews die News zusammen

1. **Laden**: alle aktiven Feeds parallel (RSS/Atom, jsoup). Fällt eine Quelle aus, bleiben ihre letzten Artikel.
2. **Filtern**: nur letzte 12–48 h; Werbung, Newsletter, Briefings, Podcasts raus; Duplikate (gleiche URL/Titel) raus.
3. **Vektoren**: Titel (doppelt) + Teaser → Wortstämme ohne Stoppwörter → TF-IDF.
4. **Bündeln**: jeder Artikel kommt zur ähnlichsten Meldung (Kosinus ≥ 0.30, max. 48 h Abstand),
   danach werden sehr ähnliche Meldungen vereint (≥ 0.42). Englisch wird nur mit Englisch gebündelt.
5. **Ranking**: Anzahl unabhängiger Redaktionen (Tamedia-Zeitungen zählen einmal; CH 1.0, DE/AT 0.8)
   × Frische (Halbwert ~14 h) × Thema (Sport 0.6, Panorama 0.7, Kultur 0.8) × Schweiz-Bonus 1.3.
6. **Tags**: Thema per Stichwortlisten + Rubrik/URL des Feeds; Schweiz/International per Orts-/Länderwörtern;
   Links–Rechts = Durchschnitt der Blattlinien der berichtenden Quellen (ungefähre Einordnung, `data/Sources.kt`).
7. **Kurztitel**: Titel werden an „Dachzeile: / – “ zerlegt; gewählt wird der kurze Teil, der am besten
   zum gemeinsamen Inhalt passt (ideal ≤ 6, max. 9 Wörter).
8. **Zusammenfassung** (beim Antippen): bis 5 Artikeltexte laden (JSON-LD `articleBody` oder Absatz-Analyse),
   Sätze bewerten nach Nähe zum gemeinsamen Inhalt, Bestätigung durch andere Quellen und Position;
   Auswahl ohne Wiederholungen (MMR + Wortüberlappung), max. 5 Sätze / 120 Wörter. Bezahlschranken → Teaser.

## Seit 0.2.0
9. **Blindspot**: harte Themen (nicht Kultur/Sport/Panorama), ≥ 4 Redaktionen, keine Quelle der Gegenseite, ≥ 2 klar auf einer Seite.
10. **Fortsetzung**: Top-60-Meldungen kommen 7 Tage ins Archiv; neue Meldungen mit Ähnlichkeit ≥ 0.35 zu einer Meldung
    eines früheren Tages werden verknüpft. Die Zusammenfassung zeigt dann nur Sätze, die gestern noch nicht vorkamen.
11. **Kürzen**: Ortsmarken („Raleigh – “) und kurze Klammern („(65)“) fallen weg; Sätze mit Bezugswort am Anfang
    („Er“, „Dabei“) werden abgewertet; Schreibvarianten/Synonyme (Kyjiw = Kiew, gestorben = tot) zählen als gleich.
12. **Zahlen**: Zahl + Bezug („1,4 Prozent“, „96 Jahren“), nur wenn ≥ 2 Quellen sie nennen; Jahreszahlen/Daten ignoriert.
