#!/bin/sh
# Release check, run before every bigger release (see docs/RELEASE.md):
# unit tests incl. layout audit on 7 screen configurations, lint, release build.
# Afterwards look through the screenshots in app/build/layout-audit/<screen>/.
# Optional: PN_LIVE=1 scripts/release_check.sh also checks every feed URL and the summaries live.
set -e
cd "$(dirname "$0")/.."
./gradlew --offline -q testDebugUnitTest lintDebug assembleRelease :shared:compileKotlinIosArm64
VER=$(grep versionName app/build.gradle.kts | sed 's/.*"\(.*\)".*/\1/')
# one version for Android, iOS and the shared code
grep -q "APP_VERSION = \"$VER\"" shared/src/commonMain/kotlin/app/pocketnews/Platform.kt || { echo "APP_VERSION != $VER"; exit 1; }
grep -q "MARKETING_VERSION: \"$VER\"" iosApp/project.yml || { echo "iOS MARKETING_VERSION != $VER"; exit 1; }
mkdir -p releases
cp app/build/outputs/apk/release/app-release.apk "releases/PocketNews-$VER.apk"
echo "OK: tests, layout audit and lint passed -> releases/PocketNews-$VER.apk"
echo "Screenshots: app/build/layout-audit/ ($(find app/build/layout-audit -name '*.png' | wc -l) pages)"
