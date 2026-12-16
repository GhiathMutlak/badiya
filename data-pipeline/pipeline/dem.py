"""Contours and hillshade from Copernicus DEM (spec MAP-03).

Downloads the 1-degree COG tiles covering the region from the public AWS
open-data buckets, then runs GDAL. Needs: gdalbuildvrt, gdal_contour,
gdaldem, gdal_translate, gdaladdo, tippecanoe, pmtiles.

Each region's "dem" settings pick the source and detail:
  source           glo30 (30 m, small regions) or glo90 (90 m, whole countries)
  interval         contour interval in metres
  contour_maxzoom  highest zoom of the contour tiles

Usage: python -m pipeline.dem <region-id> [contour-interval-m]
"""
from __future__ import annotations

import subprocess
import sys

from pipeline.common import DATA, OUT, area_path, degree_tiles, download, get_region, region_bbox

SOURCES = {
    # bucket, resolution code in the file names
    "glo30": ("https://copernicus-dem-30m.s3.amazonaws.com", "10"),
    "glo90": ("https://copernicus-dem-90m.s3.amazonaws.com", "30"),
}
DEFAULTS = {"source": "glo30", "interval": 20, "contour_maxzoom": 14}


def settings(region: dict) -> dict:
    cfg = {**DEFAULTS, **region.get("dem", {})}
    if cfg["source"] not in SOURCES:
        raise ValueError(f"unknown DEM source {cfg['source']!r} for region {region['id']}")
    return cfg


def tile_name(lat: int, lon: int, source: str = "glo30") -> str:
    ns = "N" if lat >= 0 else "S"
    ew = "E" if lon >= 0 else "W"
    return f"Copernicus_DSM_COG_{SOURCES[source][1]}_{ns}{abs(lat):02d}_00_{ew}{abs(lon):03d}_00_DEM"


def tile_url(lat: int, lon: int, source: str = "glo30") -> str:
    name = tile_name(lat, lon, source)
    return f"{SOURCES[source][0]}/{name}/{name}.tif"


def run(*cmd: str) -> None:
    print("+", " ".join(cmd), flush=True)
    subprocess.run(cmd, check=True)


def main(region_id: str, interval: int | None = None) -> None:
    region = get_region(region_id)
    cfg = settings(region)
    src = cfg["source"]
    interval = interval or cfg["interval"]
    bbox = region_bbox(region_id)
    w, s, e, n = bbox
    tiles = []
    for lat, lon in degree_tiles(bbox):
        # Sea tiles do not exist (HTTP 404) and are skipped.
        p = download(tile_url(lat, lon, src), DATA / "dem" / src / f"{tile_name(lat, lon, src)}.tif")
        if p:
            tiles.append(str(p))
    if not tiles:
        raise SystemExit("no DEM tiles found for region")
    work = DATA / "dem" / region_id
    work.mkdir(parents=True, exist_ok=True)
    out = OUT / region_id
    out.mkdir(parents=True, exist_ok=True)
    vrt = str(work / "dem.vrt")
    run("gdalbuildvrt", "-te", str(w), str(s), str(e), str(n), vrt, *tiles)
    area = area_path(region_id)
    if area.exists():
        # Regions made of provinces: keep only the terrain inside the outline, so
        # neighbouring regions' terrain does not overlap (or double in size).
        cut = str(work / "dem-cut.vrt")
        run("gdalwarp", "-q", "-of", "VRT", "-overwrite", "-cutline", str(area), "-crop_to_cutline",
            "-dstnodata", "-32768", vrt, cut)
        vrt = cut

    # Contours -> vector tiles
    contours = str(work / "contours.geojsonseq")
    run("gdal_contour", "-i", str(interval), "-a", "ele", "-f", "GeoJSONSeq", vrt, contours)
    run("tippecanoe", "-o", str(out / "contours.pmtiles"), "-l", "contours",
        "-Z", "9", "-z", str(cfg["contour_maxzoom"]), "--drop-densest-as-needed", "--force", contours)

    # Hillshade -> raster tiles
    hs = str(work / "hillshade.tif")
    run("gdaldem", "hillshade", "-multidirectional", "-compute_edges", vrt, hs)
    mb = str(work / "hillshade.mbtiles")
    (work / "hillshade.mbtiles").unlink(missing_ok=True)
    if area.exists():
        # Transparent outside the outline (band 2 = alpha from the nodata mask).
        run("gdal_translate", "-of", "MBTILES", "-co", "TILE_FORMAT=PNG8", "-b", "1", "-b", "mask",
            "-colorinterp_2", "alpha", hs, mb)
    else:
        run("gdal_translate", "-of", "MBTILES", "-co", "TILE_FORMAT=PNG8", hs, mb)
    run("gdaladdo", "-r", "average", mb, "2", "4", "8", "16", "32", "64")
    run("pmtiles", "convert", mb, str(out / "hillshade.pmtiles"))


if __name__ == "__main__":
    main(sys.argv[1], int(sys.argv[2]) if len(sys.argv) > 2 else None)
