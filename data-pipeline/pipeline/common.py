"""Shared helpers for the desert map data pipeline."""
from __future__ import annotations

import hashlib
import json
import math
import re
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
    for r in cfg["regions"]:
        w, s, e, n = r["bbox"]
        if not (-180 <= w < e <= 180 and -90 <= s < n <= 90):
            raise ValueError(f"bad bbox for region {r['id']}: {r['bbox']}")
    return cfg


def get_region(region_id: str) -> dict:
    for r in load_regions()["regions"]:
        if r["id"] == region_id:
            return r
    raise KeyError(f"unknown region: {region_id}")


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


def download(url: str, dest: Path, overwrite: bool = False) -> Path | None:
    """Download url to dest. Returns None on HTTP 404 (e.g. an ocean DEM tile)."""
    dest.parent.mkdir(parents=True, exist_ok=True)
    if dest.exists() and not overwrite:
        return dest
    tmp = dest.with_suffix(dest.suffix + ".part")
    req = urllib.request.Request(url, headers={"User-Agent": "desert-data-pipeline/1.0"})
    try:
        with urllib.request.urlopen(req, timeout=120) as r, open(tmp, "wb") as f:
            while chunk := r.read(1 << 20):
                f.write(chunk)
    except urllib.error.HTTPError as e:
        if e.code == 404:
            return None
        raise
    tmp.rename(dest)
    return dest


def degree_tiles(bbox: list[float]) -> list[tuple[int, int]]:
    """1x1 degree tiles (lat, lon of the south-west corner) covering bbox."""
    w, s, e, n = bbox
    lats = range(math.floor(s), math.ceil(n))
    lons = range(math.floor(w), math.ceil(e))
    return [(lat, lon) for lat in lats for lon in lons]
