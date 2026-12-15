"""Offline satellite imagery pack from Sentinel-2 (spec MAP-04, a Pro pack).

Finds the least-cloudy recent Sentinel-2 L2A scene for each 100 km grid tile
in the region (Earth Search STAC on AWS open data), mosaics their ready-made
true-colour ("visual") COGs and writes JPEG raster tiles.
Attribution required in the app: "Contains modified Copernicus Sentinel data".

Usage: python -m pipeline.imagery <region-id> [months-back]
"""
from __future__ import annotations

import datetime as dt
import subprocess
import sys

from pipeline.common import DATA, OUT, get_region

STAC = "https://earth-search.aws.element84.com/v1"


def pick_best(items: list[dict]) -> list[dict]:
    """Keep the least-cloudy item per grid tile."""
    best: dict[str, dict] = {}
    for it in items:
        props = it["properties"]
        key = props.get("grid:code") or props.get("s2:mgrs_tile") or it["id"].split("_")[1]
        cc = props.get("eo:cloud_cover", 100)
        if key not in best or cc < best[key]["properties"].get("eo:cloud_cover", 100):
            best[key] = it
    return sorted(best.values(), key=lambda i: i["id"])


def main(region_id: str, months: int = 12) -> None:
    from pystac_client import Client  # imported here so tests don't need it

    region = get_region(region_id)
    end = dt.date.today()
    start = end - dt.timedelta(days=30 * months)
    search = Client.open(STAC).search(
        collections=["sentinel-2-l2a"], bbox=region["bbox"],
        datetime=f"{start}/{end}", query={"eo:cloud_cover": {"lt": 5}}, max_items=500)
    items = pick_best([i.to_dict() for i in search.items()])
    if not items:
        raise SystemExit("no clear Sentinel-2 scenes found")
    hrefs = ["/vsicurl/" + i["assets"]["visual"]["href"] for i in items]
    print(f"imagery: {len(items)} scenes")

    work = DATA / "imagery" / region_id
    work.mkdir(parents=True, exist_ok=True)
    out = OUT / region_id
    out.mkdir(parents=True, exist_ok=True)
    w, s, e, n = region["bbox"]
    vrt, mb = str(work / "s2.vrt"), str(work / "imagery.mbtiles")
    for cmd in (
        ["gdalbuildvrt", "-te", str(w), str(s), str(e), str(n), "-srcnodata", "0", vrt, *hrefs],
        ["gdal_translate", "-of", "MBTILES", "-co", "TILE_FORMAT=JPEG", "-co", "QUALITY=75", vrt, mb],
        ["gdaladdo", "-r", "average", mb, "2", "4", "8", "16", "32"],
        ["pmtiles", "convert", mb, str(out / "imagery.pmtiles")],
    ):
        print("+", " ".join(cmd[:4]), "...", flush=True)
        subprocess.run(cmd, check=True)


if __name__ == "__main__":
    main(sys.argv[1], int(sys.argv[2]) if len(sys.argv) > 2 else 12)
