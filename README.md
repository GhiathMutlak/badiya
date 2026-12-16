# Badiya · بادية

Offline desert navigation for the Gulf: maps that work with no coverage, track recording and trackback, "where is my car", coordinates in every format people actually paste, qibla and prayer times, and the traditional calendar of the anwa' and seasons.

Start with [CLAUDE.md](CLAUDE.md) and [docs/](docs/README.md): requirements ([SRS](docs/SRS.md)), [decisions](docs/decisions.md), [architecture](docs/architecture.md), [design system](docs/design-system.md), [status](docs/status.md) and the [runbook](docs/runbook.md).

## Layout

| Path | What it is |
|---|---|
| `shared/domain` | Pure Kotlin business logic, shared by both apps: navigation maths, coordinate parsing and formats, track recording, trackback, GPX, place search with Arabic folding, prayer times (Umm al-Qura), anwa' and seasons, moon, stars, rain areas, pack planning. No platform imports. |
| `shared/data` | SQLDelight database and repositories, the static pack catalog client, pack verification (SHA-256) and place-index import, settings, Hijri calendars per platform. |
| `shared/sdk` | Koin wiring for both apps and the `BadiyaKit` framework for iOS (SKIE). |
| `androidApp` | Native Android app: Jetpack Compose, MapLibre (local PMTiles), a foreground service for recording, WorkManager for pack downloads. |
| `iosApp` | Native iOS app: SwiftUI over `BadiyaKit`. |
| `data-pipeline` | Builds the offline map packs from OpenStreetMap, GeoNames and Copernicus DEM, and publishes them with `catalog.json`. |
| `tools/strings.py` | Source of truth for the Android strings in Arabic and English. |

Only business logic is shared. Each app draws its own screens natively.

## No map server

The apps read a static `catalog.json` and download PMTiles packs from wherever the pipeline published them. By default that is this repository's GitHub releases:

- `catalog` pre-release → `catalog.json`
- `packs-<version>` pre-release → `<region>--<pack>.pmtiles` and the place indexes

Set `-Pbadiya.catalogUrl=...` to point a build somewhere else.

## Build

```bash
./gradlew :shared:domain:jvmTest :shared:data:jvmTest :shared:sdk:jvmTest   # shared tests
./gradlew :androidApp:assembleDebug                                         # Android APK
./gradlew :shared:sdk:assembleBadiyaKitDebugXCFramework                     # iOS framework (macOS)
```

The iOS project is generated with XcodeGen: `cd iosApp && xcodegen generate`.

Map packs: run the "Build map packs" workflow, or locally `cd data-pipeline && make build REGION=riyadh-east && make catalog && make release`.

## Safety

The app is an aid. It never presents a track, route or point as safe or passable, and shows where each piece of data came from.

## Data and licences

- Map data © OpenStreetMap contributors, ODbL 1.0
- Place names: GeoNames, CC BY 4.0
- Terrain: Copernicus DEM GLO-30
- Fonts: Reem Kufi, Readex Pro and Noto Sans (SIL Open Font License)
