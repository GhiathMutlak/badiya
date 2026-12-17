# Status

As of 2026-12-17. Update this file whenever something lands, gets tested in the field, or is found broken.

## Built and passing CI

| Area | State | Evidence |
|---|---|---|
| Shared domain (navigation, coordinates, tracks, places, car, almanac, rain, packs) | Done | 33 tests in `shared/domain` commonTest, including prayer times within 2 minutes of Adhan for Riyadh, Makkah and Doha |
| Shared data (SQLDelight, repositories, catalog, pack checks, place import, Hijri) | Done | `shared/data` tests: recording survives a process restart, catalog parsing, SHA-256, place index |
| SDK (Koin, MapStyle, LocationHub, Presenters, iOS bridge) | Done | `shared/sdk` tests, `MapStyleTest` |
| Android app, all screens | Built | CI `assembleDebug`; Robolectric screenshots of 13 screens on the `screenshots` branch |
| iOS app, all screens | Builds and links | CI macOS job: `BadiyaKit.xcframework` and the Xcode simulator build |
| Data pipeline | Working: 16 regions in parallel jobs, the overview map, catalog with countries and outlines | Run 49982339906 (17 Dec 2026): Saudi Arabia in five parts (106–182 MB each), UAE 123 MB, Oman 249 MB, Jordan 115 MB, Qatar 37 MB, Bahrain 8 MB, Syria 260 MB, Lebanon 112 MB, Egypt in four parts (Sinai 50, Western Desert 110, Cairo and Delta 117, Upper Egypt 117 MB); overview 6.7 MB. Landmarks are one point per place (e.g. centre of Saudi Arabia: 11,958 OSM features became 7,795 places; 1,349 gazetteer duplicates dropped). NGA GNS still unreachable from runners |
| Map before a download (MAP-10..13) | Built on both platforms; shared logic tested | Overview map bundled at build time, online preview, download offer card (screenshots 14 and 15), regions tinted, packs grouped by country, tappable reserves, open in another app. Not yet seen on a phone |

## Field-test findings

| Date | Finding | State |
|---|---|---|
| 2026-12-16 | Map tab crashed after a region download: `MapLibreConfigurationException`, MapView created before `MapLibre.getInstance` | Fixed: `MapLibre.getInstance(this)` in `BadiyaApp.onCreate` |
| 2026-12-17 | Status icons over map labels; dots along every wadi and dune; Latin names in Arabic; app opened on the compass | Done (D14–D16); new countries Syria, Lebanon, Egypt (D17). Needs a re-download of regions to get one-point landmarks |
| 2026-12-17 | Competitor recording: the map is empty before a download, and Saudi Arabia is one 1.17 GB download | Done: overview map, online preview, download offer on the map, Saudi Arabia in five parts |
| 2026-12-16 | Nothing told the user a region download had finished | Fixed: Android notification "<country> map is ready" (tap opens the map), a banner on the packs screen, "Ready offline" on the region card with an Open the map button; banner on iOS too |

## Never tested yet (highest risk first)

1. **On a real Android phone:** GPS fixes, the compass (declination, phone held upright or flat), recording with the screen off on Samsung and Xiaomi battery savers, the foreground notification actions, pack download and resume over a weak connection, MapLibre rendering the real PMTiles with the dark style and Arabic labels.
2. **The iOS app running at all:** it builds on CI but has not been launched. Check MapLibre's `pmtiles://` support on iOS, the bundle glyph path, fonts, background location, and the URLSession download.
3. **Field accuracy:** trackback guidance, stop detection thresholds (30 m / 5 min), the off-track alert (100 m), straight-line ETA.
4. **Data quality in the test area:** about 1,000 OSM landmarks, mostly fuel stations, and many without names; rawdas and wells are thin. Check the coverage report in the pack build summary.
5. **Almanac tables:** tawali', seasons and durur follow the common Najdi reckoning and need a local expert. Moon mansion origin (25°) is an estimate.

## Known gaps

- Rain: the screen says data arrives in v1.1; no rain grid source or job exists yet.
- iOS sky screen is simpler than Android's (no tap for star details).
- iOS settings change language only through the system Settings app; Android switches in-app.
- iOS pack downloads have no progress reporting and are not background URLSession downloads.
- Not designed or built: emergency card (SAF), wildlife (WLD), a dedicated attributions page (attributions are listed on the packs screen), CarPlay or Android Auto.
- No crash reporting yet (Sentry or Crashlytics were planned).
- No release signing configs, store listings or privacy policy page.
- GPX waypoints import as places of kind OTHER.

## Next steps

| # | Step | Owner |
|---|---|---|
| 1 | Install the debug APK (CI artifact `badiya-debug-apk`), download a country (Bahrain or Qatar is quickest), test outdoors; file issues | Ghiath |
| 2 | Run the iOS app on an iPhone from Xcode; fix whatever breaks first | Ghiath + agent |
| 3 | Review the five screens not on the canvas (tracks, place editor, packs, settings, onboarding) | Ghiath |
| 4 | Decide whether Saudi Arabia's 1.17 GB is acceptable, or split it into smaller areas / use a coarser hillshade and 100 m contours | Ghiath decides, agent implements |
| 5 | Tester interviews: what they use today, where it fails, would they pay (`docs/market-research.md`) | Ghiath |
| 6 | Add crash reporting and a privacy policy; prepare store listings | Agent |
| 7 | Emergency card and SMS location share (SAF) | Agent, after design |
| 8 | v1.1: rain grids (GPM IMERG) and the Pro pack-link function, once payments are possible | Later |
| 9 | Settle the legal payment route; then switch Pro on | Ghiath |
