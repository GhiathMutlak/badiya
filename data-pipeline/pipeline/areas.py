"""Region outlines for regions made of whole provinces (e.g. Saudi Arabia's five parts).

A region with "admin_areas" (ISO 3166-2 codes such as "SA-01") is cut to the
union of those provinces' OSM boundaries instead of its bounding box. The
outline is written to data/areas/<region>.geojson; the OSM extract, the DEM,
the gazetteer and the catalog all use it.

Usage: python -m pipeline.areas <region-id> <osm-extract.pbf>
"""
from __future__ import annotations

import json
import subprocess
import sys
from pathlib import Path

from pipeline.common import DATA, OUT, area_path, get_region

# About 1.5 km at these latitudes: enough to close slivers between provinces
# and to overlap neighbouring regions slightly so nothing falls between them.
MARGIN_DEG = 0.015
SIMPLIFY_DEG = 0.004


def run(*cmd: str) -> None:
    print("+", " ".join(cmd), flush=True)
    subprocess.run(cmd, check=True)


def outline(features: list[dict], codes: list[str]):
    """Union of the features whose ISO3166-2 tag is in codes, slightly widened and simplified."""
    from shapely.geometry import shape
    from shapely.ops import unary_union

    parts = []
    found = set()
    for f in features:
        code = (f.get("properties") or {}).get("ISO3166-2")
        geom = f.get("geometry") or {}
        if code in codes and geom.get("type") in ("Polygon", "MultiPolygon"):
            parts.append(shape(geom))
            found.add(code)
    missing = sorted(set(codes) - found)
    if missing:
        raise SystemExit(f"areas: no OSM boundary found for {missing}")
    merged = unary_union(parts).buffer(MARGIN_DEG).simplify(SIMPLIFY_DEG, preserve_topology=True)
    return merged


def write(region_id: str, geom) -> Path:
    from shapely.geometry import mapping

    path = area_path(region_id)
    path.parent.mkdir(parents=True, exist_ok=True)
    fc = {"type": "FeatureCollection",
          "features": [{"type": "Feature", "properties": {"region": region_id}, "geometry": mapping(geom)}]}
    path.write_text(json.dumps(fc), encoding="utf-8")
    # A copy travels with the packs so the publish job can put the outline in the catalog.
    (OUT / region_id).mkdir(parents=True, exist_ok=True)
    (OUT / region_id / "area.geojson").write_text(json.dumps(fc), encoding="utf-8")
    return path


def main(region_id: str, osm_src: str) -> None:
    region = get_region(region_id)
    codes = region.get("admin_areas")
    if not codes:
        print(f"areas: {region_id} uses its bounding box")
        return
    work = DATA / "areas"
    work.mkdir(parents=True, exist_ok=True)
    admin = work / f"{region_id}-admin.osm.pbf"
    exported = work / f"{region_id}-admin.geojson"
    run("osmium", "tags-filter", osm_src, "r/ISO3166-2=" + ",".join(codes), "-o", str(admin), "--overwrite")
    run("osmium", "export", str(admin), "-f", "geojson", "--geometry-types=polygon", "-o", str(exported), "--overwrite")
    features = json.loads(exported.read_text(encoding="utf-8"))["features"]
    geom = outline(features, codes)
    path = write(region_id, geom)
    print(f"areas: {region_id} -> {path} bbox={[round(v, 3) for v in geom.bounds]}")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
