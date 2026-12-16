# Architecture

One Kotlin Multiplatform core holds every business rule. Two native apps draw the screens and talk to the phone's sensors. There is no API server: the apps read a static catalog and download map packs once, then work fully offline.

```mermaid
flowchart LR
    subgraph Android[androidApp: Compose]
      aui[Screens + ViewModels] --> aplat[Fused location, rotation-vector compass,<br/>RecordingService, WorkManager downloads, MapLibre]
    end
    subgraph iOS[iosApp: SwiftUI]
      iui[Views + ObservableObjects] --> iplat[MapLibre iOS]
    end
    aui --> sdk
    iui --> bsdk[BadiyaSdk<br/>iosMain] --> sdk
    subgraph Shared[Kotlin Multiplatform]
      sdk[shared:sdk<br/>Koin, LocationHub, MapStyle, Presenters] --> data[shared:data<br/>SQLDelight, Ktor, Okio, Settings]
      sdk --> domain[shared:domain<br/>rules + ports]
      data --> domain
      bsdk -.-> iosadapters[IosLocation, IosPackDownloader<br/>Core Location, URLSession]
    end
    data --> db[(badiya.db)]
    data --> files[(packs/*.pmtiles)]
    data -. HTTPS .-> cdn[catalog.json + packs<br/>GitHub releases]
```

Dependencies point inwards: `domain` depends on nothing but the Kotlin libraries, `data` implements `domain`, and the apps reach both through `sdk`.

## Modules

| Module | Holds | Depends on |
|---|---|---|
| `shared:domain` | Entities, use cases, repository interfaces and ports (`LocationSource`, `HeadingSource`, `PackDownloader`, `HijriCalendar`) | coroutines, kotlinx-datetime |
| `shared:data` | SQLDelight schema (`src/commonMain/sqldelight`), `Sql*Repository`, `CatalogClient` and `CatalogParser`, `PackFiles` (paths, SHA-256), `PlaceIndexParser`, `PackInstaller`, `SettingsStore`, a Hijri calendar per platform | domain, Ktor, Okio, multiplatform-settings |
| `shared:sdk` | `sharedModule()` (Koin), `LocationHub` (one shared GPS and compass subscription), `MapStyle` (MapLibre style JSON), `Presenters` (screen models for iOS), and in iosMain `BadiyaSdk`, `IosLocation`, `IosPackDownloader` | domain, data, Koin |
| `androidApp` | Compose UI, view models (`ui/AppViewModels.kt`), platform adapters, `RecordingService` | sdk, MapLibre Android, Play location, WorkManager |
| `iosApp` | SwiftUI views; `AppModel` and `Live<T>` hold the state | `BadiyaKit.xcframework`, MapLibre iOS (SPM) |

## Domain packages (`com.perfecta.badiya.domain`)

| Package | Main types | Covers |
|---|---|---|
| `geo` | `GeoPoint`, `Geo` (haversine, bearing, destination, cross-track) | Maths for everything else |
| `text` | `ArabicText.fold`, `normalizeDigits` | Arabic search, Arabic-Indic digits |
| `navigation` | `GoTo`, `GoToStatus`, `Cardinal`, `RelativeDirection`, `Qibla`, `Format` | NAV, CMP |
| `coordinates` | `CoordinateParser` (decimal, DMS, DDM, Garmin compact, UTM, map links, `geo:` links, swap detection), `CoordinateFormatter`, `Utm` | CRD |
| `tracks` | `RecordTrack`, `FixFilter`, `StopDetector`, `TrackStatsAccumulator`, `Trackback`, `Gpx` | TRK |
| `places` | `Place`, `PlaceKind`, `PlaceCategory`, `PlaceQueries` (nearby, search) | PLC |
| `car` | `ParkedCar`, `carGuidance` | CAR |
| `almanac` | `PrayerTimesCalculator` (Umm al-Qura), `Anwa` (tawali', seasons, durur), `Moon`, `Sky`, `GetToday` | SKY, CMP |
| `rain` | `RainGrid`, `NearestRain` | WX (data arrives in v1.1) |
| `packs` | `Catalog`, `RegionInfo` (country, provinces, outline), `PackInfo`, `PackKind`, `PackPlanner`, `MapRegions` (region under a point, map download offer, preview packs, country grouping), `Outline` | PCK, MAP-10..12 |
| `settings` | `AppSettings`, `FeatureFlags` | APP |

## Key flows

**Recording a track (TRK-01..03).** The user presses record. On Android, `RecordingController` starts `RecordingService`, a foreground location service. On iOS, `BadiyaSdk.startRecording` turns on background location updates. Each fix goes through `RecordTrack.onFix` → `FixFilter` → `TrackRepository.appendPoint`, which writes to SQLite before returning. On the next launch, `RecordTrack.restore()` continues an unfinished track with the next sequence number. Stats are recomputed every 10 points, and `StopDetector` records stops longer than 5 minutes within 30 m.

**Map packs (PCK).** `SqlPackRepository.refreshCatalog()` fetches `catalog.json` and caches it in settings. `PackInstaller.download(region)` runs `PackPlanner` (skips installed packs and Pro packs, and checks free space with a 200 MB margin), registers each pack, then calls the platform `PackDownloader`: WorkManager with HTTP Range resume on Android, URLSession on iOS. When a file arrives, `PackInstaller.onDownloaded` checks its size and SHA-256. Place-index GeoJSON is imported into the `place` table so search works offline. Only then is the pack marked `READY`. `MapStyle.build` turns the ready packs into a MapLibre style with `pmtiles://file://` sources and the label glyphs bundled in the app.

**The map before and after a download (MAP-10..12).** `MapStyle.build` stacks three layers of data. The bundled overview map (`overview` source, zoom 0–8, copied from the app's assets or bundle) draws below zoom 9, with regions on the device tinted from the `regions` GeoJSON source (`MapStyle.regionsGeoJson`). Region packs draw from zoom 9: local files, or, while online and allowed, the catalog URLs of regions not on the device (`MapRegions.previewPacks`, streamed with `pmtiles://https`, never cached). The app reports the camera; `MapRegions.offer` returns the region under the map centre whose base map is missing, which the map shows as a card with size, Download and progress. Regions are grouped by `country` on the packs screen (`MapRegions.byCountry`); a region's `polygon` (from the catalog) decides containment, so Saudi Arabia's five parts do not overlap.

**Navigation (NAV, TRK-06).** `GoTo.status(user, heading, speed)` gives the distance, bearing, cardinal word, a relative direction when the compass is available, and the arrival time. `Trackback` walks the recorded line in reverse with a 60 m look-ahead and reports when the user is off the track (100 m by default, set in Settings).

**Today (CMP, SKY).** `GetToday(now, position, zone)` combines the Hijri date (from the platform calendar), the tali', season and astronomical season, the prayer times, the moon and the durur count. The compass and calendar screens show it.

## Data model

SQLDelight files: `Track.sq` (track, track_point, track_stop), `Place.sq`, `Car.sq` (a single row), `Pack.sq`. Pack files live in `<files>/packs/<version>/<region>/<kind>.pmtiles|.geojson`. The catalog format is described in `docs/SRS.md` §6.2 and written by `data-pipeline/pipeline/catalog.py`.

## Platform adapters

| Port | Android | iOS |
|---|---|---|
| `LocationSource` | `FusedLocationSource`; falls back to the raw GPS provider without Play services | `IosLocation` (CLLocationManager) |
| `HeadingSource` | `SensorHeadingSource` (rotation vector + `GeomagneticField` declination) | `IosLocation` (true heading) |
| `PackDownloader` | `WorkManagerPackDownloader` + `PackDownloadWorker` | `IosPackDownloader` |
| `HijriCalendar` | `IcuHijriCalendar` (ICU islamic-umalqura) | `FoundationHijriCalendar` |

## iOS bridge

Swift only sees what `BadiyaSdk` exposes:

- Screen models as plain data classes (`TodayUi`, `PlaceRowUi`, `GuidanceUi`, `CarUi`, and so on) from `Presenters`.
- Live data through `watchX(onEach:)`. Each returns a `Watch` that the Swift `Live<T>` cancels when the view goes away.
- Ids as strings instead of Kotlin enums (`placeKindIds`, filter and format ids).
- Callbacks instead of `suspend` functions (`loadTrackback`, `loadGpx`, `stopRecording(done:)`).

This avoids SKIE's Swift layer, which did not reach Swift in this build.

## Not built yet (by design)

Rain grids and Pro pack signing arrive in v1.1 as a small serverless function and a scheduled job. Accounts and backup arrive in v1.2 as a Ktor API. See `docs/SRS.md` §8 and `docs/status.md`.
