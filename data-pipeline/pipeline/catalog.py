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

GNS_CITATION = ("Toponymic information is based on the Geographic Names Database, containing official standard "
                "names approved by the United States Board on Geographic Names and maintained by the National "
                "Geospatial-Intelligence Agency.")
GAZETTEER_ATTRIBUTION = "GeoNames (geonames.org), CC BY 4.0; NGA GEOnet Names Server"
# Outlines in the catalog only decide which region the camera is in, so they can be coarse.
CATALOG_SIMPLIFY_DEG = 0.02

# Pack file -> metadata. Licence and attribution travel with every pack so the
# app can build its attribution screen from the catalog alone.
PACKS = {
    "base.pmtiles": {"kind": "base", "pro": False, "license": "ODbL-1.0",
                     "attribution": "© OpenStreetMap contributors"},
    "places_osm.pmtiles": {"kind": "landmarks", "pro": False, "license": "ODbL-1.0",
                           "attribution": "© OpenStreetMap contributors"},
    "places_geonames.pmtiles": {"kind": "gazetteer", "pro": False, "license": "CC-BY-4.0",
                                "attribution": GAZETTEER_ATTRIBUTION},
    # Plain GeoJSON copies of the place layers: the app imports them for offline search.
    "places_osm.geojson": {"kind": "landmarks-index", "pro": False, "license": "ODbL-1.0",
                           "attribution": "© OpenStreetMap contributors"},
    "places_geonames.geojson": {"kind": "gazetteer-index", "pro": False, "license": "CC-BY-4.0",
                                "attribution": GAZETTEER_ATTRIBUTION},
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


def outline_rings(area_file) -> list | None:
    """The region outline as a list of polygons, each a list of rings of [lon, lat], 3 decimals."""
    if not area_file.exists():
        return None
    from shapely.geometry import shape
    geom = shape(json.loads(area_file.read_text(encoding="utf-8"))["features"][0]["geometry"])
    geom = geom.simplify(CATALOG_SIMPLIFY_DEG, preserve_topology=True)
    polys = list(geom.geoms) if geom.geom_type == "MultiPolygon" else [geom]
    out = []
    for p in polys:
        if p.area < 0.01:  # drop specks such as tiny islands; they never decide a region
            continue
        rings = [p.exterior, *p.interiors]
        out.append([[[round(x, 3), round(y, 3)] for x, y in ring.coords] for ring in rings])
    return out


def region_meta(r: dict, countries: dict, out_dir) -> dict:
    c = countries.get(r.get("country", r["id"]), {})
    meta = {"id": r["id"], "name_ar": r["name_ar"], "name_en": r["name_en"], "bbox": r["bbox"],
            "country": r.get("country", r["id"]),
            "country_name_ar": c.get("name_ar", r["name_ar"]), "country_name_en": c.get("name_en", r["name_en"])}
    if r.get("areas_ar"):
        meta["areas_ar"], meta["areas_en"] = r["areas_ar"], r.get("areas_en", "")
    rings = outline_rings(out_dir / r["id"] / "area.geojson")
    if rings:
        meta["polygon"] = rings
        xs = [pt[0] for poly in rings for pt in poly[0]]
        ys = [pt[1] for poly in rings for pt in poly[0]]
        meta["bbox"] = [min(xs), min(ys), max(xs), max(ys)]
    return meta


def overview_entry(base_url: str, out_dir, previous: dict | None) -> dict | None:
    p = out_dir / "overview" / "overview.pmtiles"
    if p.exists():
        return {"url": f"{base_url.rstrip('/')}/{asset_name('overview', 'overview.pmtiles')}",
                "bytes": p.stat().st_size, "sha256": sha256_file(p), "license": "ODbL-1.0",
                "attribution": "© OpenStreetMap contributors"}
    return (previous or {}).get("overview")


def build(version: str, base_url: str, out_dir=OUT, previous: dict | None = None) -> dict:
    before = {r["id"]: r for r in (previous or {}).get("regions", [])}
    regions = []
    cfg = load_regions()
    countries = cfg.get("countries", {})
    for r in cfg["regions"]:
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
        meta = region_meta(r, countries, out_dir)
        if packs:
            regions.append({**meta, "packs": packs})
        elif r["id"] in before:
            # Not built this time: keep the packs (and outline) already published, with today's names.
            old = before[r["id"]]
            kept = {k: v for k, v in meta.items() if k not in ("polygon", "bbox")}
            regions.append({**old, **kept, "bbox": meta["bbox"] if "polygon" in meta else old.get("bbox", r["bbox"]),
                            **({"polygon": meta["polygon"]} if "polygon" in meta else {})})
    cat = {"schema": 1, "version": version,
           "generated_at": dt.datetime.now(dt.timezone.utc).isoformat(timespec="seconds"),
           "gns_citation": GNS_CITATION,
           "regions": regions}
    ov = overview_entry(base_url, out_dir, previous)
    if ov:
        cat["overview"] = ov
    return cat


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
