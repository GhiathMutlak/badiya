"""Coverage report: how well do OSM and GeoNames name the region's landmarks?

Answers the "is OSM good enough here?" question before any app work:
counts each landmark kind per source, and how many have an Arabic name.

Usage: python -m pipeline.coverage <region-id>
Reads out/<region>/places_osm.geojson and places_geonames.geojson,
writes out/<region>/coverage.md
"""
from __future__ import annotations

import json
import sys
from collections import Counter

from pipeline.common import OUT


def count(path) -> tuple[Counter, Counter]:
    total, arabic = Counter(), Counter()
    if not path.exists():
        return total, arabic
    for f in json.loads(path.read_text(encoding="utf-8"))["features"]:
        p = f["properties"]
        total[p["kind"]] += 1
        if p.get("name_ar"):
            arabic[p["kind"]] += 1
    return total, arabic


def report(region_id: str, osm: tuple[Counter, Counter], gn: tuple[Counter, Counter]) -> str:
    kinds = sorted(set(osm[0]) | set(gn[0]), key=lambda k: -(osm[0][k] + gn[0][k]))
    lines = [f"# Landmark coverage: {region_id}", "",
             "| Kind | OSM | OSM with Arabic name | GeoNames | GeoNames with Arabic name |",
             "| --- | ---: | ---: | ---: | ---: |"]
    for k in kinds:
        lines.append(f"| {k} | {osm[0][k]} | {osm[1][k]} | {gn[0][k]} | {gn[1][k]} |")
    lines.append(f"| **total** | {sum(osm[0].values())} | {sum(osm[1].values())} | "
                 f"{sum(gn[0].values())} | {sum(gn[1].values())} |")
    lines += ["", "GeoNames coordinates are approximate: confirm in the field before "
                  "showing them as navigation targets."]
    return "\n".join(lines) + "\n"


def main(region_id: str) -> None:
    d = OUT / region_id
    md = report(region_id, count(d / "places_osm.geojson"), count(d / "places_geonames.geojson"))
    (d / "coverage.md").write_text(md, encoding="utf-8")
    print(md)


if __name__ == "__main__":
    main(sys.argv[1])
