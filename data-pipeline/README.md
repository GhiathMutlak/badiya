# Desert map data pipeline

Builds the offline map packs for the desert navigation app, every month, with no manual steps:

| Pack | Source | Licence | Pro |
| --- | --- | --- | --- |
| `base.pmtiles` – roads, tracks, wadis, labels | OpenStreetMap via Planetiler | ODbL | No |
| `places_osm.pmtiles` – wells, wadis, peaks, dunes, camps | OpenStreetMap | ODbL | No |
| `places_geonames.pmtiles` – gazetteer names (kept as a separate layer) | GeoNames | CC BY 4.0 | No |
| `contours.pmtiles`, `hillshade.pmtiles` | Copernicus DEM GLO-30 | Copernicus DEM licence | No |
| `imagery.pmtiles` (only when `"imagery": true`) | Sentinel-2 L2A, least-cloudy scene per tile | Copernicus Sentinel data terms | Yes |

It also writes `catalog.json`, the only file the app needs to list and download packs (no API server in the MVP), and a **coverage report** comparing how many wadis, wells and hills each source names in Arabic.

## Run it automatically (GitHub Actions)

The workflow is `.github/workflows/build-packs.yml` at the repo root. It runs on the 3rd of every month at 02:17 UTC, whenever `data-pipeline/` changes, or by hand (**Actions → Build map packs → Run workflow**, optionally for one region).

It publishes everything as GitHub pre-release assets, with no storage account needed:
- `packs-<YYYY.MM>`: `<region>--<pack>.pmtiles` and the place-index GeoJSON files
- `catalog`: `catalog.json`, which the apps read from `https://github.com/GhiathMutlak/badiya/releases/download/catalog/catalog.json`

The coverage table appears in the run summary, and the packs are also kept as a run artifact. To use S3-compatible storage instead (such as Cloudflare R2), add the secrets `S3_BUCKET`, `S3_ENDPOINT`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` and `PACKS_BASE_URL`.

## Add or change a region

Edit `config/regions.json`. Each region needs an `id`, Arabic and English names, a `bbox` (west, south, east, north), the Geofabrik extract it falls in (`asia/gcc-states`, `asia/jordan`, …) and the GeoNames country codes. Regions are whole countries (Saudi Arabia, UAE, Bahrain, Qatar, Oman, Jordan). An optional `dem` block picks the terrain source (`glo30` or `glo90`), contour interval and contour max zoom; country-size regions use `glo90` to keep packs small.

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
