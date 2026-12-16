"""The overview map: one low-zoom PMTiles file for the whole Gulf and Levant.

The apps bundle it so the map is never empty, even before any region is
downloaded: borders, cities and towns, main roads, water, sand and protected
areas, with Arabic names. Detail comes from the region packs above zoom 9.

Steps: fetch the OSM extracts listed in config/regions.json "overview", merge
them, keep only the features a low-zoom map shows, then run Planetiler
(OpenMapTiles schema, the same as the region base packs) up to "maxzoom".

Usage: python -m pipeline.overview <planetiler.jar>
Output: out/overview/overview.pmtiles
"""
from __future__ import annotations

import subprocess
import sys

from pipeline.common import DATA, OUT, download, load_regions

GEOFABRIK = "https://download.geofabrik.de/{extract}-latest.osm.pbf"

# What a zoom 0-8 map draws. Relations are kept with their members, so
# multipolygon lakes, reserves and borders stay whole.
FILTERS = [
    "r/boundary=administrative,protected_area,national_park", "nwr/boundary=protected_area,national_park",
    "nwr/leisure=nature_reserve",
    "n/place=country,state,city,town",
    "w/highway=motorway,motorway_link,trunk,trunk_link,primary,primary_link,secondary",
    "nwr/natural=water,sand,bare_rock,wetland,desert,glacier", "nwr/water", "nwr/landuse=reservoir,residential",
    "nwr/waterway=river,riverbank,canal,wadi",
]


def config() -> dict:
    return load_regions()["overview"]


def extract_path(extract: str):
    return DATA / "osm" / f"{extract.replace('/', '_')}.osm.pbf"


def run(*cmd: str) -> None:
    print("+", " ".join(cmd), flush=True)
    subprocess.run(cmd, check=True)


def main(planetiler: str) -> None:
    cfg = config()
    inputs = []
    for e in cfg["osm_extracts"]:
        p = extract_path(e)
        if not p.exists() or p.stat().st_size == 0:
            try:
                download(GEOFABRIK.format(extract=e), p)
            except Exception as err:  # noqa: BLE001 - build from what is there
                print(f"overview: skipping {e}: {err}")
                continue
        inputs.append(str(p))
    if not inputs:
        raise SystemExit("overview: no OSM extracts available")
    work = DATA / "overview"
    work.mkdir(parents=True, exist_ok=True)
    filtered = []
    for src in inputs:
        dst = str(work / (src.rsplit("/", 1)[-1].replace(".osm.pbf", "-low.osm.pbf")))
        run("osmium", "tags-filter", src, *FILTERS, "-o", dst, "--overwrite")
        filtered.append(dst)
    merged = str(work / "overview.osm.pbf")
    run("osmium", "merge", *filtered, "-o", merged, "--overwrite")
    out = OUT / "overview"
    out.mkdir(parents=True, exist_ok=True)
    w, s, e, n = cfg["bbox"]
    run("java", "-Xmx6g", "-jar", planetiler, f"--osm-path={merged}", f"--output={out / 'overview.pmtiles'}",
        f"--bounds={w},{s},{e},{n}", "--download", "--force", f"--maxzoom={cfg['maxzoom']}",
        "--languages=ar,en", "--exclude-layers=building,housenumber,poi,aerodrome_label,aeroway,transportation_name")
    size = (out / "overview.pmtiles").stat().st_size
    print(f"overview: {size / 1e6:.1f} MB -> {out / 'overview.pmtiles'}")


if __name__ == "__main__":
    main(sys.argv[1])
