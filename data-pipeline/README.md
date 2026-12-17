# Desert map data pipeline

Builds the offline map packs for the desert navigation app, every month, with no manual steps:

| Pack | Source | Licence | Pro |
| --- | --- | --- | --- |
| `base.pmtiles` – roads, tracks, wadis, labels | OpenStreetMap via Planetiler | ODbL | No |
| `places_osm.pmtiles` – wells, wadis, peaks, dunes, camps | OpenStreetMap | ODbL | No |
| `places_geonames.pmtiles` – gazetteer names (kept as a separate layer from OSM) | GeoNames, with Arabic names from Wikidata and NGA GNS | CC BY 4.0; Wikidata CC0; GNS has no restrictions | No |
| `contours.pmtiles`, `hillshade.pmtiles` | Copernicus DEM GLO-30 or GLO-90 | Copernicus DEM licence | No |
| `imagery.pmtiles` (only when `"imagery": true`) | Sentinel-2 L2A, least-cloudy scene per tile | Copernicus Sentinel data terms | Yes |

It also builds the **overview map** (`out/overview/overview.pmtiles`, zoom 0–8 over the Gulf and Levant, OSM only), which the apps bundle so the map is never empty before a download (`make overview`; extracts listed under `overview` in `config/regions.json`).

It also writes `catalog.json`, the only file the app needs to list and download packs (no API server in the MVP), and a **coverage report** comparing how many wadis, wells and hills each source names in Arabic.

## Run it automatically (GitHub Actions)

The workflow is `.github/workflows/build-packs.yml` at the repo root. It runs on the 3rd of every month at 02:17 UTC, whenever `data-pipeline/` changes, or by hand (**Actions → Build map packs → Run workflow**, optionally for one region).

It publishes everything as GitHub pre-release assets, with no storage account needed:
- `packs-<YYYY.MM>`: `<region>--<pack>.pmtiles` and the place-index GeoJSON files
- `catalog`: `catalog.json`, which the apps read from `https://github.com/GhiathMutlak/badiya/releases/download/catalog/catalog.json`, and `overview.pmtiles`, which the app builds fetch

OSM extracts come from Geofabrik; when Geofabrik refuses the runner, `pipeline.fetch_osm` rebuilds them from openstreetmap.fr country files (GCC = six countries merged with osmium).

A run with a region list (for example `sa-c jo`) builds only those; add `overview` to the list to rebuild the overview map. The publish job keeps every region (and the overview) that was not rebuilt.

The coverage table appears in the run summary, and the packs are also kept as a run artifact. To use S3-compatible storage instead (such as Cloudflare R2), add the secrets `S3_BUCKET`, `S3_ENDPOINT`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` and `PACKS_BASE_URL`.

## Add or change a region

Edit `config/regions.json`. Each region needs an `id`, a `country` (listed under `countries`), Arabic and English names, a `bbox` (west, south, east, north), the Geofabrik extract it falls in (`asia/gcc-states`, `asia/jordan`, …) and the GeoNames country codes. Small countries are one region; Saudi Arabia is five (`sa-n`, `sa-c`, `sa-e`, `sa-w`, `sa-s`) and Egypt four (`eg-sinai`, `eg-west`, `eg-north`, `eg-south`).

A region made of whole provinces lists their ISO 3166-2 codes in `admin_areas` (for example `["SA-01", "SA-05"]`) and a province list in `areas_ar`/`areas_en`. `pipeline.areas` then cuts the outline from the OSM boundaries; the OSM extract, the terrain (transparent outside the outline), the gazetteer and the catalog all use it, and its `bbox` becomes only a fallback.

An optional `dem` block picks the terrain source (`glo30` or `glo90`), contour interval and contour max zoom; country-size regions use `glo90` to keep packs small.

## Place names

Every place is one point (decisions D14): `pipeline.osm_desert` joins the line segments and areas of one named wadi or sand sea into a single point, and `pipeline.dedupe` drops gazetteer points that repeat a nearby place with the same Arabic name.

- OSM: wells, wadis, peaks, dunes, camps and localities with `name:ar` or an Arabic `name` (`pipeline.osm_desert`).
- GeoNames: wadis, wells, hills, villages, meadows and ruins with their Arabic alternate names (`pipeline.geonames_places`).
- Wikidata (CC0): fills GeoNames features that lack an Arabic name with the Arabic label of the Wikidata item that carries the same GeoNames ID (`pipeline.wikidata_names`). Exact matches only.
- NGA GEOnet Names Server: Arabic-script names only (`pipeline.gns`). NGA's server resets connections from GitHub runners, so the step first looks for a copy on a release of this repository tagged `gns-data` (files named by FIPS code: `sa.zip`, `ae.zip`, `ba.zip`, `qa.zip`, `mu.zip`, `jo.zip`), or at `GNS_URL_TEMPLATE`. They fill GeoNames features that lack an Arabic name and add new features; matches within about 2 km are not duplicated. The GNS country file is found automatically (or set `GNS_URL`); if it cannot be fetched the step is skipped and the run summary says so.

## Run it locally

Needs Python 3.11+, Java 25 (for Planetiler 0.11.2), osmium-tool, GDAL, tippecanoe and the `pmtiles` CLI.

```bash
pip install -r requirements.txt
make test                       # unit tests, no network
make build REGION=bh   # downloads and builds one region into out/bh/
make catalog BASE_URL=https://your-bucket-url
```

## What was tested

The unit tests cover the logic (feature filtering, Arabic-name detection, DEM tile names, scene choice, catalog and report). The osmium filter/export and the GDAL contour and hillshade steps were run end to end on synthetic data. Planetiler, tippecanoe, the downloads and the upload were not run here because the build environment had no internet access to those sources, so the **first GitHub Actions run is the real end-to-end test**.

## Before launch

- Confirm each licence and the exact attribution wording against the official terms (the strings live in `pipeline/catalog.py`).
- Never point the app at the public OpenStreetMap tile servers; it uses only these packs.
