# Status

As of 2026-12-16. Update this file whenever something lands, gets tested in the field, or is found broken.

## Built and passing CI

| Area | State | Evidence |
|---|---|---|
| Shared domain (navigation, coordinates, tracks, places, car, almanac, rain, packs) | Done | 33 tests in `shared/domain` commonTest, including prayer times within 2 minutes of Adhan for Riyadh, Makkah and Doha |
| Shared data (SQLDelight, repositories, catalog, pack checks, place import, Hijri) | Done | `shared/data` tests: recording survives a process restart, catalog parsing, SHA-256, place index |
| SDK (Koin, MapStyle, LocationHub, Presenters, iOS bridge) | Done | `shared/sdk` tests, `MapStyleTest` |
| Android app, all screens | Built | CI `assembleDebug`; Robolectric screenshots of 13 screens on the `screenshots` branch |
| iOS app, all screens | Builds and links | CI macOS job: `BadiyaKit.xcframework` and the Xcode simulator build |
| Data pipeline | Working; now builds per country (sa, ae, bh, qa, om, jo) | Run 49716929379 published the earlier test region `riyadh-east` (base 12.5 MB, contours 14 MB, hillshade 10.3 MB, landmarks, gazetteer, both place indexes); the published base pack matched its catalog size and SHA-256, and Range requests work |

## Field-test findings

| Date | Finding | State |
|---|---|---|
| 2026-12-16 | Map tab crashed after a region download: `MapLibreConfigurationException`, MapView created before `MapLibre.getInstance` | Fixed: `MapLibre.getInstance(this)` in `BadiyaApp.onCreate` |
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
| 1 | Install the debug APK (CI artifact `badiya-debug-apk`), download East of Riyadh, test outdoors; file issues | Ghiath |
| 2 | Run the iOS app on an iPhone from Xcode; fix whatever breaks first | Ghiath + agent |
| 3 | Review the five screens not on the canvas (tracks, place editor, packs, settings, onboarding) | Ghiath |
| 4 | Pick the field-test region(s); add them to `data-pipeline/config/regions.json` | Ghiath decides, agent implements |
| 5 | Tester interviews: what they use today, where it fails, would they pay (`docs/market-research.md`) | Ghiath |
| 6 | Add crash reporting and a privacy policy; prepare store listings | Agent |
| 7 | Emergency card and SMS location share (SAF) | Agent, after design |
| 8 | v1.1: rain grids (GPM IMERG) and the Pro pack-link function, once payments are possible | Later |
| 9 | Settle the legal payment route; then switch Pro on | Ghiath |
