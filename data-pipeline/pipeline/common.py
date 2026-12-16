"""Shared helpers for the desert map data pipeline."""
from __future__ import annotations

import hashlib
import json
import math
import re
import time
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATA = ROOT / "data"      # downloads (cached between runs)
OUT = ROOT / "out"        # finished packs + catalog.json

ARABIC_RE = re.compile(r"[؀-ۿݐ-ݿࢠ-ࣿ]")


def load_regions(path: Path | None = None) -> dict:
    path = path or ROOT / "config" / "regions.json"
    with open(path, encoding="utf-8") as f:
        cfg = json.load(f)
    countries = cfg.get("countries")
    for r in cfg["regions"]:
        w, s, e, n = r["bbox"]
        if not (-180 <= w < e <= 180 and -90 <= s < n <= 90):
            raise ValueError(f"bad bbox for region {r['id']}: {r['bbox']}")
        if countries is not None and r.get("country") not in countries:
            raise ValueError(f"region {r['id']} has unknown country {r.get('country')!r}")
    return cfg


def get_region(region_id: str) -> dict:
    for r in load_regions()["regions"]:
        if r["id"] == region_id:
            return r
    raise KeyError(f"unknown region: {region_id}")


def area_path(region_id: str) -> Path:
    """Outline of a region made of whole provinces (written by pipeline.areas)."""
    return DATA / "areas" / f"{region_id}.geojson"


def region_area(region_id: str):
    """The region's outline as a shapely geometry, or None when it is just its bounding box."""
    p = area_path(region_id)
    if not p.exists():
        return None
    from shapely.geometry import shape
    return shape(json.loads(p.read_text(encoding="utf-8"))["features"][0]["geometry"])


def region_bbox(region_id: str) -> list[float]:
    """The outline's bounds when the region has one, else the configured bbox."""
    area = region_area(region_id)
    if area is None:
        return get_region(region_id)["bbox"]
    return [round(v, 4) for v in area.bounds]


def point_filter(region_id: str):
    """A (lon, lat) -> bool test for 'inside this region', using the outline when there is one."""
    area = region_area(region_id)
    if area is None:
        bbox = get_region(region_id)["bbox"]
        return lambda lon, lat: in_bbox(lon, lat, bbox)
    from shapely import contains_xy, prepare
    prepare(area)
    return lambda lon, lat: bool(contains_xy(area, lon, lat))


def has_arabic(text: str) -> bool:
    return bool(text) and bool(ARABIC_RE.search(text))


def in_bbox(lon: float, lat: float, bbox: list[float]) -> bool:
    w, s, e, n = bbox
    return w <= lon <= e and s <= lat <= n


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def download(url: str, dest: Path, overwrite: bool = False, tries: int = 6) -> Path | None:
    """Download url to dest. Returns None on HTTP 404 (e.g. an ocean DEM tile)."""
    dest.parent.mkdir(parents=True, exist_ok=True)
    if dest.exists() and not overwrite:
        return dest
    tmp = dest.with_suffix(dest.suffix + ".part")
    req = urllib.request.Request(url, headers={"User-Agent": "badiya-data-pipeline/1.0"})
    for attempt in range(tries):
        try:
            with urllib.request.urlopen(req, timeout=120) as r, open(tmp, "wb") as f:
                while chunk := r.read(1 << 20):
                    f.write(chunk)
            break
        except urllib.error.HTTPError as e:
            if e.code == 404:
                return None
            if e.code < 500 and e.code != 429 or attempt == tries - 1:
                raise
        except (urllib.error.URLError, TimeoutError, ConnectionError):
            if attempt == tries - 1:
                raise
        time.sleep(15 * (attempt + 1))
    tmp.rename(dest)
    return dest


def degree_tiles(bbox: list[float]) -> list[tuple[int, int]]:
    """1x1 degree tiles (lat, lon of the south-west corner) covering bbox."""
    w, s, e, n = bbox
    lats = range(math.floor(s), math.ceil(n))
    lons = range(math.floor(w), math.ceil(e))
    return [(lat, lon) for lat in lats for lon in lons]
