# Desert Navigation App — Product Specification (iOS & Android)

Dec 2, 2026 · Ghiath Mutlak

> **Copy of record.** Exported from Claude Docs on 2026-12-16 (https://claude.ai/artifact/E1ZNN9u1e34ZUEPhctnq2J) and kept in the repo so work can continue from the terminal. From now on **this file is the source of truth**: change requirements here, in the same commit as the code that implements them.

> Where this spec and `docs/SRS.md` disagree, the SRS wins: it is newer and records the decisions taken since.

## Overview

The app is an offline-first desert navigation app for iOS and Android. It matches every feature of Desert Maps and Al-Khalawi, and adds verified tracks and offline satellite imagery. It is Arabic-first, with shared business logic in Kotlin Multiplatform and native UI on each platform.

Feature parity is the baseline, not the edge. Every feature is re-implemented with our own data and an original design. Nothing is copied from competitors' databases, content or UI.

**Target users**

| Persona | Typical trip | What they need most |
| --- | --- | --- |
| Weekend desert camper (kashta) | 1–2 nights, 1–3 vehicles, known areas | Find the camp, get back to the road, rain and season info |
| Off-road club member or convoy lead | Day or multi-day dune crossings | Reliable tracks, trackback, GPX sharing, satellite view |
| Hunter, falconer or nature watcher | Remote valleys, seasonal trips | Water sources, valleys, bird migration, star calendar |
| Hiker or explorer | Wadis and mountains on foot | Contours, elevation profile, compass, coordinates |

**Platforms and markets**

- Android 8.0 (API 26) and later, phones first, tablets supported.
- iOS 16 and later, iPhone first, iPad supported.
- CarPlay and Android Auto come later (see Release phasing).
- Launch markets: Saudi Arabia, UAE, Kuwait, Qatar, Bahrain, Oman and Jordan.

**Goals**

1. Every core function works with no network in a downloaded region.
2. Zero recorded tracks lost, including after a crash, a reboot or a dead battery.
3. Arabic-first: Arabic names, Arabic search and full RTL from day one.
4. Desert knowledge in one place: navigation plus rain, stars, calendar and prayer times.

**Non-goals**

- A social network, trip booking or club management.
- Live traffic or city turn-by-turn that competes with Google Maps.
- A replacement for satellite messengers, emergency beacons or field experience.

## Release phasing

All features in this spec ship over four releases, starting with an Android MVP. Each release opens only when the gate in the previous row is passed. Months count from the start of development and are estimates for one developer at 20–25 hours a week.

| Release | Platforms | Estimate | What ships | Gate to the next release |
| --- | --- | --- | --- | --- |
| MVP (P0) | Android | Month 5 | Offline vector maps and terrain, live position and compass, go-to point, track recording, trackback, find my car, waypoints, GPX, coordinates toolkit, desert landmark layer, Arabic and English, Pro subscription | Field test passed: zero lost tracks, every P0 flow works in airplane mode |
| v1.1 (P1) | Android + iOS | Month 8 | iOS app, offline satellite packs, elevation profile, offline search, location sharing and SMS fallback, emergency card, trip dashboard, rain history, Qibla, prayer times, Hijri calendar | iOS reaches parity with Android; crash-free sessions at 99.5% or more |
| v1.2 (P2) | Android + iOS | Month 10 | Offline road routing with voice, sky map, Tawali calendar with Al-Wasm and Suhail countdowns, moon sighting, protected areas, speed cameras, KML and KMZ, account and cloud backup | Paying users renew; the content is reviewed by a local expert |
| v2 (P3) | Android + iOS + car | Month 13+ | CarPlay and Android Auto, weather forecast and rain radar, rain alerts, bird migration and calls, community place contributions, verified track library | — |

Priorities in the requirement tables below match these releases: P0 = MVP, P1 = v1.1, P2 = v1.2, P3 = v2.

## Functional requirements

The app has 10 modules and 68 requirements. The From column shows where a feature comes from: DM = in Desert Maps, KH = in Al-Khalawi, New = ours. Unless a requirement says otherwise, "works offline" means it works in airplane mode inside a downloaded region.

### 3.1 Maps and layers

| ID | Requirement | Pri | From | Acceptance criteria |
| --- | --- | --- | --- | --- |
| MAP-01 | Offline vector base map built from OpenStreetMap, downloaded as region packs | P0 | DM | In airplane mode the map renders at every zoom level inside the region |
| MAP-02 | Pack manager: download, pause, resume, update, delete; size shown before download; storage used per pack | P0 | DM | An interrupted download resumes from where it stopped; the size estimate is within 10% |
| MAP-03 | Terrain layer: contour lines and hillshade from elevation data; contour interval 10, 20 or 50 m | P0 | DM | Contours and hillshade show offline and can be toggled separately |
| MAP-04 | Offline satellite imagery layer, downloaded per region | P1 | DM | Imagery shows in airplane mode; switching layers takes under 1 s |
| MAP-05 | Desert landmark layer: dirt tracks, wadis, wells and water sources, mountains, dunes, camps, each with its own icon and Arabic name | P0 | KH | Every landmark type has a distinct icon; the Arabic name shows when known |
| MAP-06 | Protected area boundaries with name and rules note | P2 | DM | Boundaries show offline; tapping one opens its details |
| MAP-07 | Speed camera locations on paved roads | P2 | DM | Cameras show offline; an optional alert sounds when approaching |
| MAP-08 | Map styles: day, night and high-contrast for direct sunlight | P1 | New | Style changes apply without a reload; night style follows the system setting |
| MAP-09 | Map orientation: north-up or heading-up | P0 | DM | Heading-up rotates smoothly with no jitter at walking speed |
| MAP-10 | Optional online layers when a connection exists | P3 | New | Online layers never replace or remove offline packs |

### 3.2 Location and navigation

| ID | Requirement | Pri | From | Acceptance criteria |
| --- | --- | --- | --- | --- |
| NAV-01 | Live position with accuracy circle, heading arrow and fix status (no fix, weak, good) | P0 | DM | Fix status is always visible on the map screen |
| NAV-02 | Compass with bearing and distance to the selected target; true or magnetic north | P0 | DM, KH | Bearing to target matches a reference app within 2° |
| NAV-03 | Go-to point: straight-line navigation to any waypoint or coordinate, with distance, bearing, ETA and cross-track error | P0 | DM | Starts in at most 2 taps from a waypoint or a pasted coordinate |
| NAV-04 | Offline road routing for car, 4x4 and walking, with automatic rerouting | P2 | DM | A route over 300 km is calculated offline in under 5 s on a mid-range phone |
| NAV-05 | Voice guidance in Arabic and English for routes and go-to distance callouts | P2 | New | Voice keeps working with the screen locked |
| NAV-06 | Trip dashboard: speed, max and average speed, altitude, odometer, moving time | P1 | DM | All values update at least once a second while moving |
| NAV-07 | Last known position and time since last fix when the GPS signal is lost | P0 | New | Shown within 5 s of losing the fix, clearly marked as old |
| NAV-08 | Multi-point distance measurement on the map | P0 | DM | Total and per-segment distances shown; points can be moved |
| NAV-09 | Coordinates panel over the map, in the user's chosen format | P0 | DM | Tapping it copies the coordinates |
| NAV-10 | CarPlay and Android Auto | P3 | DM | Map, go-to and trackback usable from the car screen |

### 3.3 Tracks and waypoints

| ID | Requirement | Pri | From | Acceptance criteria |
| --- | --- | --- | --- | --- |
| TRK-01 | Track recording in the background with the screen off; survives the app being killed or the phone rebooting | P0 | DM, KH | A 4-hour drive with the screen off has no gap longer than 60 s on the reference phones |
| TRK-02 | Trackback: navigate back along a recorded track in reverse | P0 | DM, KH | Off-track alert when more than a set distance away (default 100 m) |
| TRK-03 | Automatic stop points when stationary longer than a set time (default 5 min) | P1 | KH | Stops appear on the track with arrival time and duration |
| TRK-04 | Find my car: save the vehicle position with one tap, then navigate back to it | P0 | KH | Saving takes one tap from the map screen with no typing |
| TRK-05 | Waypoints with name, icon, colour, notes and photos, grouped in collections | P0 | DM, KH | Waypoints sort by distance from the current position |
| TRK-06 | GPX import and export | P0 | DM | Round trip GPX to app to GPX loses no points, times or names |
| TRK-07 | KML and KMZ import and export | P2 | DM | Same round-trip test as TRK-06 |
| TRK-08 | Track statistics and elevation profile | P1 | DM | Profile shows distance, ascent, descent, min and max altitude |
| TRK-09 | Follow an imported track, with an off-track alert | P1 | New | Alert by sound and vibration; distance threshold is adjustable |

### 3.4 Coordinates toolkit

| ID | Requirement | Pri | From | Acceptance criteria |
| --- | --- | --- | --- | --- |
| CRD-01 | Input and display in decimal degrees, DMS, degrees-decimal minutes, UTM and MGRS | P0 | DM, KH | Every format converts to every other with no loss beyond display precision |
| CRD-02 | Smart paste: find coordinates inside mixed text such as a WhatsApp message | P0 | KH | Finds coordinates in a test set of 50 real messages with at least 95% success |
| CRD-03 | Detect swapped latitude and longitude and offer a correction | P0 | KH | A swapped pair that falls outside the region triggers a one-tap fix |
| CRD-04 | Open Google Maps and Apple Maps links, and read Garmin and OsmAnd formats | P0 | KH | Shared links open straight to the point in the app |
| CRD-05 | Converter screen between all formats | P0 | KH | Works offline; copy and share each result |
| CRD-06 | Accept Arabic-Indic digits and Arabic punctuation in coordinate input | P0 | New | ٢٤٫٧١ is read the same as 24.71 |

### 3.5 Places and search

| ID | Requirement | Pri | From | Acceptance criteria |
| --- | --- | --- | --- | --- |
| PLC-01 | Our own desert place database: wells, wadis, mountains, camps, landmarks; sourced independently | P0 | KH | Every place stores its source and the date it was last checked |
| PLC-02 | Offline search in Arabic and English, normalising alef, hamza, ta marbuta and ya | P1 | New | Searching ابار finds آبار; results in under 300 ms |
| PLC-03 | Place details: name, type, coordinates, source, last verified date, distance and bearing from you | P0 | New | Navigate and share are one tap from details |
| PLC-04 | Nearby list sorted by distance, filterable by type | P0 | DM | Updates as the user moves |
| PLC-05 | Users suggest a new place or a correction, reviewed before publishing | P3 | DM | Suggestions queue offline and send when a connection returns |

### 3.6 Sharing and safety

| ID | Requirement | Pri | From | Acceptance criteria |
| --- | --- | --- | --- | --- |
| SAF-01 | Share current location or any point as a link and as plain coordinates | P1 | DM | The receiver can open it without the app installed |
| SAF-02 | SMS fallback: write an SMS with coordinates when there is no data connection | P1 | New | The SMS is under 160 characters and readable without the app |
| SAF-03 | Trip plan: share route, planned return time and vehicle details with contacts before leaving | P2 | New | Sends as one message through any messaging app |
| SAF-04 | Emergency card: coordinates in large text, last fix time, the country's emergency numbers | P1 | New | Opens in at most 2 taps from any screen |
| SAF-05 | Safety notice and data source with date on every track and route | P0 | New | No track or route is shown as "safe" or "passable" |
| SAF-06 | Low-battery mode: lower GPS rate and warn at 20% | P1 | New | Recording continues in low-battery mode with a longer interval |

### 3.7 Rain and weather

| ID | Requirement | Pri | From | Acceptance criteria |
| --- | --- | --- | --- | --- |
| WX-01 | Rainfall history map for the last 84 days, filtered by date range and amount | P1 | KH | Syncs when online and stays viewable offline; shows the date of the last sync |
| WX-02 | Distance and bearing to the nearest rain area, with go-to | P1 | KH | One tap from a rain area to navigation |
| WX-03 | Weather forecast: temperature, wind and dust, cached for offline use | P3 | DM | Shows how old the cached forecast is |
| WX-04 | Live rain radar when online | P3 | DM | Clearly marked as online-only |
| WX-05 | Rain alerts for areas the user saves | P3 | New | Push alert within 24 h of rain in a saved area |

### 3.8 Sky, calendar and prayer

| ID | Requirement | Pri | From | Acceptance criteria |
| --- | --- | --- | --- | --- |
| SKY-01 | Qibla direction and distance to Mecca | P1 | DM, KH | Warns when magnetic interference makes the compass unreliable |
| SKY-02 | Prayer times by location, offline, with a selectable calculation method | P1 | KH | Times match the official Umm al-Qura times within 2 minutes |
| SKY-03 | Hijri calendar shown beside the Gregorian date | P1 | KH | Uses the Umm al-Qura calendar |
| SKY-04 | Sky map: stars, constellations, planets and galaxy direction, with an optional camera overlay | P2 | KH | Works offline using the phone's position and sensors |
| SKY-05 | Tawali (rising stars) calendar with countdowns to Al-Wasm and Suhail | P2 | KH | Content reviewed by a local expert before release |
| SKY-06 | Moon phase and crescent visibility | P2 | KH | Shows the expected visibility for the user's location |
| SKY-07 | Sunrise, sunset and twilight times | P1 | New | Shown on the map screen as time left until sunset |

### 3.9 Wildlife

| ID | Requirement | Pri | From | Acceptance criteria |
| --- | --- | --- | --- | --- |
| WLD-01 | Bird migration calendar by region and month | P3 | KH | Content reviewed by an expert; source shown |
| WLD-02 | Bird call recordings that play offline | P3 | KH | Every recording has a licence that allows commercial use |

### 3.10 App, account and settings

| ID | Requirement | Pri | From | Acceptance criteria |
| --- | --- | --- | --- | --- |
| APP-01 | Arabic and English with full RTL support | P0 | New | Every screen passes an RTL review; no clipped Arabic text |
| APP-02 | Units: kilometres or miles, metres or feet, km/h or mph | P0 | DM | The change applies everywhere at once |
| APP-03 | Optional account with backup and sync of waypoints and tracks | P2 | New | The app is fully usable without an account |
| APP-04 | Pro subscription with a free trial and restore purchases | P0 | DM | Pro unlocks without a network once bought |
| APP-05 | Onboarding: explains each permission and downloads the first region pack | P0 | New | A new user has a working offline map in under 3 minutes on Wi-Fi |
| APP-06 | Dark mode and a keep-screen-awake setting | P0 | New | Keep-awake applies only while navigating or recording |
| APP-07 | Export all user data as GPX plus a JSON backup | P1 | New | Import of the backup restores everything |
| APP-08 | In-app feedback with an optional diagnostic log | P1 | New | The log never includes location history unless the user agrees |

## Differentiators

Parity gets the app considered; these five reasons make people switch. Each one is a feature that none of the four Gulf competitors we reviewed (Desert Maps, Al-Khalawi, SAR, Al-Dalilah) clearly offers in its store listing.

1. **Verified tracks with provenance.** Every curated track shows who drove it, when, and with what vehicle type. Tracks come from partner clubs under a written licence.
2. **Offline satellite imagery per region.** Imagery is a downloadable pack, not an online layer, so dune reading works without a signal.
3. **Data freshness everywhere.** Places, tracks, rain and forecasts all show their source and age. Nothing old looks current.
4. **Seasonal desert knowledge on Android and iOS.** Rain history, Tawali and Suhail, prayer and the Hijri calendar sit next to navigation. Al-Khalawi offers these on iOS only, and we found no Android version.
5. **Safety without a network.** SMS fallback, the emergency card and the trip plan work when mobile data does not.

## Non-functional requirements

Offline reliability and track integrity come before every other quality. Targets marked "field" are starting values, to be confirmed against a baseline in the first field test.

| Area | Requirement | Target |
| --- | --- | --- |
| Offline | Every P0 feature works in airplane mode inside a downloaded region | 100% of P0 flows |
| Track integrity | Track points are saved to the local database as they arrive, not held in memory | No points lost after a crash; zero lost tracks |
| Battery | Recording at 1 point per second with the screen off | Under 5% battery per hour on reference phones (field) |
| Start-up | Cold start to a usable map | Under 2 s on a mid-range phone |
| Map rendering | Smooth pan and zoom | 60 fps on mid-range, 30 fps or better on low-end phones |
| Stability | Crash-free sessions | 99.5% or more |
| Storage | Pack size shown before download; packs can be removed one by one | Estimate within 10% |
| Privacy | Location never leaves the phone unless the user shares it; no ad SDKs; analytics are opt-in | Passes both stores' privacy reviews |
| Accessibility | Touch targets at least 48 dp on Android and 44 pt on iOS; Dynamic Type and font scaling; WCAG AA contrast | All screens |
| Localisation | Arabic and English at launch; optional Arabic-Indic digits | No hard-coded strings |
| Honest accuracy | Accuracy and the age of the fix are always shown; no fake precision | Coordinates shown to the precision the fix supports |

Reference phones for testing: one low-end and one mid-range Android phone (one of them Samsung, one Xiaomi), plus an iPhone two generations old.

## Platform-specific requirements

Both apps share their logic, but background recording, store review and car integration differ on each platform and must be built separately.

| Topic | Android | iOS |
| --- | --- | --- |
| Background recording | Foreground service of type location with a persistent notification that has Pause and Stop buttons; recording starts only from a user action | Background location mode with When In Use permission; recording starts in the foreground, and the system shows the blue location indicator |
| Permissions | Fine location only; no background location permission while the foreground service covers recording | When In Use only; ask for Always only if rain alerts need it later |
| Battery restrictions | Detect battery optimisation and guide the user to exempt the app on Samsung, Xiaomi, Huawei and Oppo | Not needed; test Low Power Mode behaviour |
| Store review | Play Console location permission declaration; prepare a demo video of the feature | Explain background location use in the review notes; prepare a demo account and video |
| GNSS detail | Satellite count and signal from GnssStatus shown in the fix indicator | No satellite count available; show horizontal accuracy only |
| Compass | Rotation vector sensor, with a calibration prompt | CLHeading, with the system calibration prompt |
| Storage | Packs in app-specific storage; allow an SD card where present | Packs in the app container, excluded from iCloud backup |
| Recording controls | Notification controls and a home-screen widget | Live Activity and Dynamic Island showing distance and time |
| Car | Android Auto, navigation category | CarPlay, which requires Apple's navigation entitlement (apply early) |
| Billing | Google Play Billing | StoreKit 2 |
| UI toolkit | Jetpack Compose, Material 3 | SwiftUI, following Apple's Human Interface Guidelines |

## Architecture and tech stack

About 70% of the code is shared Kotlin; only the UI and phone services are written twice. The server holds no user data in the MVP: it lists map packs, serves them, and turns rainfall data into daily grids.

```mermaid
flowchart LR
    subgraph Phone
      ui[Native UI<br/>Compose / SwiftUI] --> core[Shared Kotlin core]
      core --> db[(SQLite)]
      core --> packs[(PMTiles packs)]
    end
    subgraph Cloud
      catalog[catalog.json + packs<br/>static files]
    end
    subgraph Pipeline[Monthly data pipeline]
      src[OSM, GeoNames,<br/>Copernicus DEM, Sentinel-2] --> build[Planetiler, GDAL,<br/>tippecanoe]
    end
    build --> catalog
    core -. download .-> catalog
```
*One shared Kotlin core serves both native apps; the cloud only delivers data.*

The phone talks to the cloud only to download packs and rain data; everything else runs on the device.

| Layer | Choice | Why |
| --- | --- | --- |
| UI | Jetpack Compose on Android, SwiftUI on iOS | Native look and performance on each platform |
| Shared logic | Kotlin Multiplatform | Reuses your Kotlin skills; navigation, parsing and calculations are written once |
| Map engine | MapLibre Native | Open source; offline vector and raster maps on both platforms |
| Map packs | PMTiles, with MBTiles as a fallback | One file per region, served cheaply from object storage |
| Local database | SQLDelight over SQLite | Shared schema; each track point is written as it arrives |
| Settings | Multiplatform Settings library | One settings API for both apps |
| Backend | Static catalog file and packs in object storage behind a CDN; no API server in the MVP | Small and cheap to run |
| Data pipeline | Planetiler and GDAL | Free tools that run locally or in CI |
| Crash reporting | Sentry or Firebase Crashlytics | Crash reports from both platforms |
| Billing | Google Play Billing, StoreKit 2 | Native store billing on each platform |

The 70% figure is a planning estimate, not a measurement.

### Backend decision

The MVP needs no API server. A scheduled build publishes the map packs and a `catalog.json` file listing them to object storage, and the app reads both over the CDN. A server is added only when a feature needs one.

| Release | Server-side need | What runs |
| --- | --- | --- |
| MVP | Pack list and pack downloads | Static files only: `catalog.json` and PMTiles packs, rebuilt by a scheduled job |
| v1.1 | Pro-only packs (satellite, verified tracks) and daily rain grids | One small serverless function that checks the store purchase and returns a short-lived download link; the rain grids are another scheduled job |
| v1.2 | Accounts and backup of tracks and waypoints | A small Ktor API with a database |
| v2 | Community place suggestions and a review queue | Added to the same Ktor API |

## Data sources and licensing

Every data layer has a free source that allows commercial use, except curated tracks and bird recordings, which need agreements. The licences below are as understood on this date. Confirm each one against its official terms before launch.

| Layer | Source | Licence (to confirm) | Obligation or caution |
| --- | --- | --- | --- |
| Base map, roads, places | [OpenStreetMap](https://www.openstreetmap.org/copyright) | ODbL | Credit OSM on the map; share changes made to the OSM database; never download tiles in bulk from the public OSM tile servers |
| Contours and hillshade | Copernicus DEM GLO-30 | Free, commercial use allowed with attribution | Credit Copernicus in the app |
| Satellite imagery | Copernicus Sentinel-2 (10 m resolution) | Free, full and open | Credit "Contains modified Copernicus Sentinel data"; 10 m is enough for large dunes, not for single tracks |
| Rainfall history | NASA GPM IMERG | Open NASA data | Process into daily grids on our server; credit NASA |
| Prayer times | Adhan calculation library | MIT | Offer Umm al-Qura as the default method |
| Hijri calendar | Umm al-Qura calendar through the platform's calendar APIs | Part of the OS | Check against official dates each year |
| Stars | A public-domain star catalogue such as the Yale Bright Star Catalogue | Public domain (to confirm) | Tawali and Wasm content is written and reviewed by us, not copied |
| Desert places | Our own survey, OSM and partner clubs | Ours, or as agreed with each club | Do not copy competitors' place databases, such as Al-Khalawi's 60,000 locations |
| Curated tracks | Partner off-road clubs | Written licence per club | Record the driver, date and vehicle type for each track |
| Bird calls | Our own recordings, or licensed ones | Many free libraries use non-commercial licences | Use only recordings whose licence allows a paid app |

## Information architecture and screens

The app is map-first, with four tabs: Map, Saved, Tools and More. Most actions happen in bottom sheets over the map, so the map stays visible. A recording bar stays pinned above the tabs on every screen while a track is being recorded.

- **Map**: the map, layers, search, go-to, trackback, recording, find my car.
- **Saved**: tracks, waypoints, collections, import and export.
- **Tools**: compass, coordinates, measure, Qibla and prayer, rain, sky and calendar, wildlife.
- **More**: map packs, settings, Pro, account, emergency card, help.

The 26 screens below are the design brief. Design the P0 screens first, for both platforms.

| # | Screen | Tab | Pri | Key elements |
| --- | --- | --- | --- | --- |
| 1 | Onboarding and permissions | — | P0 | Value screens, location permission explained, language choice |
| 2 | First pack download | — | P0 | Region picker on a map, pack size, progress |
| 3 | Map home | Map | P0 | Position, fix status, coordinates panel, layer button, record button, find my car |
| 4 | Layer picker sheet | Map | P0 | Base map, terrain, satellite, landmarks, protected areas, night style |
| 5 | Point details sheet | Map | P0 | Name, type, coordinates, source and date, Navigate, Save, Share |
| 6 | Go-to navigation | Map | P0 | Big bearing arrow, distance, ETA, cross-track error, Stop |
| 7 | Recording active | Map | P0 | Live track line, distance, time, speed, Pause and Stop |
| 8 | Trackback | Map | P0 | Track in reverse, off-track alert, distance to start |
| 9 | Search | Map | P1 | Arabic and English search, recent searches, nearby by type |
| 10 | Route planner and turn-by-turn | Map | P2 | From and to, mode, voice toggle, next turn |
| 11 | Saved list | Saved | P0 | Tracks, waypoints, collections; sort by distance or date |
| 12 | Track details | Saved | P0 | Map preview, stats, elevation profile (P1), export, trackback |
| 13 | Waypoint editor | Saved | P0 | Name, icon, colour, notes, photos, collection |
| 14 | Import and export | Saved | P0 | GPX now, KML and KMZ later; results summary |
| 15 | Compass | Tools | P0 | Dial, bearing, target, true or magnetic north, calibration hint |
| 16 | Coordinates converter | Tools | P0 | Paste box, detected format, all formats, swap fix |
| 17 | Measure | Tools | P0 | Multi-point line on the map, segment and total distance |
| 18 | Trip dashboard | Tools | P1 | Speed, max and average, altitude, odometer, moving time |
| 19 | Qibla and prayer times | Tools | P1 | Qibla dial, today's times, Hijri date, sunset countdown |
| 20 | Rain history | Tools | P1 | Rain map, date slider, nearest rain with distance |
| 21 | Sky map | Tools | P2 | Star field, constellations, camera overlay toggle |
| 22 | Seasonal calendar | Tools | P2 | Tawali, Al-Wasm and Suhail countdowns, moon phase |
| 23 | Map packs manager | More | P0 | Installed packs, updates, sizes, storage used |
| 24 | Emergency card | More | P1 | Large coordinates, last fix time, emergency numbers, SMS |
| 25 | Settings | More | P0 | Language, units, coordinate format, keep-awake, battery mode |
| 26 | Pro paywall | More | P0 | Free versus Pro, trial, price, restore |

## Design system requirements

The design must read at a glance in harsh sun and in a moving car. Both apps share one brand. Each follows its own platform's conventions: Material 3 on Android and Apple's Human Interface Guidelines on iOS.

- **Glanceable while driving.** Distance, bearing and speed use large numerals (at least 34 pt on navigation screens). Driving controls are at least 56 dp or pt.
- **Sunlight and night.** A high-contrast day style for direct sun, and a dim night style that does not dazzle in a dark desert.
- **Colour carries meaning.** Fix status uses three fixed colours (good, weak, lost) and always pairs colour with an icon and a word.
- **Arabic typography.** Use an Arabic typeface with an open licence, such as IBM Plex Sans Arabic or Noto Sans Arabic. Set Arabic line height at least 1.5× the type size.
- **RTL rules.** Layouts mirror in Arabic; the compass, map, bearing arrows and coordinates do not. Numbers and coordinates always read left to right.
- **Map-first layout.** Content sits in bottom sheets with three heights (peek, half, full), and the map stays visible behind them.
- **Desert iconography.** One icon set for wells, wadis, dunes, camps, mountains, rain and vehicles, at the same stroke weight as the system icons.
- **Platform differences.** Android: navigation bar, floating action button for Record, Material bottom sheets. iOS: tab bar, toolbar buttons, native sheets with detents, SF Symbols where they fit.

## Monetization

Pro is priced at parity with the market, about $9.99 a year, with a 3-day free trial. Desert Maps and SAR charge $9.99 a year, so a higher price needs a feature the user can see. The free tier must stay useful for safety, so trackback and find my car are free.

| Feature | Free | Pro |
| --- | --- | --- |
| Region packs | 1 region | All regions |
| Live position, compass, go-to | Yes | Yes |
| Track recording and trackback | Yes | Yes |
| Find my car, emergency card, SMS fallback | Yes | Yes |
| Saved waypoints and tracks | Up to 20 each | Unlimited |
| GPX, KML and KMZ import and export | Import only | Import and export |
| Satellite and terrain layers | Terrain only | Both |
| Rain history, sky map, seasonal calendar | Today only | Full |
| Verified track library | Preview | Full |
| Offline routing and voice | — | Yes |

An optional one-time purchase per region, such as a verified track pack, can be tested after v1.1.

## Risks, open questions and release criteria

The biggest risk is not technical: Syria is not listed among Google Play's supported developer or merchant locations, so Pro cannot be sold until a legal way to receive payments is in place.

| Risk | Impact | Mitigation |
| --- | --- | --- |
| No Google Play merchant account from Syria; Apple status unconfirmed | Pro cannot be sold | Settle a legal option before building billing, such as a partner or company in a supported country; never register an address where you do not live |
| Scope too large for one developer: 68 requirements | Releases slip | Ship by priority; a release does not start until the previous gate passes |
| Background location rejected in store review | Launch delayed | Record only from a user action; prepare demo videos and clear review notes |
| OEM battery restrictions stop recording | Lost tracks, the core promise broken | Foreground service, battery-optimisation guidance, field tests on Samsung and Xiaomi |
| Wrong seasonal or religious content (Tawali, Wasm, prayer times) | Loss of trust | Expert review before release; show the calculation method and source |
| A licence breach in a data layer | Takedown or legal claim | Licence review per layer (Data sources section); keep attribution screens up to date |
| Club tracks not available on acceptable terms | Main differentiator lost | Sign one club before v1.1; fall back to tracks recorded by the team |
| Desert Maps adds the same differentiators | Reason to switch lost | Move fast on verified tracks; build relationships with clubs |

**Open questions**

- [ ] Which legal route will receive store payments, and on what timeline?
- [ ] Which region is the first field-test area?
- [ ] Which club will license the first verified tracks?
- [ ] Does Desert Maps' satellite layer work offline? This decides how strong differentiator 2 is.
- [ ] Who reviews the Tawali, Wasm and Suhail content?

**MVP release criteria (all must pass)**

- [ ] Every P0 requirement meets its acceptance criteria.
- [ ] Field test: at least 10 trips, zero lost tracks, no recording gap longer than 60 s.
- [ ] Crash-free sessions at 99.5% or more over the last two weeks of beta.
- [ ] Full RTL review of every screen, on Android and iOS.
- [ ] Attribution and licence screen complete for every data layer.
- [ ] Privacy policy, terms and safety notice published and linked in the app.
