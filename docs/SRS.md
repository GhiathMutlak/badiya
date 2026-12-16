# Desert Navigation App — Software Requirements Specification (SRS)

Dec 16, 2026 · Ghiath Mutlak

> **Copy of record.** Exported from Claude Docs on 2026-12-16 (https://claude.ai/artifact/Xt14moVjSHMunoag6XD7KR) and kept in the repo so work can continue from the terminal. From now on **this file is the source of truth**: change requirements here, in the same commit as the code that implements them.

## 1. Introduction

This SRS defines what Badiya (بادية) version 1 must do, on Android and iOS, so that it can be built, tested and accepted against one list of requirements. It replaces the product spec as the source of truth for development; the spec stays as background.

**Purpose.** Badiya is an offline-first desert navigation app for the Gulf. It combines offline maps, navigation and track recording with the desert knowledge people use to plan trips: rain, the anwa' calendar, the stars, prayer times and Qibla.

**Scope.**

- In scope: Android and iOS phone apps; a shared Kotlin Multiplatform core; the map data pipeline that builds offline packs; static hosting of packs and a catalog file.
- Out of scope for version 1: a social network, trip booking, club management, live traffic, and city turn-by-turn that competes with Google Maps.

**Definitions.**

| Term | Meaning |
| --- | --- |
| Pack | One region's offline map data as a PMTiles file: base map, landmarks, gazetteer, contours, hillshade or imagery |
| Catalog | `catalog.json`, the static file listing every pack with its size, sha256, licence and URL |
| Track | A recorded sequence of GNSS points with time, speed and altitude |
| Trackback | Navigating a recorded track in reverse to its start |
| Go-to | Straight-line navigation to a point, with bearing and distance |
| Tali' (الطالع) | One of the 28 anwa' stars, each ruling about 13 days of the year |
| Wasm, Murabba'aniya | Traditional Gulf seasons used to plan trips |
| KMP | Kotlin Multiplatform, used for the shared business logic |
| P0–P3 | Priority: P0 = MVP, P1 = v1.1, P2 = v1.2, P3 = v2 |

**References.**

- [Product specification](https://claude.ai/artifact/E1ZNN9u1e34ZUEPhctnq2J): background, market and business decisions.
- [Design canvas](https://claude.ai/artifact/NrBrMNFUgFmmbTV4Zqs1Tk), page "التصميم الجديد": the approved screens and the "ليل البادية" design system.
- `desert-data-pipeline` repository: builds the packs and the catalog.
- Source repository: `GhiathMutlak/badiya` (public).

## 2. Overall description

Badiya is a standalone phone app: every core function runs on the device, and the only network use is downloading packs, the catalog and rain data.

**Product perspective.** Two native apps share one Kotlin core. The core holds all business rules and data handling. Each app holds its screens, map rendering, GNSS, compass, background work and store billing. A monthly pipeline publishes packs as GitHub release assets of the app repository (object storage behind a CDN is the alternative when traffic grows).

**User classes.**

| User class | Typical use | Priority features |
| --- | --- | --- |
| Weekend camper (kashta) | 1–2 nights near a city, 1–3 vehicles | Find my car, places, rain, seasons, trackback |
| Off-road club member or convoy lead | Day or multi-day dune crossings | Tracks, GPX, go-to, compass leg, satellite imagery |
| Hunter, falconer, nature watcher | Remote valleys, seasonal | Wells, wadis, anwa', sky map, bird migration |
| Hiker | Wadis and mountains on foot | Contours, elevation, compass, coordinates |

**Operating environment.**

- Android 8.0 (API 26) or later; phones first, tablets supported.
- iOS 16 or later; iPhone first, iPad supported.
- Launch markets: Saudi Arabia, UAE, Kuwait, Qatar, Bahrain, Oman, Jordan.
- Arabic and English, Arabic by default when the device language is Arabic.

**Constraints.**

- One developer; work is delivered by priority, P0 first.
- Business logic is shared in KMP; screens are native (Jetpack Compose and SwiftUI). No shared UI.
- No map tile server and no API server in the MVP (see 7).
- Store payments cannot be received from Syria; Pro stays switched off behind a feature flag until a legal payment route exists.
- Data licences: OSM (ODbL), GeoNames (CC BY 4.0) and Copernicus terms apply; competitors' data and designs are never copied.

**Assumptions and dependencies.**

- MapLibre Native reads local PMTiles files on both platforms.
- The first field-test region is East of Riyadh until changed.
- Trail testers are available for the field test before launch.
- GitHub Actions builds and tests both apps; the iOS build needs a macOS runner.

## 3. External interface requirements

The user interface follows the approved "ليل البادية" design; the hardware, software and network interfaces are limited to what offline navigation needs.

### 3.1 User interface

- **Navigation:** five tabs, in this order: الخريطة (Map), الأماكن (Places), البوصلة (Compass), المطر (Rain), التقويم (Calendar). Android uses a Material 3 navigation bar; iOS uses a tab bar.
- **Design system:** dark-first. Colours: ليل #121B33, ليل ثانٍ #1C2744, نجم #EEF0F5, رماد #9AA3BA, سدو #C4402A (actions and recording), فيروز #4CC2B0 (navigation and targets), رمل #D9C29A (time and seasons). Fonts: Reem Kufi for titles and names, Readex Pro for UI and numbers.
- **Direction language:** every direction is a rotated arrow plus an Arabic cardinal word; every season or tali' shows "اليوم X من Y".
- **Right-to-left:** layouts mirror in Arabic; maps, the sky map and the compass never mirror; numbers and coordinates are always left-to-right.
- **Screens:** see the table in 8.2 and the design canvas.

### 3.2 Hardware interfaces

| Hardware | Use | Required |
| --- | --- | --- |
| GNSS receiver | Position, speed, altitude, accuracy | Yes |
| Magnetometer and gyroscope | Compass heading, Qibla, sky map orientation | Yes for the compass; the app works without it |
| Camera | Sky map overlay, coordinates from a photo | No |
| Storage | Map packs, up to several GB | Yes; the size is shown before download |
| SMS | Emergency location fallback | No |

### 3.3 Software interfaces

| Component | Android | iOS |
| --- | --- | --- |
| Map rendering | MapLibre Native Android, `pmtiles://file://` sources | MapLibre Native iOS, PMTiles sources |
| Location | Fused Location Provider in a foreground service | Core Location with background location mode |
| Billing (switched off at launch) | Google Play Billing | StoreKit 2 |
| Hijri calendar | ICU Umm al-Qura calendar | Calendar(.islamicUmmAlQura) |
| Shared core | Kotlin library | XCFramework with SKIE bridging |

### 3.4 Communication interfaces

- HTTPS GET only, to the CDN: `catalog.json`, pack files and, from v1.1, rain grids.
- No user data leaves the device unless the user shares a location or a GPX file.
- Downloads resume after interruption and are verified against the catalog's sha256.

## 4. Functional requirements

Version 1 has 13 features. Every requirement has an ID, a priority and an acceptance test; "offline" means airplane mode inside a downloaded region.

### 4.1 Compass hub (CMP)

| ID | Requirement | Pri | Acceptance criteria |
| --- | --- | --- | --- |
| CMP-01 | Compass dial with heading in degrees and an Arabic cardinal word; the outer ring shows the 28 anwa' with the current tali' lit | P0 | Heading matches a reference compass within 3° after calibration |
| CMP-02 | Qibla marker on the dial, with bearing and distance to Mecca | P0 | Bearing within 1° of the great-circle value |
| CMP-03 | Header with weekday, Umm al-Qura Hijri date, Gregorian date and current tali' | P0 | Hijri date matches the official Umm al-Qura calendar |
| CMP-04 | Countdown to the next prayer and a timeline of the day's six times | P0 | Times within 2 minutes of official Umm al-Qura times |
| CMP-05 | Current season with "day X of Y" and a progress bar | P0 | Season and day count match the anwa' table |
| CMP-06 | Current coordinates and altitude, with copy and share | P0 | Copy puts the coordinates in the chosen format on the clipboard |
| CMP-07 | "Save this place" and "My car" actions | P0 | Saving takes one tap |
| CMP-08 | Warning when magnetic interference makes the heading unreliable, with a calibration prompt | P0 | Shown whenever the platform reports low compass accuracy |

### 4.2 Map (MAP)

| ID | Requirement | Pri | Acceptance criteria |
| --- | --- | --- | --- |
| MAP-01 | Dark offline vector map from the region pack, with Arabic local names | P0 | Renders at every zoom level in airplane mode |
| MAP-02 | Terrain layer: contours and hillshade | P0 | Layers toggle independently, offline |
| MAP-03 | Landmark layer (wells, wadis, rawdas, dunes, camps, mountains) and gazetteer layer | P0 | Each kind has its own icon; gazetteer points are marked approximate |
| MAP-04 | Category chips: rawdas, wells and water, wadis, camps, mountains | P0 | Selecting a chip shows only that category |
| MAP-05 | Place sheet: name, kind, source, verified date, distance and direction, go and share | P0 | Opens on tap of any feature |
| MAP-06 | Long-press adds a place at that point | P0 | The new place appears in Places, "Mine" |
| MAP-07 | Map controls: zoom, north-up/heading-up, my location | P0 | Heading-up rotates without jitter at walking speed |
| MAP-08 | Offline satellite imagery layer | P1 | Shows in airplane mode; layer switch under 1 s |
| MAP-09 | Protected areas and speed cameras | P2 | Shown offline; protected areas are outlined and their names open the place sheet |
| MAP-10 | Overview map bundled in the app (zoom 0–8, Gulf and Levant): borders, cities, main roads, sand, water, protected areas, Arabic names; regions on the device are tinted on it | P0 | The map is never empty, even offline on first launch |
| MAP-11 | Online preview: while online, regions not downloaded are streamed from the catalog's packs (map and place names), with a visible "online preview" label | P1 | Can be turned off in the layers sheet; nothing streamed is presented as available offline |
| MAP-12 | Download offer on the map: from zoom 8, the region under the map centre, if not on the device, shows its name, provinces, size and a Download button, then the progress | P0 | Dismissable per session; a running download keeps showing its progress |
| MAP-13 | "Open in another app" on the place sheet (geo: URI on Android, Apple Maps on iOS) | P2 | Opens the point in another maps app |

### 4.3 Navigation (NAV)

| ID | Requirement | Pri | Acceptance criteria |
| --- | --- | --- | --- |
| NAV-01 | Live position with accuracy and fix status (strong, weak, none) | P0 | Fix status always visible on map and compass |
| NAV-02 | Go-to: straight-line navigation to any place or coordinate, with distance, bearing, ETA and cross-track error | P0 | Starts in at most 2 taps |
| NAV-03 | Last known position and age of fix when the signal is lost | P0 | Shown within 5 s of losing the fix |
| NAV-04 | Route breakdown bar: paved road, track and compass-only distances | P1 | Sums to the total route length |
| NAV-05 | Hand-off to compass guidance where no known track continues, with a notice that ground conditions are unknown | P1 | Notice shown before the compass leg starts |
| NAV-06 | Offline road and track routing with rerouting | P2 | A 300 km route computes offline in under 5 s |
| NAV-07 | Voice guidance in Arabic and English | P2 | Works with the screen locked |
| NAV-08 | Multi-point distance measurement | P0 | Per-segment and total distance shown |
| NAV-09 | CarPlay and Android Auto | P3 | Map, go-to and trackback on the car screen |

### 4.4 Tracks and recording (TRK)

| ID | Requirement | Pri | Acceptance criteria |
| --- | --- | --- | --- |
| TRK-01 | Record in the background with the screen off; survive the app being killed and the phone rebooting | P0 | 4-hour drive, screen off: no gap over 60 s on reference phones |
| TRK-02 | Each point is written to the database as it arrives | P0 | Killing the app loses at most the last point |
| TRK-03 | Live distance, speed, altitude and elapsed time | P0 | Updates at least once a second while moving |
| TRK-04 | Automatic stop points after 5 minutes stationary | P0 | Stops show arrival time and duration |
| TRK-05 | Drop a waypoint while recording | P0 | One tap, no typing |
| TRK-06 | Trackback with off-track alert (default 100 m) | P0 | Alert by sound and vibration |
| TRK-07 | Track list and details with statistics and elevation profile | P0 | Profile shows ascent, descent, min and max altitude |
| TRK-08 | GPX import and export; KML and KMZ import | P0 GPX, P2 KML | GPX round trip loses no points, times or names |
| TRK-09 | Follow an imported track with an off-track alert | P1 | Threshold adjustable |

### 4.5 My car (CAR)

| ID | Requirement | Pri | Acceptance criteria |
| --- | --- | --- | --- |
| CAR-01 | Save the car's position with one tap, with time and accuracy | P0 | Saved offline; time and accuracy shown |
| CAR-02 | Show distance, compass direction and a relative phrase ("on your left, slightly behind") | P0 | The arrow points at the car within 5° |
| CAR-03 | Estimated walking time | P0 | Based on 5 km/h |
| CAR-04 | Walk back along your own path since leaving the car | P0 | Starts trackback on the points recorded since the save |
| CAR-05 | Re-save here, delete, copy and share | P0 | Delete asks for confirmation |

### 4.6 Places (PLC)

| ID | Requirement | Pri | Acceptance criteria |
| --- | --- | --- | --- |
| PLC-01 | List of places sorted by distance, updating as the user moves, with kind icon, distance and direction word | P0 | Order and distances update at least every 10 s |
| PLC-02 | Segments: all, mine, favourites, recent | P0 | Each shows only its set |
| PLC-03 | Offline search in Arabic and English with letter normalisation (alef forms, ta marbuta, ya, tatweel, diacritics) | P0 | "ابار" finds "آبار"; results under 300 ms |
| PLC-04 | Create and edit places: name, kind, notes, colour | P0 | Edits survive an app restart |
| PLC-05 | Every place keeps its source and last-verified date | P0 | Shown on the place sheet |
| PLC-06 | Suggest a correction or new place for review | P3 | Queued offline, sent when online |

### 4.7 Coordinates (CRD)

| ID | Requirement | Pri | Acceptance criteria |
| --- | --- | --- | --- |
| CRD-01 | Display and input in decimal degrees, DMS, degrees-decimal minutes (Garmin) and UTM | P0 | Each converts to every other within display precision |
| CRD-02 | Smart paste: find coordinates inside mixed text and map links | P0 | 95% success on a test set of 50 real messages |
| CRD-03 | Detect swapped latitude and longitude and offer the corrected order | P0 | A swapped pair outside the region triggers the fix |
| CRD-04 | Accept Arabic-Indic digits and Arabic punctuation | P0 | "٢٤٫٧١" reads as 24.71 |
| CRD-05 | Show the parsed point's nearest known place, distance and direction | P0 | Shown before navigating |
| CRD-06 | Read coordinates from a photo | P2 | Works offline with on-device text recognition |

### 4.8 Rain (WX)

| ID | Requirement | Pri | Acceptance criteria |
| --- | --- | --- | --- |
| WX-01 | Accumulated rain map for the last 24 hours, the last week or the last 84 days, with a time slider | P1 | Cached grids stay viewable offline, with their update time |
| WX-02 | Nearest rain areas with amount, days ago, distance and direction, and go-to | P1 | One tap from an area to go-to |
| WX-03 | Notice that amounts are satellite estimates | P1 | Shown on the screen |
| WX-04 | Weather forecast and live radar | P3 | Marked online-only |

### 4.9 Calendar and sky (SKY)

| ID | Requirement | Pri | Acceptance criteria |
| --- | --- | --- | --- |
| SKY-01 | Today view: weekday, Hijri and Gregorian dates, tali', season, astronomical season, moon phase, prayer times | P0 | Values match 4.1 on the same day |
| SKY-02 | Seasons tab: the year's traditional seasons with dates and countdowns (Wasm, Murabba'aniya, Suhail and others) | P1 | Countdown correct to the day |
| SKY-03 | Moon mansions tab: tonight's mansion and the 28-mansion cycle | P1 | Mansion matches the moon's longitude |
| SKY-04 | Durur tab: the Durur calendar counted from Suhail's rising | P2 | Content reviewed by a local expert |
| SKY-05 | Sky map with Arabic star names, constellation lines and horizon directions | P2 | Positions within 1° for the user's location and time |
| SKY-06 | Star details: description, altitude, azimuth, magnitude and pointing hint | P2 | Values match the sky map |
| SKY-07 | Red night mode and camera overlay for the sky map | P2 | Red mode uses only red tones |

### 4.10 Map packs (PCK)

| ID | Requirement | Pri | Acceptance criteria |
| --- | --- | --- | --- |
| PCK-01 | Fetch `catalog.json` and list regions with pack sizes, grouped by country; large countries are split into parts made of whole provinces | P0 | Works with no account; the user's own country first |
| PCK-02 | Download, pause, resume and delete packs; verify each file against its sha256 | P0 | An interrupted download resumes; a corrupt file is rejected and deleted |
| PCK-03 | Show storage used per pack and free space; warn before running out | P0 | Warning before starting a download that would not fit |
| PCK-04 | Notify when a newer pack version exists | P1 | Update keeps the old pack until the new one is verified |
| PCK-05 | First-run onboarding downloads the nearest region | P0 | Working offline map in under 3 minutes on Wi-Fi |

### 4.11 Sharing and safety (SAF)

| ID | Requirement | Pri | Acceptance criteria |
| --- | --- | --- | --- |
| SAF-01 | Share a location as a map link and as plain coordinates | P0 | Opens without the app installed |
| SAF-02 | SMS fallback with coordinates when there is no data connection | P1 | Under 160 characters |
| SAF-03 | Emergency card: coordinates in large type, last fix time, the country's emergency numbers | P1 | Two taps from any screen |
| SAF-04 | No track or route is ever presented as safe or passable; data source and date shown | P0 | Reviewed on every navigation screen |
| SAF-05 | Low-battery mode: lower GNSS rate, warn at 20% | P1 | Recording continues |

### 4.12 Wildlife (WLD)

| ID | Requirement | Pri | Acceptance criteria |
| --- | --- | --- | --- |
| WLD-01 | Bird migration calendar by region and month | P3 | Source shown |
| WLD-02 | Bird calls playable offline | P3 | Every recording licensed for commercial use |

### 4.13 App and settings (APP)

| ID | Requirement | Pri | Acceptance criteria |
| --- | --- | --- | --- |
| APP-01 | Arabic and English, full RTL, follows the device language with an override | P0 | No clipped Arabic text on any screen |
| APP-02 | Units and default coordinate format | P0 | Applies everywhere at once |
| APP-03 | Keep screen awake while navigating or recording | P0 | Only during those modes |
| APP-04 | Onboarding explains each permission before asking | P0 | No permission asked without an explanation screen |
| APP-05 | Pro features behind a feature flag; billing switched off at launch | P0 | With the flag off, no paywall appears |
| APP-06 | Export all user data (GPX plus a JSON backup) and restore it | P1 | Restore brings back every track and place |
| APP-07 | Attribution and licences screen for every data layer | P0 | Lists OSM, GeoNames, Copernicus and every pack in the catalog |

## 5. Non-functional requirements

Offline reliability and track integrity outrank every other quality; a target marked "field" is confirmed against a baseline in the first field test.

| ID | Area | Requirement | Target |
| --- | --- | --- | --- |
| NFR-01 | Offline | Every P0 feature works in airplane mode inside a downloaded region | 100% of P0 flows |
| NFR-02 | Integrity | No recorded track is lost through a crash, kill, reboot or empty battery | Zero lost tracks in the field test |
| NFR-03 | Battery | Recording at 1 Hz with the screen off | Under 5% per hour on reference phones (field) |
| NFR-04 | Start-up | Cold start to a usable compass or map | Under 2 s on a mid-range phone |
| NFR-05 | Rendering | Map pan and zoom | 60 fps mid-range, 30 fps low-end |
| NFR-06 | Stability | Crash-free sessions | 99.5% or more |
| NFR-07 | Accuracy | Shared calculations (distance, bearing, UTM, prayer times) tested against reference values | Unit tests pass on JVM and iOS |
| NFR-08 | Privacy | Location stays on the device unless shared; no ad SDKs; analytics opt-in | Passes both stores' privacy reviews |
| NFR-09 | Security | HTTPS only; packs verified by sha256; no secrets in the app | Verified in code review |
| NFR-10 | Accessibility | Touch targets 48 dp / 44 pt (56 for driving controls); font scaling; WCAG AA contrast | All screens |
| NFR-11 | Localisation | Arabic and English; all strings in resource files; Arabic-Indic digits optional | No hard-coded strings |
| NFR-12 | Maintainability | Clean architecture dependency rule enforced; shared domain has no platform imports | Checked by the build |
| NFR-13 | Portability | Shared core compiles for Android, iosArm64 and iosSimulatorArm64 | CI builds all three |

**Reference phones:** one low-end and one mid-range Android phone (one Samsung, one Xiaomi) and an iPhone two generations old.

## 6. Data requirements

All user data lives in one SQLite database owned by the shared core; map data lives in pack files described by the catalog.

### 6.1 Local database (SQLDelight)

| Table | Key fields | Notes |
| --- | --- | --- |
| `place` | id, name, name\_ar, name\_en, kind, lat, lon, source, source\_id, verified\_at, notes, color, favorite, created\_at, opened\_at | User places and favourites; pack landmarks stay in the pack and are copied in only when the user saves or opens them |
| `track` | id, name, started\_at, ended\_at, state, distance\_m, ascent\_m, descent\_m | state: recording, paused, finished |
| `track_point` | track\_id, seq, time, lat, lon, alt, speed, accuracy, bearing | Primary key (track\_id, seq); written one row per fix |
| `track_stop` | track\_id, start\_time, end\_time, lat, lon | Written when a stop ends |
| `car` | lat, lon, accuracy, saved\_at, track\_id, from\_seq | One row; links to the points recorded after leaving the car |
| `pack` | id, region\_id, kind, version, url, bytes, sha256, state, local\_path, downloaded\_bytes, pro | state: available, downloading, paused, ready, failed |

Settings (language, units, coordinate format, flags) use a key-value store, not the database.

### 6.2 Catalog format

```json
{
  "schema": 1,
  "version": "2026.12",
  "generated_at": "2026-12-03T02:40:00+00:00",
  "regions": [{
    "id": "riyadh-east", "name_ar": "شرق الرياض", "name_en": "East of Riyadh",
    "bbox": [46.4, 24.6, 47.8, 25.9],
    "packs": [{
      "id": "riyadh-east/base", "kind": "base", "pro": false,
      "license": "ODbL-1.0", "attribution": "© OpenStreetMap contributors",
      "url": "https://github.com/GhiathMutlak/badiya/releases/download/packs-2026.12/riyadh-east--base.pmtiles",
      "bytes": 48213504, "sha256": "<64 hex>"
    }]
  }]
}
```

Pack kinds: base, landmarks, gazetteer, contours, hillshade, imagery (Pro). The app ignores kinds it does not know, so new kinds can ship without an app update.

### 6.3 Bundled reference data

| Data | Form | Source |
| --- | --- | --- |
| The 28 anwa' with start dates and durations | Table in the shared core | Traditional calendar, reviewed by a local expert before release |
| Traditional seasons (Wasm, Murabba'aniya and others) | Table in the shared core | Same review |
| Bright stars with Arabic names | Catalogue of about 300 stars | Public-domain star catalogue plus Arabic names |
| Country emergency numbers | Table | Official government sources |
| Map style, glyphs and icons | App assets | Our own design; Arabic font glyphs bundled |

### 6.4 Sources and licences

OpenStreetMap (ODbL), GeoNames (CC BY 4.0, kept as its own layer), Copernicus DEM and Sentinel-2 (attribution required), NASA GPM IMERG for rain from v1.1, and an in-house Umm al-Qura prayer-time calculation, checked in tests against the Adhan reference values. Every licence is confirmed before launch, and the attribution screen (APP-07) is built from the catalog.

## 7. Architecture and design constraints

Business logic is written once in Kotlin Multiplatform and follows clean architecture; each platform keeps its own screens, map, sensors and background work.

```mermaid
flowchart LR
    android[androidApp<br/>Compose, MapLibre, services] --> sdk
    ios[iosApp<br/>SwiftUI, MapLibre] --> sdk
    sdk[shared:sdk<br/>Koin, presenters, iOS bridge] --> data
    sdk --> domain
    data[shared:data<br/>SQLDelight, Ktor, Okio] --> domain
    domain[shared:domain<br/>pure Kotlin rules and ports]
```
*Module dependencies; arrows point at what a module depends on.*

Dependencies point inwards: `domain` depends on nothing, `data` implements `domain`, and the apps reach both only through `sdk`.

### 7.1 Layers

| Layer | Contains | May depend on |
| --- | --- | --- |
| Domain (`shared:domain`) | Entities, value objects, use cases, repository interfaces, ports (LocationSource, HeadingSource, PackDownloader, HijriCalendar, Clock) | Kotlin stdlib, coroutines, kotlinx-datetime |
| Data (`shared:data`) | Repository implementations, SQLDelight database, Ktor catalog client, Okio files, settings | Domain |
| Wiring (`shared:sdk`) | Koin modules, factory functions for Swift, framework export | Domain, data |
| Presentation (native) | ViewModels and screens | Domain types and use cases via sdk |
| Platform adapters (native) | GNSS, compass, background service, downloads, billing, map rendering | Domain ports |

### 7.2 Domain packages

| Package | Main use cases |
| --- | --- |
| `navigation` | Distance and bearing, cross-track error, Arabic cardinal words, relative direction phrases, ETA |
| `coordinates` | Parse (smart paste, Arabic digits, swap check), format DD, DMS, DDM and UTM |
| `tracks` | Start, record point, pause, stop, detect stops, statistics, trackback, GPX |
| `places` | Search with Arabic normalisation, nearby by distance, save and favourite |
| `almanac` | Prayer times (Umm al-Qura, in-house) and Qibla, Hijri date, tali' and seasons, moon phase and mansions, star positions |
| `rain` | Load grid, nearest rain areas |
| `packs` | Read catalog, plan downloads, verify sha256, storage |
| `settings` | Units, language, coordinate format, feature flags |

### 7.3 Constraints

- Kotlin version pinned to one supported by SKIE; upgraded only when SKIE supports the new version.
- Targets: Android, iosArm64, iosSimulatorArm64.
- Recording writes each fix through the repository immediately; nothing is buffered only in memory.
- Offline routing (NAV-06) is chosen later and may live outside the shared core.

## 8. Release plan and traceability

The shared core and the Android app are built first, then iOS screen by screen; every requirement traces to a screen, a shared package and a test.

### 8.1 Build order

1. Shared core: domain logic with unit tests, then the data layer.
2. Android: design system, then the five tabs, then the secondary screens.
3. iOS: the same screens in SwiftUI over the shared framework.
4. Field test against the MVP release criteria.

### 8.2 Screens and traceability

| Screen | Requirements | Shared package | Designed |
| --- | --- | --- | --- |
| Compass | CMP-01–08 | `navigation`, `almanac` | Yes |
| Map, place sheet, layers | MAP-01–13, NAV-01, NAV-08 | `places`, `packs`, `navigation` | Yes |
| Places, place editor | PLC-01–06 | `places` | Yes (editor: no) |
| Navigate (go-to) | NAV-02–07 | `navigation` | Yes |
| Recording, trackback | TRK-01–06 | `tracks` | Yes |
| Tracks list, track details | TRK-07–09 | `tracks` | No |
| My car | CAR-01–05 | `tracks`, `navigation` | Yes |
| Coordinates | CRD-01–06 | `coordinates` | Yes |
| Rain | WX-01–04 | `rain` | Yes |
| Calendar | SKY-01–04 | `almanac` | Yes (today tab) |
| Sky map | SKY-05–07 | `almanac.sky` | Yes |
| Packs manager, onboarding | PCK-01–05, APP-04 | `packs` | No |
| Settings, attributions, emergency card | APP-01–07, SAF-01–05 | `settings` | No |

Screens marked "No" get a design on the canvas before they are coded.

### 8.3 Tests

- **Unit tests** in `shared/domain` commonTest cover every calculation, run on the JVM and on iOS.
- **Repository tests** run against an in-memory SQLDelight driver.
- **Android UI tests** cover the recording flow, including process death.
- **Field tests** cover TRK-01, NFR-02 and NFR-03.

## 9. Decisions and open issues

The interview settled the name, the repository, the build set-up and the build order; four business questions remain open.

| Decision | Answer | Date |
| --- | --- | --- |
| App name and IDs | Badiya (بادية); `com.perfecta.badiya` on both stores | 2026-12-16 |
| Repository | `GhiathMutlak/badiya`, public | 2026-12-16 |
| Build hosts | Maven, Google and Gradle hosts allowed for local builds; CI on GitHub Actions | 2026-12-16 |
| Build order | Shared core and Android first, then iOS | 2026-12-16 |
| Architecture | KMP shared domain and data, clean architecture, native Compose and SwiftUI | 2026-12-16 |
| Backend | None in the MVP; static catalog and packs, published as GitHub release assets (object storage optional later) | 2026-12-16 |
| Prayer times | Own Umm al-Qura calculation in `shared:domain`, tested against Adhan reference values | 2026-12-16 |
| Design | "ليل البادية", five tabs | 2026-12-16 |

**Open issues**

- [ ] Legal route for receiving store payments (blocks Pro, not the MVP).
- [ ] First field-test region; East of Riyadh until confirmed.
- [ ] Local expert to review the anwa', seasons and Durur tables.
- [ ] First partner club for verified tracks.
- [x] ~~Object storage account for publishing packs~~ — packs are GitHub release assets for now; revisit if downloads grow.
