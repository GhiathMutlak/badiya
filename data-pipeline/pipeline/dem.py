"""Contours and hillshade from Copernicus DEM GLO-30 (spec MAP-03).

Downloads the 1-degree COG tiles covering the region from the public AWS
open-data bucket, then runs GDAL. Needs: gdalbuildvrt, gdal_contour,
gdaldem, gdal_translate, gdaladdo, tippecanoe, pmtiles.

Usage: python -m pipeline.dem <region-id> [contour-interval-m]
"""
from __future__ import annotations

import subprocess
import sys

from pipeline.common import DATA, OUT, degree_tiles, download, get_region

BASE = "https://copernicus-dem-30m.s3.amazonaws.com"


def tile_name(lat: int, lon: int) -> str:
    ns = "N" if lat >= 0 else "S"
    ew = "E" if lon >= 0 else "W"
    return f"Copernicus_DSM_COG_10_{ns}{abs(lat):02d}_00_{ew}{abs(lon):03d}_00_DEM"


def tile_url(lat: int, lon: int) -> str:
    name = tile_name(lat, lon)
    return f"{BASE}/{name}/{name}.tif"


def run(*cmd: str) -> None:
    print("+", " ".join(cmd), flush=True)
    subprocess.run(cmd, check=True)


def main(region_id: str, interval: int = 20) -> None:
    region = get_region(region_id)
    w, s, e, n = region["bbox"]
    tiles = []
    for lat, lon in degree_tiles(region["bbox"]):
        p = download(tile_url(lat, lon), DATA / "dem" / f"{tile_name(lat, lon)}.tif")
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

    # Contours -> vector tiles
    contours = str(work / "contours.geojsonseq")
    run("gdal_contour", "-i", str(interval), "-a", "ele", "-f", "GeoJSONSeq", vrt, contours)
    run("tippecanoe", "-o", str(out / "contours.pmtiles"), "-l", "contours",
        "-Z", "10", "-z", "14", "--drop-densest-as-needed", "--force", contours)

    # Hillshade -> raster tiles
    hs = str(work / "hillshade.tif")
    run("gdaldem", "hillshade", "-multidirectional", "-compute_edges", vrt, hs)
    mb = str(work / "hillshade.mbtiles")
    run("gdal_translate", "-of", "MBTILES", "-co", "TILE_FORMAT=PNG8", hs, mb)
    run("gdaladdo", "-r", "average", mb, "2", "4", "8", "16")
    run("pmtiles", "convert", mb, str(out / "hillshade.pmtiles"))


if __name__ == "__main__":
    main(sys.argv[1], int(sys.argv[2]) if len(sys.argv) > 2 else 20)
