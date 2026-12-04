# iPhone-Version

Die iPhone-App nutzt denselben Code wie Android (Kotlin Multiplatform). Gemeinsam sind Algorithmus,
Feeds, Archiv, Alarme, Tagesbericht, Börse und die ganze Oberfläche (Compose Multiplatform). Nur eine
dünne Plattformschicht ist pro System eigen.

| | Android (`app/`, `shared/src/androidMain`) | iPhone (`iosApp/`, `shared/src/iosMain`) |
|---|---|---|
| Netzwerk | HttpURLConnection | NSURLSession |
| Morgen-Abruf | WorkManager zur gewählten Stunde | BGAppRefreshTask, frühestens ab der gewählten Stunde. Wann genau, entscheidet iOS (abhängig von der Nutzung, nicht garantiert). |
| Benachrichtigungen | NotificationCompat | UNUserNotificationCenter |
| Teilen | Share-Sheet | UIActivityViewController |
| Widget | ja | noch nicht (bräuchte eine WidgetKit-Erweiterung in Swift) |

## Bauen

- **Auf Linux** (wie hier): `./gradlew :shared:compileKotlinIosArm64` prüft, ob der iOS-Code kompiliert. Das läuft auch in `scripts/release_check.sh`. Linken und eine App bauen geht nur auf einem Mac.
- **GitHub Actions** (`.github/workflows/ios.yml`): läuft bei jedem Tag `v*` oder von Hand (Actions → iOS → Run workflow). Ergebnis ist das Artefakt `PocketNews-ios` mit `PocketNews-unsigned.ipa`.
- **Mac mit Xcode**: `brew install xcodegen`, dann `cd iosApp && xcodegen generate`, dann `PocketNews.xcodeproj` öffnen, das Team wählen und starten.

## Aufs iPhone

Die `.ipa` ist unsigniert. Möglichkeiten:
1. **Sideloadly / AltStore** (Windows oder Mac): signiert mit deiner kostenlosen Apple-ID. Die App muss dann alle 7 Tage neu signiert werden.
2. **Apple Developer Program** (99 $/Jahr): TestFlight oder App Store. Dafür kommen Signing-Secrets in den Workflow.

Version: `APP_VERSION` (shared), `versionName` (Android) und `MARKETING_VERSION` (iosApp/project.yml)
müssen gleich sein. `release_check.sh` prüft das.
