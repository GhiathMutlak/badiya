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
