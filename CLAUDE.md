# Badiya (بادية): guide for coding agents

Badiya is an offline desert navigation app for the Gulf, for Android and iOS. Owner: Ghiath Mutlak (`GhiathMutlak/badiya`, public). Package and bundle id: `com.perfecta.badiya`.

Read this file first, then the doc that fits the task:

| Need | Read |
|---|---|
| What the app must do (requirement IDs such as NAV-03) | `docs/SRS.md`, the source of truth |
| Why a choice was made, and what is still open | `docs/decisions.md` |
| How the code fits together | `docs/architecture.md` |
| Colours, fonts, layout rules, screen references | `docs/design-system.md`, `docs/design/screens/` |
| What is done, what has never been tested, and what comes next | `docs/status.md` |
| How to build, release, add a region or a string, read CI | `docs/runbook.md` |
| Market, competitors, data sources, pricing | `docs/market-research.md` |
| Original product spec (older than the SRS) | `docs/product-spec.md` |

## Layout

```
shared/domain   pure Kotlin business rules and ports (no platform imports), commonTest tests
shared/data     SQLDelight schema and repositories, catalog client, pack files, place import, settings, Hijri per platform
shared/sdk      Koin wiring, MapStyle, LocationHub, Presenters (iOS screen models), BadiyaSdk (iOS entry), BadiyaKit framework
androidApp      Jetpack Compose app: ui/<screen>/<Screen>.kt with its ViewModel, platform/ adapters, recording/ service
iosApp          SwiftUI app (XcodeGen project.yml); Swift talks to BadiyaKit only through BadiyaSdk
data-pipeline   Python + Makefile: OSM, GeoNames, Copernicus DEM, Sentinel-2 into PMTiles packs and catalog.json
tools/strings.py  every UI string, in Arabic and English, for both apps
docs/           specs, decisions, architecture, design, status, runbook
```

Only business logic is shared. Screens are written natively on each platform.

## Commands

```bash
./gradlew :shared:domain:jvmTest :shared:data:jvmTest :shared:sdk:jvmTest   # shared tests (fast, run these first)
./gradlew :androidApp:assembleDebug                                         # Android APK
./gradlew :androidApp:testDebugUnitTest --tests '*MapStyleTest*'            # Android unit tests
python3 tools/strings.py                                                    # regenerate strings after editing tools/strings.py
cd data-pipeline && python3 -m pytest -q                                    # pipeline tests
```

iOS only builds on macOS: `./gradlew :shared:sdk:assembleBadiyaKitDebugXCFramework`, then `cd iosApp && xcodegen generate` and open `Badiya.xcodeproj`. On Linux, rely on CI.

## Rules

1. **Business rules go in `shared/domain`, with a test in its commonTest.** The apps only display. If Android and iOS would both need a calculation, it belongs in shared code.
2. **Safety:** the app never presents a track, route or point as safe or passable. Show where data came from and when. Trackback, find my car and go-to stay free forever.
3. **Strings:** never hard-code UI text. Add it to `tools/strings.py` with Arabic and English, then run the script. It writes Android `values/` (English fallback) and `values-ar/`, plus iOS `ar.lproj` and `en.lproj`. Use `%1$s` for arguments, and pass numbers as strings so Arabic shows Western digits.
4. **RTL:** Arabic is the main language. Numbers and coordinates are shown left to right (`ltr()` helper or `LtrText` on Android, `ltr()` on iOS). The compass, map, sky and charts are never mirrored. Direction is always a rotated arrow plus the Arabic cardinal word.
5. **Design:** follow `docs/design-system.md`. Don't invent colours, fonts or new visual patterns. A screen that is not on the approved canvas needs Ghiath's approval.
6. **iOS bridge:** Swift must not use Kotlin enums, `Flow`s or `suspend` functions directly. SKIE's Swift layer is not usable in this build. Expose a string id, a `watchX(onEach:)` callback that returns a `Watch`, or a callback function on `BadiyaSdk` instead. Put screen text and numbers in `Presenters` (sdk commonMain) and test them on the JVM.
7. **Recording must never lose points:** `TrackRepository.appendPoint` persists before it returns, and the recorder can be rebuilt with `RecordTrack.restore()` after the process dies. Keep both properties, and keep `RepositoryTest.recordingSurvivesAProcessRestart` passing.
8. **Licences:** OSM-derived data and GeoNames stay in separate packs. Never use public OSM tile servers, Google data, or competitors' place databases.
9. **Payments:** Pro is off (`PRO_ENABLED = false`, `FeatureFlags.proEnabled`) until a legal merchant route exists. Do not wire billing on.
10. Never commit `local.properties`, keystores or secrets.

## Gotchas already paid for

- AGP 9.5 needs Gradle 9.6 and builds against API 37.2 (`compileSdk { version = release(37) { minorApiLevel = 2 } }`). The KMP libraries use `com.android.kotlin.multiplatform.library` with `withHostTest {}`.
- Kotlin/Native: use `okio.use`, not `kotlin.use`, in common code. Import Foundation category functions explicitly (`timeIntervalSince1970`, `downloadTaskWithURL`). Opt in to `ExperimentalForeignApi`.
- The iOS app is built for arm64 only (`EXCLUDED_ARCHS[sdk=iphonesimulator*] = x86_64`), matching BadiyaKit. Exported Kotlin classes keep their names; SKIE enum and Flow wrappers do not reach Swift.
- The pipeline needs Java 25 for Planetiler 0.11.2 (pinned in the Makefile). Downloads retry on dropped connections.
- Robolectric screenshot tests need Maven Central. Locally they can hit HTTP 429; CI renders them and pushes the images to the `screenshots` branch.
- Gradle memory: two workers and a 2.5 GB heap (see `gradle.properties`). Kill stray daemons if a build runs out of memory.

## Checking work

- After any UI change: run the shared tests and `assembleDebug`, push, then look at the images on the `screenshots` branch (`git fetch origin screenshots`) before calling it done.
- CI (`.github/workflows/ci.yml`): shared tests, Android build and tests, iOS framework and app build on macOS, pipeline tests. Job logs are public:
  `curl -sL https://api.github.com/repos/GhiathMutlak/badiya/actions/jobs/<job id>/logs`. Find job ids from `.../actions/runs/<run id>/jobs`, or use `gh run view --log-failed` when gh is signed in.
- Map packs (`.github/workflows/build-packs.yml`) run monthly, on pipeline changes, or by hand. They publish to the `packs-<version>` and `catalog` GitHub pre-releases. The app reads `https://github.com/GhiathMutlak/badiya/releases/download/catalog/catalog.json`.

## Working with Ghiath

He is a senior Android engineer (Kotlin, Compose, MVVM) and decides on product questions, screen approval and anything involving money. Ask him before changing a requirement, the design system or the release plan, and record the answer in `docs/decisions.md`. Things only he can do: the legal payment route, tester interviews, club track licences, store accounts and signing keys, and approving screens.
