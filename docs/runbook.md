# Runbook

## Set up a machine

- JDK 21 for Gradle (the pipeline needs JDK 25 only for Planetiler), the Android SDK with platform `android-37.2`, and `local.properties` with `sdk.dir=...`.
- macOS for iOS: Xcode 16+, `brew install xcodegen`.
- Pipeline: Python 3.12, osmium-tool, GDAL, tippecanoe, the `pmtiles` CLI, Java 25.

## Everyday commands

```bash
./gradlew :shared:domain:jvmTest :shared:data:jvmTest :shared:sdk:jvmTest
./gradlew :androidApp:assembleDebug            # APK in androidApp/build/outputs/apk/debug
./gradlew :androidApp:installDebug             # to a connected phone
./gradlew :shared:sdk:assembleBadiyaKitDebugXCFramework && (cd iosApp && xcodegen generate && open Badiya.xcodeproj)
```

Override the catalog for a build: `./gradlew :androidApp:assembleDebug -Pbadiya.catalogUrl=https://.../catalog.json`. On iOS, change `CATALOG_URL` in `iosApp/project.yml`.

## Add a UI string

1. Add `"key": ("Arabic", "English")` to `S` in `tools/strings.py` (or to `PLURALS`).
2. Run `python3 tools/strings.py`. This writes `androidApp/src/main/res/values{,-ar}/strings.xml` and `iosApp/Badiya/{ar,en}.lproj/Localizable.strings`.
3. Use it as `stringResource(R.string.key)` on Android and `L("key")` on iOS. Arguments are `%1$s`; pass numbers as strings.

## Add a screen

1. Check the requirement IDs in `docs/SRS.md` and the design in `docs/design/screens/`. No design → ask Ghiath first.
2. Put logic in `shared/domain` with tests. Put iOS screen text in `Presenters` with a JVM test.
3. Android: `ui/<name>/<Name>Screen.kt` with its ViewModel; register the ViewModel in `ui/AppViewModels.kt` and the route in `ui/BadiyaRoot.kt`.
4. iOS: a SwiftUI view plus a `Route` case in `AppModel.swift`; data through `BadiyaSdk.watchX`.
5. Add the screen to `ScreenshotTest` (Robolectric) so CI renders it, then look at the `screenshots` branch.

## Add or change a map region

1. Add the region to `data-pipeline/config/regions.json`: `id`, `country` (and the country under `countries`), `name_ar`, `name_en`, `bbox` [west, south, east, north], `osm_extract` (Geofabrik path such as `asia/gcc-states`), `geonames_countries`, `imagery`, and a `dem` block. For a part of a country, list its provinces' ISO 3166-2 codes in `admin_areas` and their names in `areas_ar`/`areas_en` (see `data-pipeline/README.md`).
2. `cd data-pipeline && python3 -m pytest -q`.
3. Push. The "Build map packs" workflow runs on pipeline changes, monthly on the 3rd, or by hand (Actions → Build map packs → Run workflow, optionally for one region).
4. It publishes `packs-<YYYY.MM>` and updates the `catalog` pre-release. Apps pick the new catalog up the next time the packs screen opens.
5. Read the coverage table in the run summary before saying a region's data is good.

## The overview map

- Built by the pack workflow's `overview` job (`make overview`), published as `overview.pmtiles` on the `catalog` release.
- Android: the Gradle task `fetchOverviewMap` downloads it into the APK's assets (`-Pbadiya.overviewUrl=` to change or, empty, skip). The app copies it to storage on first start (`platform/OverviewMap.kt`).
- iOS: the "Fetch the overview map" pre-build script downloads it into `Badiya/Overview/` (git-ignored); `SKIP_OVERVIEW=1` skips it.
- A build without network or before the first publish has no overview: the map then shows region packs only, as before.
- To refresh it on its own: Actions → Build map packs → Run workflow with region `overview`. Users get the new one with the next app build.

## Read CI

```bash
# latest runs
curl -s "https://api.github.com/repos/GhiathMutlak/badiya/actions/runs?per_page=5" | python3 -c "import json,sys;[print(r['id'],r['name'],r['status'],r['conclusion'],r['head_sha'][:7]) for r in json.load(sys.stdin)['workflow_runs']]"
# jobs of a run, then a job's log
curl -s https://api.github.com/repos/GhiathMutlak/badiya/actions/runs/<run>/jobs | python3 -c "import json,sys;[print(j['id'],j['name'],j['conclusion']) for j in json.load(sys.stdin)['jobs']]"
curl -sL https://api.github.com/repos/GhiathMutlak/badiya/actions/jobs/<job>/logs | grep -E "error:|e: |What went wrong"
```

With `gh` signed in: `gh run list`, `gh run view <id> --log-failed`.

Workflows:
- `ci.yml`: shared tests, Android build and tests (uploads `badiya-debug-apk`), iOS framework and app (macOS), pipeline tests.
- `screenshots.yml`: renders Android screens with Robolectric and force-pushes them to the `screenshots` branch.
- `build-packs.yml`: map packs and catalog.

## Get the debug APK

Open the latest green CI run on GitHub, then download the `badiya-debug-apk` artifact (you must be signed in). Or build it locally.

## Release (not set up yet)

- Android: create an upload keystore (never commit it), add a `signingConfigs.release` that reads from environment variables or `~/.gradle/gradle.properties`, then `./gradlew :androidApp:bundleRelease`. Store listing, privacy policy URL and data-safety form are still to do.
- iOS: set the team in Xcode, archive, and upload with Xcode or `xcodebuild -exportArchive`.
- Before switching Pro on: the legal merchant route (`docs/decisions.md` B2), then billing (Play Billing, StoreKit 2) behind `FeatureFlags.proEnabled`.

## Troubleshooting

| Symptom | Fix |
|---|---|
| Gradle runs out of memory | `./gradlew --stop`; kill stray `KotlinCompileDaemon` processes; keep `org.gradle.workers.max=2` |
| `Minimum supported Gradle version is 9.6.0` | Use the wrapper (`./gradlew`), not a system Gradle |
| `compileSdk ... requires 37.2` | Install `platforms;android-37.2` with sdkmanager |
| Robolectric `429 Too Many Requests` | Maven Central rate limit; let CI render screenshots |
| Planetiler: `requires 25 or later` | Run the pipeline with Java 25 |
| Swift can't find a Kotlin enum, or a Flow is not an AsyncSequence | Expected (decision A9): add an id or a `watchX` function to `BadiyaSdk` |
| iOS link error about x86_64 | Keep `EXCLUDED_ARCHS[sdk=iphonesimulator*] = x86_64` in `project.yml` |
