# Competitor notes: "خرائط الصحراء" (knaree.com/ksa)

Source: a 92-second screen recording by Ghiath on Android, 2026-12-17, starting at his location in Homs, Syria. These notes record **ideas only**. Rule 8 still applies: we never copy this app's place names, styling, icons or wording.

## What the app is built on

- The map shows "Map data © OpenStreetMap © Organic Maps". The app is an Organic Maps (MAPS.ME) fork: a world map ships inside the app, and detailed `.mwm` region files download per region.
- Their place-name sheet says "الحقوق محفوظة لتطبيق خرائط الصحراء". The dense Arabic names are their own database layer, separate from the OSM map.

## Walk-through

| Time | What is on screen | What it tells us |
|---|---|---|
| 0:00–0:03 | Opens zoomed out over Syria with nothing downloaded. Arabic country, province and city names, main roads, tan sand seas, green-outlined protected areas | A low-zoom overview map is bundled, so the app is never blank |
| 0:04–0:24 | Zoomed to street level: plain background plus a card "سوريا · يتم التنزيل 0.31% … 48%" with a cancel button | Zooming past the overview into an uninstalled region offers (here, auto-starts) that region's download, with progress on the map |
| 0:25–0:31 | Homs street map appears. Zooming out, Syria is tinted purple | Downloaded regions are highlighted on the overview |
| 0:32–0:35 | Pans to Saudi Arabia, still on the overview map | Overview covers the whole region at low zoom |
| 0:36–0:47 | Zoom into Qassim: card "السعودية — جنوب · 245 ميغابايت · تنزيل". Behind it, hundreds of Arabic names (روضة، هجرة، شعيب، قصور … القديمة، جبال، نفود), hill triangles, water drops, and blue wadi lines | Saudi Arabia is split into sub-regions with sizes. The name layer and wadi lines show **before** the region is downloaded, so they are a separate layer |
| 0:48–0:59 | Zooming out to the whole Middle East and back in | Names thin out by zoom; the bold red names are populated or historic places, black ones are shaibs and hills |
| 1:00–1:03 | Bottom sheet "الذكاء المكاني والطبقات": satellite, spring (vegetation) detection, water detection, rain forecast, 3D terrain | Layer ideas, all paid |
| 1:04–1:05 | Compass screen: heading 105° شرق, speed, altitude 549 m, an empty "الوجهة" slot, hint "وجه شاشة الهاتف إلى السماء" | Compass with a flat-hold hint |
| 1:09–1:13 | Tapped name "قري فرزان", type "نهر": bearing arrow, decimal coordinates, share, open in another app, edit place, add a missing place. Bottom actions: save, measure distance, on foot, straight line, car route | Place sheet pattern. Type "نهر" for a wadi suggests GNS feature class STM (stream) behind their names |
| 1:14–1:17 | Every action opens "اشترك!" | Most actions are paywalled |
| 1:18–1:20 | Tapped a nature reserve polygon: name plus "محمية طبيعية" | Protected areas are tappable |
| 1:22–1:32 | Paywall: TRY 529.99 a year for rain forecasts, satellite, terrain, spring and water detection, navigation mode, location sharing, **track recording and the compass** | They charge for what Badiya keeps free (rule 2) |

On-map widgets: coordinates in degrees and decimal minutes at the top. Right column: layers globe, north arrow, trip odometer, heading, temperature, altitude. Left column: zoom, drop pin, rain, Qibla, locate.

## Ideas for Badiya

### 1. A map before any download

Three layers, from always available to most detailed:

1. **Bundled overview pack.** A Gulf and Levant PMTiles file at zoom 0–8. It has country and province borders, cities and towns, main roads, sand seas, protected areas and water, with OSM `name:ar`. It ships in the app as an asset, so the map is never empty, even offline on first launch. Built by the pipeline as its own pack; its size is still to be measured.
2. **Online preview of uninstalled regions.** MapLibre 11.7+ reads `pmtiles://https://…` directly with Range requests, and our GitHub release assets answer Range requests. While the phone is online, the map can render a region's packs straight from the catalog URLs without downloading them. These tiles are not cached, so a chip must say the view is online-only and will not be there offline (safety rule).
3. **Downloaded packs**, as today.

When the camera is past the overview's zoom inside a region that is not installed, show a card on the map: region name, size from the catalog, and a Download button. The choice of region is shared logic in `shared/domain`, like `nearestRegion`.

### 2. Split big countries

Saudi Arabia is 1.17 GB as one region. Split it into about five sub-regions along province lines:

- north: Tabuk, Al Jouf, Northern Borders, Hail;
- central: Riyadh, Qassim;
- east: Eastern Province;
- west: Makkah, Madinah;
- south: Asir, Al Baha, Jazan, Najran.

Oman could follow later. The catalog gets a `country` field so the packs screen groups sub-regions under their country. Overlapping boxes already resolve to the smallest one.

### 3. Arabic place names

- **NGA GNS** is the richest free source of Arabic-script desert names: wadis, shaibs, rawdas, wells, hills and old settlements. It has no licensing restrictions, and NGA asks for a citation. Add a `gns` gazetteer pack: Arabic native-script names only, deduplicated against GeoNames, which was largely built from GNS. Check that CI can download from geonames.nga.mil.
- **OSM** already has some GNS names for Saudi Arabia and Yemen through a community import. We keep `place=locality`, `natural=valley` and `waterway=wadi` with `name:ar`.
- The pipeline already reads Arabic GeoNames alternate names.
- Label hierarchy: populated and historic places larger, natural features smaller, and names appearing gradually from zoom 8.

### 4. Other ideas

- Highlight installed regions on the overview map.
- Download progress on the map itself.
- Wadi lines modelled from the Copernicus DEM (flow accumulation). They must be labelled as modelled, never as a passable route.
- A place sheet with a bearing arrow, distance, coordinates, share and "open in another app".
- A measure-distance tool.
- Tappable protected areas.
- Map widgets for odometer, heading and altitude.

Already in Badiya or the SRS: Qibla, rain, compass, go-to, trackback, find my car.

## Not to copy

Their place-name database, map style, icons, layer artwork and wording. Their paywall on track recording and the compass is a positioning point for us, not a model.
