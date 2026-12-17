"""Fill missing Arabic names in the gazetteer from Wikidata (CC0).

Many GeoNames features in the Gulf have only a romanized name. Wikidata items
often carry the same feature's GeoNames ID (property P1566) and an Arabic label,
so the match is exact, not by position. Only labels written in Arabic are used.

Runs after pipeline.geonames_places (and pipeline.gns) and rewrites
out/<region>/places_geonames.geojson. If Wikidata cannot be reached the step
reports it and leaves the file as it is.

Usage: python -m pipeline.wikidata_names <region-id>
"""
from __future__ import annotations

import json
import sys
import time
import urllib.parse
import urllib.request

from pipeline.common import OUT, get_region, has_arabic

ENDPOINT = "https://query.wikidata.org/sparql"
# ISO country code -> Wikidata item
COUNTRY_ITEMS = {"SA": "Q851", "AE": "Q878", "BH": "Q398", "QA": "Q846", "OM": "Q842", "JO": "Q810",
                 "KW": "Q817", "YE": "Q805", "IQ": "Q796",
                 "SY": "Q858", "LB": "Q822", "EG": "Q79"}

QUERY = """
SELECT ?gn ?label WHERE {
  ?item wdt:P1566 ?gn ; wdt:P17 wd:%s ; rdfs:label ?label .
  FILTER(LANG(?label) = "ar")
}
"""


def fetch_labels(country_item: str) -> dict[str, str]:
    """GeoNames ID -> Arabic label for one country."""
    url = ENDPOINT + "?" + urllib.parse.urlencode({"query": QUERY % country_item, "format": "json"})
    req = urllib.request.Request(url, headers={
        "User-Agent": "badiya-data-pipeline/1.0 (https://github.com/GhiathMutlak/badiya)",
        "Accept": "application/sparql-results+json"})
    for attempt in range(4):
        try:
            with urllib.request.urlopen(req, timeout=120) as r:
                data = json.load(r)
            return labels_from_result(data)
        except Exception as e:  # noqa: BLE001 - retried, then the step is skipped
            print(f"wikidata: {country_item} attempt {attempt + 1}: {e}", flush=True)
            time.sleep(20 * (attempt + 1))
    return {}


def labels_from_result(data: dict) -> dict[str, str]:
    out = {}
    for b in data.get("results", {}).get("bindings", []):
        gn = b.get("gn", {}).get("value")
        label = b.get("label", {}).get("value", "").strip()
        if gn and has_arabic(label):
            out.setdefault(gn, label)
    return out


def fill(features: list[dict], labels: dict[str, str]) -> int:
    """Sets name_ar on GeoNames features that lack it. Returns how many were filled."""
    n = 0
    for f in features:
        p = f.get("properties", {})
        if p.get("source") != "geonames" or p.get("name_ar"):
            continue
        label = labels.get(str(p.get("source_id")))
        if label:
            p["name_ar"] = label
            p["name"] = label
            p["name_ar_source"] = "wikidata"
            n += 1
    return n


def main(region_id: str) -> None:
    region = get_region(region_id)
    path = OUT / region_id / "places_geonames.geojson"
    if not path.exists():
        print(f"wikidata: no gazetteer for {region_id}")
        return
    fc = json.loads(path.read_text(encoding="utf-8"))
    labels: dict[str, str] = {}
    for cc in region["geonames_countries"]:
        item = COUNTRY_ITEMS.get(cc)
        if item:
            labels.update(fetch_labels(item))
    if not labels:
        print(f"wikidata: no labels fetched for {region_id}; gazetteer unchanged")
        return
    filled = fill(fc["features"], labels)
    path.write_text(json.dumps(fc, ensure_ascii=False), encoding="utf-8")
    still = sum(1 for f in fc["features"] if not f["properties"].get("name_ar"))
    print(f"wikidata: {len(labels)} Arabic labels; filled {filled} names in {region_id}; {still} still without Arabic")


if __name__ == "__main__":
    main(sys.argv[1])
