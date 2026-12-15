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

1. Create a GitHub repository and push this folder to it.
2. Open **Actions → Build map packs → Run workflow**. With no storage set up, the packs, catalog and coverage report are attached to the run as a downloadable artifact, and the coverage table appears in the run summary.
3. To publish packs for the app, create a Cloudflare R2 bucket (or any S3-compatible storage) and add these repository secrets:
   `S3_BUCKET`, `S3_ENDPOINT`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `PACKS_BASE_URL` (the bucket's public URL).
4. From then on it runs by itself at 02:17 UTC on the 3rd of every month.

## Add or change a region

Edit `config/regions.json`. Each region needs an `id`, Arabic and English names, a `bbox` (west, south, east, north), the Geofabrik extract it falls in (`asia/gcc-states`, `asia/jordan`, …) and the GeoNames country codes. The first region, `riyadh-east`, is a placeholder until the field-test area is chosen.

## Run it locally

Needs Python 3.11+, Java 21, osmium-tool, GDAL, tippecanoe and the `pmtiles` CLI.

```bash
pip install -r requirements.txt
make test                       # unit tests, no network
make build REGION=riyadh-east   # downloads and builds one region into out/riyadh-east/
make catalog BASE_URL=https://your-bucket-url
```

## What was tested

The unit tests cover the logic (feature filtering, Arabic-name detection, DEM tile names, scene choice, catalog and report). The osmium filter/export and the GDAL contour and hillshade steps were run end to end on synthetic data. Planetiler, tippecanoe, the downloads and the upload were not run here because the build environment had no internet access to those sources, so the **first GitHub Actions run is the real end-to-end test**.

## Before launch

- Confirm each licence and the exact attribution wording against the official terms (the strings live in `pipeline/catalog.py`).
- Never point the app at the public OpenStreetMap tile servers; it uses only these packs.
