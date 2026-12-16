"""Download OSM extracts, from Geofabrik or, when Geofabrik refuses us, from a mirror.

Geofabrik sometimes refuses connections from CI runners for hours. The fallback
is openstreetmap.fr, which publishes one file per country: a Geofabrik region
such as asia/gcc-states is rebuilt by merging its countries with osmium.

Usage: python -m pipeline.fetch_osm <out-dir> [--best-effort] <extract> [<extract> ...]
  --best-effort  a failed extract is reported and skipped (used for the overview map),
                 and after the first failure the rest are not tried
"""
from __future__ import annotations

import subprocess
import sys
from pathlib import Path

from pipeline.common import download

GEOFABRIK = "https://download.geofabrik.de/{extract}-latest.osm.pbf"
MIRROR = "https://download.openstreetmap.fr/extracts/{part}-latest.osm.pbf"

# Geofabrik extract -> the openstreetmap.fr files that make it up.
MIRROR_PARTS = {
    "asia/gcc-states": ["asia/saudi_arabia", "asia/united_arab_emirates", "asia/bahrain", "asia/qatar", "asia/oman", "asia/kuwait"],
    "asia/jordan": ["asia/jordan"],
    "asia/iraq": ["asia/iraq"],
    "asia/syria": ["asia/syria"],
    "asia/lebanon": ["asia/lebanon"],
    "asia/yemen": ["asia/yemen"],
    "asia/iran": ["asia/iran"],
    "asia/israel-and-palestine": ["asia/israel", "asia/palestine"],
    "africa/egypt": ["africa/egypt"],
}


def file_name(extract: str) -> str:
    return f"{extract.replace('/', '_')}.osm.pbf"


def from_geofabrik(extract: str, dest: Path, tries: int) -> bool:
    try:
        return download(GEOFABRIK.format(extract=extract), dest, overwrite=True, tries=tries) is not None
    except Exception as e:  # noqa: BLE001 - any failure means "try the mirror"
        print(f"fetch_osm: Geofabrik failed for {extract}: {e}", flush=True)
        return False


def from_mirror(extract: str, dest: Path) -> bool:
    parts = MIRROR_PARTS.get(extract)
    if not parts:
        print(f"fetch_osm: no mirror known for {extract}")
        return False
    files = []
    for part in parts:
        p = dest.parent / f"mirror-{part.replace('/', '_')}.osm.pbf"
        try:
            if download(MIRROR.format(part=part), p, overwrite=True, tries=4) is None:
                print(f"fetch_osm: mirror has no {part}")
                continue
            files.append(str(p))
        except Exception as e:  # noqa: BLE001
            print(f"fetch_osm: mirror failed for {part}: {e}", flush=True)
    if len(files) < len(parts):
        return False
    if len(files) == 1:
        Path(files[0]).rename(dest)
    else:
        subprocess.run(["osmium", "merge", *files, "-o", str(dest), "--overwrite"], check=True)
        for f in files:
            Path(f).unlink(missing_ok=True)
    print(f"fetch_osm: {extract} <- openstreetmap.fr ({len(files)} files)")
    return True


def main(argv: list[str]) -> int:
    out = Path(argv[0])
    best_effort = "--best-effort" in argv
    extracts = [a for a in argv[1:] if not a.startswith("--")]
    out.mkdir(parents=True, exist_ok=True)
    geofabrik_down = False
    failed = []
    for e in extracts:
        dest = out / file_name(e)
        if dest.exists() and dest.stat().st_size > 0:
            print(f"fetch_osm: cached {dest}")
            continue
        ok = (not geofabrik_down and from_geofabrik(e, dest, tries=4 if best_effort else 8))
        if not ok:
            geofabrik_down = True
            ok = from_mirror(e, dest)
        if not ok:
            failed.append(e)
            if best_effort:
                print(f"::warning::OSM extract {e} not downloaded; skipping the rest")
                break
    if failed and not best_effort:
        print(f"fetch_osm: could not download {failed}")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
