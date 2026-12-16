"""Write catalog.json: the static file the app reads to list and download packs.

This replaces an API server in the MVP (see the spec's Backend decision).

Usage: python -m pipeline.catalog <version> <base-url> [previous-catalog.json]

With a previous catalog, regions that were not built in this run (or whose
build failed) keep their previous entries, so a partial build never removes a
country from the app. Regions no longer in config/regions.json are dropped.

<base-url> is the folder holding this version's packs, e.g.
https://github.com/<owner>/<repo>/releases/download/packs-<version>
"""
from __future__ import annotations

import datetime as dt
import json
import sys

from pipeline.common import OUT, load_regions, sha256_file

# Pack file -> metadata. Licence and attribution travel with every pack so the
# app can build its attribution screen from the catalog alone.
PACKS = {
    "base.pmtiles": {"kind": "base", "pro": False, "license": "ODbL-1.0",
                     "attribution": "© OpenStreetMap contributors"},
    "places_osm.pmtiles": {"kind": "landmarks", "pro": False, "license": "ODbL-1.0",
                           "attribution": "© OpenStreetMap contributors"},
    "places_geonames.pmtiles": {"kind": "gazetteer", "pro": False, "license": "CC-BY-4.0",
                                "attribution": "GeoNames (geonames.org), CC BY 4.0"},
    # Plain GeoJSON copies of the place layers: the app imports them for offline search.
    "places_osm.geojson": {"kind": "landmarks-index", "pro": False, "license": "ODbL-1.0",
                           "attribution": "© OpenStreetMap contributors"},
    "places_geonames.geojson": {"kind": "gazetteer-index", "pro": False, "license": "CC-BY-4.0",
                                "attribution": "GeoNames (geonames.org), CC BY 4.0"},
    "contours.pmtiles": {"kind": "contours", "pro": False, "license": "Copernicus DEM licence",
                         "attribution": "Copernicus DEM © DLR e.V. 2010-2014 and © Airbus Defence and Space GmbH 2014-2018, provided under COPERNICUS by the European Union and ESA"},
    "hillshade.pmtiles": {"kind": "hillshade", "pro": False, "license": "Copernicus DEM licence",
                          "attribution": "Copernicus DEM, provided under COPERNICUS by the European Union and ESA"},
    "imagery.pmtiles": {"kind": "imagery", "pro": True, "license": "Copernicus Sentinel data terms",
                        "attribution": "Contains modified Copernicus Sentinel data"},
}


def asset_name(region_id: str, fname: str) -> str:
    """Flat file name, so packs can be hosted as GitHub release assets or in one bucket folder."""
    return f"{region_id}--{fname}"


def build(version: str, base_url: str, out_dir=OUT, previous: dict | None = None) -> dict:
    before = {r["id"]: r for r in (previous or {}).get("regions", [])}
    regions = []
    for r in load_regions()["regions"]:
        rdir = out_dir / r["id"]
        packs = []
        for fname, meta in PACKS.items():
            p = rdir / fname
            if not p.exists():
                continue
            packs.append({
                "id": f"{r['id']}/{meta['kind']}",
                **meta,
                "url": f"{base_url.rstrip('/')}/{asset_name(r['id'], fname)}",
                "bytes": p.stat().st_size,
                "sha256": sha256_file(p),
            })
        if packs:
            regions.append({"id": r["id"], "name_ar": r["name_ar"], "name_en": r["name_en"],
                            "bbox": r["bbox"], "packs": packs})
        elif r["id"] in before:
            # Not built this time: keep the packs already published, with today's names and box.
            regions.append({**before[r["id"]], "name_ar": r["name_ar"], "name_en": r["name_en"], "bbox": r["bbox"]})
    return {"schema": 1, "version": version,
            "generated_at": dt.datetime.now(dt.timezone.utc).isoformat(timespec="seconds"),
            "regions": regions}


def main(version: str, base_url: str, previous_path: str | None = None) -> None:
    previous = None
    if previous_path:
        try:
            previous = json.loads(open(previous_path, encoding="utf-8").read())
        except (OSError, ValueError):
            print(f"catalog: no usable previous catalog at {previous_path}")
    cat = build(version, base_url, previous=previous)
    (OUT / "catalog.json").write_text(json.dumps(cat, ensure_ascii=False, indent=2),
                                      encoding="utf-8")
    n = sum(len(r["packs"]) for r in cat["regions"])
    print(f"catalog: {len(cat['regions'])} regions, {n} packs -> {OUT / 'catalog.json'}")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], sys.argv[3] if len(sys.argv) > 3 else None)
