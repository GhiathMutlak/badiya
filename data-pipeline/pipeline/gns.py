"""Add Arabic desert names from the NGA GEOnet Names Server (GNS) to the gazetteer.

GNS is the US Board on Geographic Names' database of foreign place names. It
holds Arabic-script spellings for many wadis, shaibs, rawdas, wells, hills and
old settlements, and there are no licensing requirements or restrictions on its
use (NGA asks for a citation, which the catalog carries).

Only names written in Arabic are used. Each GNS feature either:
  - fills in the Arabic name of a matching GeoNames feature (same place), or
  - is added as a new gazetteer feature with source "gns".

It runs after pipeline.geonames_places and rewrites out/<region>/places_geonames.geojson.
GeoNames (CC BY 4.0) and GNS (no restrictions) may share a layer; OSM data never
goes in it.

The download location of the GNS country files has moved more than once, so the
file is found by trying known URL patterns, then by reading the download page.
Set GNS_URL to a country file URL to override. If no file can be fetched the step
reports it and leaves the gazetteer as it is.

Usage: python -m pipeline.gns <region-id>
"""
from __future__ import annotations

import csv
import io
import json
import os
import re
import sys
import unicodedata
import urllib.parse
import urllib.request
import zipfile

from pipeline.common import DATA, OUT, download, get_region, has_arabic, point_filter
from pipeline.geonames_places import KINDS

PAGES = ["https://geonames.nga.mil/geonames/GNSData/", "https://geonames.nga.mil/gns/html/namefiles.html"]
# {fips}: GNS country files have used FIPS 10-4 codes ("sa", "ba", "qa", "mu", "ae", "jo").
CANDIDATES = [
    "https://geonames.nga.mil/geonames/GNSData/fc_files/{fips}.zip",
    "https://geonames.nga.mil/geonames/GNSData/cntyfile/{fips}.zip",
    "https://geonames.nga.mil/gns/html/cntyfile/{fips}.zip",
]
# Region country codes (ISO) -> FIPS 10-4, which GNS files use.
FIPS = {"SA": "sa", "AE": "ae", "BH": "ba", "QA": "qa", "OM": "mu", "JO": "jo", "KW": "ku", "YE": "ym", "IQ": "iz", "SY": "sy", "LB": "le", "EG": "eg"}
ENGLISH = {"SA": "Saudi_Arabia", "AE": "United_Arab_Emirates", "BH": "Bahrain", "QA": "Qatar", "OM": "Oman",
           "JO": "Jordan", "KW": "Kuwait", "YE": "Yemen", "IQ": "Iraq", "SY": "Syria",
           "LB": "Lebanon", "EG": "Egypt"}

TASHKEEL = re.compile("[\u0610-\u061a\u064b-\u065f\u0670\u06d6-\u06ed\u0640]")


def normalize_ar(name: str) -> str:
    """Spelling-insensitive key: no diacritics or tatweel, one alef, ya and ha, no spaces."""
    s = TASHKEEL.sub("", name or "")
    s = re.sub("[أإآٱ]", "ا", s).replace("ى", "ي").replace("ة", "ه").replace("ؤ", "و").replace("ئ", "ي")
    s = re.sub(r"^ال", "", s.replace(" ", "").replace("-", ""))
    return s


def normalize_ro(name: str) -> str:
    """Romanized key: diacritics dropped (Ḩ -> h), letters only."""
    s = unicodedata.normalize("NFKD", name or "")
    s = "".join(ch for ch in s if not unicodedata.combining(ch))
    return re.sub(r"[^a-z]", "", s.lower())


def _get(row: dict, *names: str) -> str:
    for n in names:
        v = row.get(n)
        if v not in (None, ""):
            return v
    return ""


def read_rows(text_stream):
    """GNS country files are tab-separated with a header row. Column names vary between
    schema versions, so they are read by name, lower-cased."""
    reader = csv.reader(text_stream, delimiter="\t", quoting=csv.QUOTE_NONE)
    header = None
    for rec in reader:
        if header is None:
            header = [h.strip().lower() for h in rec]
            continue
        yield dict(zip(header, rec))


def features_from_rows(rows, inside) -> list[dict]:
    """One feature per GNS feature id (UFI) that has an Arabic-script name and a kind we use."""
    by_ufi: dict[str, dict] = {}
    for row in rows:
        if _get(row, "term_dt_f", "term_dt_n", "f_term_dt"):
            continue  # names no longer in use
        dsg = _get(row, "desig_cd", "dsg").upper()
        kind = KINDS.get(dsg)
        if not kind:
            continue
        try:
            lat = float(_get(row, "lat_dd", "lat"))
            lon = float(_get(row, "long_dd", "long", "lon"))
        except ValueError:
            continue
        if not inside(lon, lat):
            continue
        ufi = _get(row, "ufi") or f"{lat:.5f},{lon:.5f}"
        f = by_ufi.setdefault(ufi, {"kind": kind, "lat": lat, "lon": lon, "ar": None, "ro": None})
        names = [_get(row, "full_name"), _get(row, "full_name_ro"), _get(row, "full_name_rg"), _get(row, "full_nm_nd"),
                 _get(row, "full_name_nd_ro"), _get(row, "full_name_nd")]
        for n in names:
            if not n:
                continue
            if has_arabic(n):
                # Prefer the approved (rank 1) spelling when there are several.
                if f["ar"] is None or _get(row, "name_rank") == "1":
                    f["ar"] = n.strip()
            elif f["ro"] is None:
                f["ro"] = n.strip()
    out = []
    for ufi, f in by_ufi.items():
        if not f["ar"]:
            continue
        out.append({"type": "Feature", "geometry": {"type": "Point", "coordinates": [f["lon"], f["lat"]]},
                    "properties": {"kind": f["kind"], "name": f["ar"], "name_ar": f["ar"], "name_en": f["ro"],
                                   "source": "gns", "source_id": f"gns:{ufi}", "approximate": True}})
    return out


CELL = 50  # 1/50 degree, about 2 km


def _cells(lon: float, lat: float):
    cx, cy = int(lon * CELL), int(lat * CELL)
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            yield cx + dx, cy + dy


def merge(geonames: list[dict], gns: list[dict]) -> tuple[list[dict], dict]:
    """Fill GeoNames features' missing Arabic names from GNS and add the GNS names that
    are new. Matching is within about 2 km, by Arabic name or by romanized name."""
    by_ar: dict = {}
    by_ro: dict = {}
    for g in geonames:
        lon, lat = g["geometry"]["coordinates"]
        p = g["properties"]
        cell = (int(lon * CELL), int(lat * CELL))
        if p.get("name_ar"):
            by_ar.setdefault((cell, normalize_ar(p["name_ar"])), g)
        if p.get("name_en"):
            by_ro.setdefault((cell, normalize_ro(p["name_en"])), g)
    stats = {"filled": 0, "added": 0, "duplicate": 0}
    added = []
    for f in gns:
        lon, lat = f["geometry"]["coordinates"]
        p = f["properties"]
        ar, ro = normalize_ar(p["name_ar"]), normalize_ro(p.get("name_en") or "")
        if any((c, ar) in by_ar for c in _cells(lon, lat)):
            stats["duplicate"] += 1
            continue
        twin = next((by_ro[(c, ro)] for c in _cells(lon, lat) if ro and (c, ro) in by_ro), None)
        if twin is not None:
            if not twin["properties"].get("name_ar"):
                twin["properties"]["name_ar"] = p["name_ar"]
                twin["properties"]["name"] = p["name_ar"]
                twin["properties"]["name_ar_source"] = "gns"
                stats["filled"] += 1
            else:
                stats["duplicate"] += 1
            continue
        added.append(f)
        by_ar[((int(lon * CELL), int(lat * CELL)), ar)] = f
        stats["added"] += 1
    return geonames + added, stats


def _fetch(url: str) -> bytes | None:
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0 badiya-data-pipeline/1.0"})
        with urllib.request.urlopen(req, timeout=60) as r:
            return r.read()
    except Exception as e:  # noqa: BLE001 - any failure means "try the next place"
        print(f"gns: {url}: {e}")
        return None


def find_country_url(cc: str) -> str | None:
    if os.environ.get("GNS_URL"):
        return os.environ["GNS_URL"]
    fips = FIPS.get(cc, cc.lower())
    # NGA's servers refuse many cloud runners. A copy of the country files can be put on a
    # release of this repository (tag gns-data, files <fips>.zip) or anywhere GNS_URL_TEMPLATE points.
    own = [os.environ["GNS_URL_TEMPLATE"]] if os.environ.get("GNS_URL_TEMPLATE") else []
    repo = os.environ.get("GITHUB_REPOSITORY", "GhiathMutlak/badiya")
    own.append(f"https://github.com/{repo}/releases/download/gns-data/{{fips}}.zip")
    for pattern in own + CANDIDATES:
        url = pattern.format(fips=fips)
        try:
            req = urllib.request.Request(url, method="HEAD", headers={"User-Agent": "Mozilla/5.0"})
            with urllib.request.urlopen(req, timeout=30) as r:
                if r.status == 200:
                    return url
        except Exception as e:  # noqa: BLE001
            print(f"gns: not at {url}: {e}")
    wanted = re.compile(rf"(^|[/_\-]){re.escape(fips)}\.zip$|{re.escape(ENGLISH.get(cc, '#'))}\.zip$", re.I)
    for page in PAGES:
        body = _fetch(page)
        if not body:
            continue
        html = body.decode("utf-8", "replace")
        links = set(re.findall(r"""["']([^"'\s]+\.zip)["']""", html))
        print(f"gns: {page} lists {len(links)} zip links, e.g. {sorted(links)[:8]}")
        for link in sorted(links):
            if wanted.search(link):
                return urllib.parse.urljoin(page, link)
    return None


def load_country(cc: str):
    url = find_country_url(cc)
    if not url:
        print(f"gns: no country file found for {cc}; skipping GNS names")
        return None
    print(f"gns: {cc} <- {url}")
    z = download(url, DATA / "gns" / f"{cc}.zip")
    if not z:
        return None
    rows = []
    with zipfile.ZipFile(z) as zf:
        for name in zf.namelist():
            if name.lower().endswith(".txt") and "disclaimer" not in name.lower():
                with zf.open(name) as f:
                    rows.extend(read_rows(io.TextIOWrapper(f, encoding="utf-8-sig", errors="replace")))
    print(f"gns: {cc}: {len(rows)} name rows")
    return rows


def main(region_id: str) -> None:
    region = get_region(region_id)
    path = OUT / region_id / "places_geonames.geojson"
    fc = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {"type": "FeatureCollection", "features": []}
    inside = point_filter(region_id)
    gns = []
    for cc in region["geonames_countries"]:
        rows = load_country(cc)
        if rows:
            gns += features_from_rows(rows, inside)
    if not gns:
        print(f"gns: no GNS names added for {region_id}")
        return
    feats, stats = merge(fc["features"], gns)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps({"type": "FeatureCollection", "features": feats}, ensure_ascii=False), encoding="utf-8")
    print(f"gns: {region_id}: {len(gns)} Arabic GNS names; {stats['added']} added, "
          f"{stats['filled']} filled a GeoNames name, {stats['duplicate']} already there")


if __name__ == "__main__":
    main(sys.argv[1])
