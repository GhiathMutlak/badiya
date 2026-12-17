"""One point per place across the gazetteer and the OSM landmarks.

GeoNames often lists the same wadi or village more than once, and many of its
places are also OSM landmarks. A gazetteer point is dropped when a place of the
same kind family and the same Arabic name is already kept nearby, OSM first
(it is the more precise layer). "Nearby" depends on the kind: a well or hill is
one spot, a wadi or a sand sea can stretch for tens of kilometres.

Runs last in the `places` target and rewrites out/<region>/places_geonames.geojson.
The OSM layer is only read (it stays a separate ODbL layer).

Usage: python -m pipeline.dedupe <region-id>
"""
from __future__ import annotations

import json
import math
import sys

from pipeline.common import OUT
from pipeline.gns import normalize_ar

# Kinds that are the same thing under different tags.
FAMILY = {"wadi": "wadi", "shaib": "wadi", "valley": "wadi", "stream": "wadi",
          "dune": "sand", "sand": "sand", "erg": "sand",
          "mountain": "hill", "peak": "hill", "hill": "hill", "ridge": "hill",
          "village": "settlement", "locality": "settlement"}
# How far apart two points with the same name can be and still be one place (km).
RADIUS_KM = {"wadi": 15.0, "sand": 25.0, "hill": 2.0, "settlement": 3.0}
DEFAULT_KM = 1.5


def family(kind: str | None) -> str:
    return FAMILY.get(kind or "", kind or "")


def _km(a, b) -> float:
    lat = math.radians((a[1] + b[1]) / 2)
    return math.hypot((a[0] - b[0]) * 111.32 * math.cos(lat), (a[1] - b[1]) * 110.57)


def dedupe(osm: list[dict], gazetteer: list[dict]) -> tuple[list[dict], int]:
    """Gazetteer features without a nearby same-name twin (in OSM or earlier in the gazetteer)."""
    kept_by_key: dict[tuple, list] = {}

    def key(p):
        name = p.get("name_ar")
        return (family(p.get("kind")), normalize_ar(name)) if name else None

    for f in osm:
        k = key(f["properties"])
        if k and f["geometry"]["type"] == "Point":
            kept_by_key.setdefault(k, []).append(f["geometry"]["coordinates"])
    out, dropped = [], 0
    for f in gazetteer:
        k = key(f["properties"])
        c = f["geometry"]["coordinates"]
        if k:
            radius = RADIUS_KM.get(k[0], DEFAULT_KM)
            if any(_km(c, o) <= radius for o in kept_by_key.get(k, [])):
                dropped += 1
                continue
            kept_by_key.setdefault(k, []).append(c)
        out.append(f)
    return out, dropped


def main(region_id: str) -> None:
    gpath = OUT / region_id / "places_geonames.geojson"
    opath = OUT / region_id / "places_osm.geojson"
    if not gpath.exists():
        return
    g = json.loads(gpath.read_text(encoding="utf-8"))
    o = json.loads(opath.read_text(encoding="utf-8"))["features"] if opath.exists() else []
    feats, dropped = dedupe(o, g["features"])
    gpath.write_text(json.dumps({"type": "FeatureCollection", "features": feats}, ensure_ascii=False), encoding="utf-8")
    print(f"dedupe: {region_id}: dropped {dropped} gazetteer duplicates, {len(feats)} left")


if __name__ == "__main__":
    main(sys.argv[1])
