---
description: Add a map region to the data pipeline
argument-hint: <region name or area, e.g. "Al-Dahna near Rumah">
---
Add the region "$ARGUMENTS" to the map packs, following "Add or change a map region" in docs/runbook.md.

1. Work out the bounding box [west, south, east, north] (keep packs under about 150 MB: around 1.5 × 1.5 degrees or less), the Geofabrik extract it falls in, and its GeoNames country codes. Propose an `id`, `name_ar` and `name_en`, and ask Ghiath to confirm the names and the box before writing anything.
2. Add it to data-pipeline/config/regions.json, run `cd data-pipeline && python3 -m pytest -q`, and record the region in docs/decisions.md (Data).
3. Commit and push. The "Build map packs" workflow runs on the push; watch it, then report pack sizes and the coverage summary.
