# Release

1. `versionCode`/`versionName` in `app/build.gradle.kts` erhöhen.
2. `scripts/release_check.sh` (optional `PN_LIVE=1` davor: prüft alle Feeds + Zusammenfassungen live → `app/build/live-*.txt`).
3. Screenshots in `app/build/layout-audit/` ansehen.
4. APK liegt in `releases/PocketNews-<version>.apk`, signiert mit `keystore/pocketnews-release.jks`
   (Passwort in `keystore.properties`, beides nicht in Git – **sichern!** Ohne den Schlüssel keine Updates).
5. Sicherheit: siehe `docs/SICHERHEIT.md` (Berechtigungen/exportierte Komponenten prüfen, keine Geheimnisse in `git ls-files`).
6. Commit, `git tag vX.Y.Z`, `git push origin main --tags`.
