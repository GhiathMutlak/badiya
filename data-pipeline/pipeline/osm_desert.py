"""Turn OSM desert features into the landmark layer (spec MAP-05).

Input is the GeoJSON-sequence that `osmium export` writes for the filtered
region (see the Makefile `desert` target). Output keeps OSM's licence (ODbL)
and is a separate layer from the GeoNames gazetteer.

Usage: python -m pipeline.osm_desert <region-id> <input.geojsonseq>
"""
from __future__ import annotations

import json
import sys

from pipeline.common import OUT, has_arabic

# The osmium tags-filter expressions used in the Makefile, kept here as the
# single source of truth (printed by `python -m pipeline.osm_desert --filters`).
FILTERS = [
    "nwr/man_made=water_well", "nwr/natural=spring,peak,hill,valley,dune,sand,cave_entrance",
    "nwr/waterway=wadi", "nwr/place=locality,hamlet,isolated_dwelling",
    "nwr/tourism=camp_site", "nwr/historic", "nwr/amenity=drinking_water,fuel",
]


def kind_of(tags: dict) -> str | None:
    if tags.get("man_made") == "water_well":
        return "well"
    nat = tags.get("natural")
    if nat in {"spring", "peak", "hill", "valley", "dune", "cave_entrance"}:
        return {"valley": "wadi", "cave_entrance": "cave"}.get(nat, nat)
    if nat == "sand":
        return "dune"
    if tags.get("waterway") == "wadi":
        return "wadi"
    if tags.get("tourism") == "camp_site":
        return "camp"
    if "historic" in tags:
        return "historic"
    if tags.get("amenity") == "drinking_water":
        return "water"
    if tags.get("amenity") == "fuel":
        return "fuel"
    if tags.get("place") in {"locality", "hamlet", "isolated_dwelling"}:
        return "locality"
    return None


def normalize(feature: dict) -> dict | None:
    tags = feature.get("properties", {})
    kind = kind_of(tags)
    if not kind:
        return None
    local = tags.get("name")
    name_ar = tags.get("name:ar") or (local if has_arabic(local or "") else None)
    props = {
        "kind": kind,
        "name": local or name_ar or tags.get("name:en"),
        "name_ar": name_ar,
        "name_en": tags.get("name:en"),
        "source": "osm",
        "source_id": feature.get("id"),
    }
    return {"type": "Feature", "geometry": feature["geometry"],
            "properties": {k: v for k, v in props.items() if v is not None}}


# Pieces of one named place closer than this are the same place (degrees; ~2 km).
JOIN_DEG = 0.02


def _key(p: dict) -> tuple[str, str] | None:
    from pipeline.gns import normalize_ar
    name = p.get("name_ar") or p.get("name")
    if not name:
        return None
    return p["kind"], normalize_ar(name) if p.get("name_ar") else name.strip().lower()


def one_point_per_place(feats: list[dict]) -> list[dict]:
    """Every landmark becomes one point.

    OSM maps a wadi as many line segments and a sand sea as polygons, often all with
    the same name. Pieces with the same kind and name that touch or lie within
    about 2 km of each other are one place; it gets a single point: a mapped point
    with that name if there is one, else the middle of the longest line, else a
    point inside the largest area. Unnamed lines and areas are dropped (a dot on an
    unnamed sand patch says nothing); unnamed points such as wells are kept.
    """
    from shapely.geometry import shape
    from shapely.ops import linemerge, unary_union

    out, groups = [], {}
    for f in feats:
        geom = f.get("geometry") or {}
        key = _key(f["properties"])
        if key is None:
            if geom.get("type") == "Point":
                out.append(f)
            continue
        groups.setdefault(key, []).append((f, shape(geom)))
    for members in groups.values():
        # Connected groups: union the pieces widened by half the join distance.
        blobs = unary_union([g.buffer(JOIN_DEG / 2) for _, g in members])
        parts = list(blobs.geoms) if hasattr(blobs, "geoms") else [blobs]
        for part in parts:
            mine = [(f, g) for f, g in members if part.intersects(g)]
            if not mine:
                continue
            points = [(f, g) for f, g in mine if g.geom_type == "Point"]
            lines = [g for _, g in mine if g.geom_type in ("LineString", "MultiLineString")]
            areas = [g for _, g in mine if g.geom_type in ("Polygon", "MultiPolygon")]
            if points:
                base, pt = points[0]
            elif lines:
                joined = unary_union(lines)
                merged = linemerge(joined) if joined.geom_type == "MultiLineString" else joined
                longest = max(getattr(merged, "geoms", [merged]), key=lambda l: l.length)
                pt = longest.interpolate(0.5, normalized=True)
                base = mine[0][0]
            else:
                biggest = max((p for a in areas for p in getattr(a, "geoms", [a])), key=lambda a: a.area)
                pt = biggest.representative_point()
                base = mine[0][0]
            props = dict(base["properties"])
            if len(mine) > 1:
                props["parts"] = len(mine)
            out.append({"type": "Feature", "geometry": {"type": "Point", "coordinates": [round(pt.x, 6), round(pt.y, 6)]},
                        "properties": props})
    return out


def main(region_id: str, seq_path: str) -> None:
    feats = []
    with open(seq_path, encoding="utf-8") as f:
        for line in f:
            line = line.strip().lstrip("\x1e")
            if not line:
                continue
            nf = normalize(json.loads(line))
            if nf:
                feats.append(nf)
    before = len(feats)
    feats = one_point_per_place(feats)
    print(f"osm: {before} OSM features -> {len(feats)} places, one point each")
    out = OUT / region_id / "places_osm.geojson"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps({"type": "FeatureCollection", "features": feats},
                              ensure_ascii=False), encoding="utf-8")
    named = sum(1 for x in feats if x["properties"].get("name"))
    print(f"osm: {len(feats)} desert features, {named} named -> {out}")


if __name__ == "__main__":
    if sys.argv[1:] == ["--filters"]:
        print(" ".join(FILTERS))
    else:
        main(sys.argv[1], sys.argv[2])
