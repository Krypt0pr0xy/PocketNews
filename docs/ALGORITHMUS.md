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

## Seit 1.1.0
13. **Schweiz-Rang**: Anzahl Schweizer Redaktionen (+0.25 je ausländische), × Frische × Thema.
14. **Welt-Rang**: Redaktionen × 0.6 + 1 je weiteres Land (CH/DE/AT); englische Medien (BBC, NYT, NPR, Al Jazeera, Fox,
    im Hintergrund geladen) zählen, wenn sie ≥ 2 Namen mit der Meldung teilen, davon einer selten und nicht allgemein
    (z. B. „Buffett“, „Kim“) – je Medium +35 %.
15. **Tagesbericht**: „In Kürze“ = Top 3 nach Gesamtrang × Themengewicht (Politik/Wirtschaft 1.2 … Panorama 0.45),
    danach Top 5 Schweiz und Top 5 Welt ohne Doppelte; pro Meldung ein Satz (max. 28 Wörter).
16. **Börse**: Yahoo Finance (eine Sammelanfrage, einfacher App-User-Agent), Veränderung = letzter Kurs gegen Vortagesschluss;
    Text: Stimmung aus dem Schnitt der Indizes, Franken zum Euro, grösste Bewegung (≥ 2 %).

## Seit 1.2.0
17. **Sprache**: Stoppwörter und leichter Stemmer je Sprache (de/en/fr/it), Akzente gefaltet; Schreibvarianten/Synonyme
    sprachübergreifend (Kiew = Kyjiw = Kyiv, mort/morto/died = tot).
18. **Land**: Jeder Artikel bekommt ein Land (Rubrik/URL, dann Ortsnamen/Institutionen in 4 Sprachen, sonst das Land der Quelle);
    eine Meldung ist „Inland“, wenn die Mehrheit ihrer Artikel das gewählte Land betrifft.
19. **Über Sprachgrenzen**: Meldungen verschiedener Sprachen (z. B. SRF + RTS) werden vereint, wenn sie ≥ 3 Namen teilen,
    davon ≥ 2 spezifisch, und höchstens 36 h auseinander liegen. Kurztitel/Zusammenfassung in der Hauptsprache der Meldung.
20. **Standard-Quellen**: News-Sprachen (App-Sprache bzw. Landessprache) × Land und gleicher Sprachraum
    (CH-de: CH+DE+AT; CH-fr: CH+FR; CH-it: CH+IT; UK/US-en: UK+US; Englisch ausserhalb UK/US: Welt-Feeds).
