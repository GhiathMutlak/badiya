"""Build the gazetteer layer (wadis, wells, dunes, hills...) from GeoNames.

GeoNames is CC BY 4.0. It is kept as its OWN layer, never merged into the
OSM-derived database, so OSM's ODbL share-alike does not extend to it.

Usage: python -m pipeline.geonames_places <region-id>
Output: out/<region>/places_geonames.geojson (then tippecanoe -> .pmtiles)
"""
from __future__ import annotations

import csv
import io
import json
import sys
import zipfile

from pipeline.common import DATA, OUT, download, get_region, has_arabic, in_bbox, point_filter

GEONAMES_URL = "https://download.geonames.org/export/dump/{cc}.zip"

# GeoNames feature code -> our landmark kind (spec MAP-05 / PLC-01)
KINDS = {
    "WAD": "wadi", "WADS": "wadi", "WADJ": "wadi", "WADX": "wadi",
    "WLL": "well", "WLLS": "well", "WLLQ": "well",
    "SPNG": "spring", "SPNGS": "spring", "OAS": "oasis",
    "DUNE": "dune", "DUNES": "dune", "ERG": "dune",
    "HLL": "hill", "HLLS": "hill", "MT": "mountain", "MTS": "mountain",
    "PK": "peak", "PKS": "peak", "RDGE": "ridge", "PLAT": "plateau",
    "ESCP": "escarpment", "CLF": "cliff", "DPR": "depression",
    "SBKH": "sabkha", "PAN": "pan", "PLN": "plain", "DSRT": "desert",
    "CMP": "camp", "RSTN": "station", "LCTY": "locality",
    # Seasonal streams are how many wadis are filed.
    "STM": "wadi", "STMI": "wadi", "STMS": "wadi", "STMIX": "wadi",
    # Villages, hijras and old settlements: many desert names are these.
    "PPL": "village", "PPLL": "village", "PPLF": "village",
    "PPLQ": "historic", "PPLW": "historic", "ANS": "historic", "RUIN": "historic",
    "MDW": "meadow", "MDWS": "meadow",
}

# Column order of the GeoNames per-country dump (readme.txt)
COLS = ["geonameid", "name", "asciiname", "alternatenames", "latitude", "longitude",
        "feature_class", "feature_code", "country_code", "cc2", "admin1", "admin2",
        "admin3", "admin4", "population", "elevation", "dem", "timezone", "modified"]


def arabic_name(row: dict) -> str | None:
    if has_arabic(row["name"]):
        return row["name"]
    for alt in row["alternatenames"].split(","):
        if has_arabic(alt):
            return alt.strip()
    return None


def rows_to_features(rows, inside) -> list[dict]:
    """inside is a (lon, lat) -> bool test, or a bbox list."""
    if not callable(inside):
        bbox = inside
        inside = lambda lon, lat: in_bbox(lon, lat, bbox)  # noqa: E731
    feats = []
    for row in rows:
        kind = KINDS.get(row["feature_code"])
        if not kind:
            continue
        lon, lat = float(row["longitude"]), float(row["latitude"])
        if not inside(lon, lat):
            continue
        props = {
            "kind": kind,
            "name": arabic_name(row) or row["name"],
            "name_ar": arabic_name(row),
            "name_en": row["asciiname"] or row["name"],
            "source": "geonames",
            "source_id": row["geonameid"],
            "updated": row["modified"],
            "approximate": True,  # gazetteer coordinates are for finding, not navigating
        }
        if row["elevation"]:
            props["ele"] = int(row["elevation"])
        feats.append({"type": "Feature",
                      "geometry": {"type": "Point", "coordinates": [lon, lat]},
                      "properties": props})
    return feats


def read_dump(zip_path, cc: str):
    with zipfile.ZipFile(zip_path) as z, z.open(f"{cc}.txt") as f:
        reader = csv.reader(io.TextIOWrapper(f, encoding="utf-8"), delimiter="\t",
                            quoting=csv.QUOTE_NONE)
        for rec in reader:
            yield dict(zip(COLS, rec))


def main(region_id: str) -> None:
    region = get_region(region_id)
    feats = []
    inside = point_filter(region_id)
    for cc in region["geonames_countries"]:
        z = download(GEONAMES_URL.format(cc=cc), DATA / "geonames" / f"{cc}.zip")
        feats += rows_to_features(read_dump(z, cc), inside)
    out = OUT / region_id / "places_geonames.geojson"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps({"type": "FeatureCollection", "features": feats},
                              ensure_ascii=False), encoding="utf-8")
    with_ar = sum(1 for f in feats if f["properties"]["name_ar"])
    print(f"geonames: {len(feats)} landmarks in {region_id}, {with_ar} with Arabic names -> {out}")


if __name__ == "__main__":
    main(sys.argv[1])
