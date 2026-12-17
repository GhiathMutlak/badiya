# Decisions

A log of decisions taken, newest first within each area. Add a row whenever a choice is made or changed. Keep the old row, mark it superseded, and say why.

## Product

| # | Decision | Why | Date |
|---|---|---|---|
| P1 | Name **Badiya (بادية)**; package and bundle id `com.perfecta.badiya` on both stores | Chosen by Ghiath | 2026-12-16 |
| P2 | Positioning: verified tracks with known source and date, offline satellite imagery, and seasonal desert knowledge (rain, anwa', Suhail) on both platforms | No competitor offers these together (`docs/market-research.md`) | 2026-12-02 |
| P3 | Match the core features of Desert Maps and Al-Khalawi (offline map, tracks, trackback, my car, coordinates toolkit, compass, Qibla, prayer, anwa' calendar, rain) | Parity gets the app considered; the differentiators make people switch | 2026-12-02 |
| P4 | Safety features are free forever: trackback, find my car, basic go-to, emergency card | Charging for getting home safely is wrong, and would earn bad reviews | 2026-12-02 |
| P5 | Never present a track or route as safe or passable; show the data source and date | Liability and user safety | 2026-12-02 |
| P6 | Arabic-first, RTL, English second; search folds diacritics and letter variants | The main complaint about foreign apps in the Gulf | 2026-12-02 |

## Business

| # | Decision | Why | Date |
|---|---|---|---|
| B1 | Free app with a Pro subscription at about $9.99 a year; monthly $1.99; lifetime $29.99–39.99 to test; no ads; no charge during beta | The market prices at about $10 a year; ads don't load offline | 2026-12-09 |
| B2 | **Pro stays off** (`PRO_ENABLED = false`) until a legal merchant route exists | Syria is not a supported Google Play merchant location; needs a partner or company in a supported country | 2026-12-09 |
| B3 | Later revenue: club-verified track packs, private track sets for guides, sponsored region packs | A few business deals can beat hundreds of subscriptions in a small niche | 2026-12-09 |
| B4 | Free trial length: **open**. The spec says 3 days (like Desert Maps); the later recommendation was 7 days to cover a weekend trip | Decide before Pro launches | open |

## Architecture

| # | Decision | Why | Date |
|---|---|---|---|
| A1 | Kotlin Multiplatform for business logic only; clean architecture (`domain` → `data` → `sdk`); native Compose and SwiftUI screens | Reuses Ghiath's Kotlin; native look and performance on each platform | 2026-12-16 |
| A2 | Build order: shared core and Android first, then iOS | Ghiath's strength, and the larger Gulf off-road share | 2026-12-16 |
| A3 | **No API server in the MVP.** Static `catalog.json` and PMTiles packs; v1.1 adds one serverless function (Pro links, rain grids); v1.2 adds a Ktor API for accounts | Cheapest to run, nothing to keep alive | 2026-12-09 |
| A4 | Packs are hosted as **GitHub release assets** (`packs-<version>`, `catalog`); object storage such as R2 is the fallback if traffic grows | Free, Range requests work, no account needed | 2026-12-16 |
| A5 | MapLibre Native reading local PMTiles through `pmtiles://file://`; our own downloader with SHA-256 checks (MapLibre's offline packs do not support PMTiles) | Offline maps on both platforms from one file per region | 2026-12-16 |
| A6 | Map style built in shared code (`MapStyle`), dark "ليل البادية" palette; label glyphs bundled (Noto Sans with Arabic ranges, from protomaps basemaps-assets) | No network needed for labels | 2026-12-16 |
| A7 | Our own Umm al-Qura prayer-time calculation, not the Adhan library | Avoids a library's dependency conflicts; tests compare against Adhan reference values within 2 minutes | 2026-12-16 |
| A8 | Each track point is written to SQLite before `appendPoint` returns; recording restores after process death | Zero lost tracks is a release criterion | 2026-12-16 |
| A9 | iOS bridge through `BadiyaSdk` with plain data, string ids, `watchX` callbacks and completion callbacks; no direct use of Kotlin enums, Flows or suspend functions from Swift | SKIE's Swift wrappers did not reach Swift in the XCFramework build | 2026-12-16 |
| A10 | Strings for both apps are generated from `tools/strings.py`; English is the Android fallback (`values/`), Arabic is `values-ar/` | One source for both languages and both platforms | 2026-12-16 |
| A11 | Western digits everywhere in the UI, including Arabic text | Consistency with coordinates and the design | 2026-12-16 |
| A12 | Minimum Android 8.0 (API 26), target 36, compile 37.2; iOS 17 | API 26 for variable fonts and modern location; iOS 17 for current SwiftUI APIs | 2026-12-16 |
| A13 | `MapRegions` (shared domain) decides the region under a point (outline, smallest wins), the map's download offer, preview packs, tinted regions and country grouping; both apps only display | Rule 1: one implementation, tested on the JVM | 2026-12-17 |
| A14 | The overview map is fetched at build time (Gradle task `fetchOverviewMap`; Xcode pre-build script) from the `catalog` release; a build without network simply has no overview | Keeps a 10+ MB binary out of git | 2026-12-17 |

## Data

| # | Decision | Why | Date |
|---|---|---|---|
| D1 | Sources: OpenStreetMap (ODbL), GeoNames (CC BY 4.0), NGA GNS (no restrictions, see D11), Copernicus DEM GLO-30/90, Sentinel-2 L2A. GEOSA is a candidate | Free, and commercial use is allowed | 2026-12-02 |
| D2 | OSM and GeoNames data stay in **separate packs**, never merged | Merging would put the whole database under ODbL share-alike | 2026-12-02 |
| D3 | Never use public OSM tile servers, Google Maps or Places data, or competitors' place databases | Terms of use and licences | 2026-12-02 |
| D4 | Pipeline: Planetiler 0.11.2 (Java 25), osmium, GDAL, tippecanoe; runs monthly on GitHub Actions and on every pipeline change | Free tools, no manual steps | 2026-12-16 |
| D6 | **Regions are countries:** Saudi Arabia (`sa`), UAE (`ae`), Bahrain (`bh`), Qatar (`qa`), Oman (`om`), Jordan (`jo`). Terrain uses Copernicus GLO-90 for the big countries and GLO-30 for Bahrain and Qatar; contour interval and max zoom are set per country | Ghiath's request; country packs match how users think about downloads, and 90 m terrain keeps Saudi Arabia's packs a practical size | 2026-12-16 |
| D7 | Packs build as one parallel job per country; the publish job merges with the published catalog, so a failed country keeps its last packs | Saudi Arabia alone is a long build; one failure must not remove the others | 2026-12-16 |
| D5 | ~~First region `riyadh-east`~~ — superseded by D6 | Placeholder | 2026-12-09 |
| D8 | **Saudi Arabia is five regions** made of whole provinces: north (Tabuk, Al Jawf, Northern Borders, Hail), centre (Riyadh, Qassim), east (Eastern Province), west (Makkah, Madinah), south (Asir, Al Bahah, Jazan, Najran). Outlines are cut from OSM boundaries (`admin_areas` in `regions.json`); terrain is cut to the outline. The catalog groups regions by `country` | 1.17 GB as one download was too much for mobile data; idea from the competitor recording, approved by Ghiath 2026-12-17 | 2026-12-17 |
| D9 | **Overview map** (zoom 0–8, Gulf and Levant, OSM only) is built by the pipeline and **bundled in both apps**; region packs draw from zoom 9 | The map is never empty before a download, as in the competitor; approved 2026-12-17 | 2026-12-17 |
| D10 | **Online preview** streams uninstalled regions' base, landmark and gazetteer packs with `pmtiles://https` from the catalog URLs; labelled on the map, can be turned off, never cached | Shows names and detail before download without a tile server; safety rule: nothing streamed looks offline-ready | 2026-12-17 |
| D12 | **Wikidata Arabic labels** (CC0) fill GeoNames features without an Arabic name, matched exactly by GeoNames ID (P1566) | GNS is unreachable from GitHub runners (connection reset); Wikidata is open and exact | 2026-12-17 |
| D13 | OSM extracts fall back to **openstreetmap.fr** country files when Geofabrik refuses the runner | Geofabrik refused GitHub runners for over an hour on 2026-12-16 | 2026-12-17 |
| D14 | **One point per place.** OSM wadis (many line segments) and sand seas (polygons) become one point: pieces with the same kind and name within ~2 km are one place; a mapped point wins, else the middle of the longest line, else a point inside the largest area. Unnamed lines and areas are dropped. Gazetteer points that repeat an OSM or gazetteer place of the same name nearby are dropped (radius by kind: wadi 15 km, sand 25 km, hill 2 km, settlement 3 km). The style draws only Point geometries | Ghiath, 2026-12-17: dots along every wadi and dune edge | 2026-12-17 |
| D15 | **Arabic app, Arabic names only**: map labels use `name_ar`, `name:ar` or the non-Latin local name, never a transliteration; the places list, search and nearest place leave out places known only in Latin letters (the user's own places always stay) | Ghiath, 2026-12-17 | 2026-12-17 |
| D16 | **The map is the first tab** on launch (was the compass) | Ghiath, 2026-12-17 | 2026-12-17 |
| D17 | **Syria, Lebanon and Egypt** added. Egypt is four parts by governorate: Sinai and the Canal; Western Desert (Matrouh, New Valley); Cairo and the Delta; Upper Egypt and the Red Sea | Ghiath asked for the countries; the split follows D8 | 2026-12-17 |
| D11 | **NGA GNS Arabic names** join the gazetteer pack (with GeoNames, never with OSM): they fill missing Arabic names and add new ones; Latin-only names are not used. GNS has no licence restrictions; the catalog carries NGA's citation | The richest free source of Arabic desert names; we do not copy the competitor's database (D3) | 2026-12-17 |

## Design

| # | Decision | Why | Date |
|---|---|---|---|
| G1 | Design v2 **"ليل البادية"** approved; v1 rejected for looking generic and AI-made | Studied Al-Khalawi's structure without copying its visuals | 2026-12-16 |
| G2 | Five tabs: الخريطة, الأماكن, البوصلة, المطر, التقويم; the app opens on the compass | The compass and almanac hub is what users check first | 2026-12-16 |
| G3 | Screens not on the canvas (tracks list and detail, place editor, packs, settings, onboarding) were built from the foundations and **await Ghiath's review** | They were needed to finish the flows | 2026-12-16 |
| G4 | The map's download offer card, the "online preview" chip, the overview's region tint (turquoise at 10%) and protected-area outlines (Outline `#3A476A`, dashed) use existing tokens; **they await Ghiath's review** like G3 | Built from the competitor notes on Ghiath's go-ahead | 2026-12-17 |

## Open issues

- [ ] Legal route for store payments (blocks Pro, not the MVP)
- [x] ~~First field-test region~~ — regions are countries and Saudi parts (D6, D8)
- [ ] Hosting: the online preview reads packs straight from GitHub release assets; move to object storage behind a CDN if traffic grows
- [ ] NGA GNS files: NGA resets connections from GitHub runners. Download the country files once from a normal connection and attach them to a `gns-data` release (see `data-pipeline/README.md`), or drop GNS
- [ ] A local expert to review the anwa', seasons and durur tables
- [ ] First partner club for verified tracks, with a written licence
- [ ] Free trial length (B4)
- [ ] Rain data source for v1.1 (NASA GPM IMERG is planned)
- [ ] Whether Desert Maps' satellite layer works offline (decides how strong differentiator 2 is)
