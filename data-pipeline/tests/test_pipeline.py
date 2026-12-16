import json

import pytest

from pipeline import catalog, common, coverage, dem, geonames_places, imagery, osm_desert


def test_regions_config_is_valid():
    cfg = common.load_regions()
    assert cfg["regions"], "at least one region"
    for r in cfg["regions"]:
        assert {"id", "name_ar", "name_en", "bbox", "osm_extract", "geonames_countries"} <= r.keys()


def test_bad_bbox_rejected(tmp_path):
    p = tmp_path / "regions.json"
    p.write_text(json.dumps({"regions": [{"id": "x", "bbox": [47, 24, 46, 25]}]}))
    with pytest.raises(ValueError):
        common.load_regions(p)


def test_has_arabic():
    assert common.has_arabic("وادي حنيفة")
    assert not common.has_arabic("Wadi Hanifah")
    assert not common.has_arabic("")


def test_degree_tiles_cover_bbox():
    assert common.degree_tiles([46.4, 24.6, 47.8, 25.9]) == [(24, 46), (24, 47), (25, 46), (25, 47)]


def test_dem_tile_names():
    assert dem.tile_name(24, 46) == "Copernicus_DSM_COG_10_N24_00_E046_00_DEM"
    assert dem.tile_name(24, 46, "glo90") == "Copernicus_DSM_COG_30_N24_00_E046_00_DEM"
    assert dem.tile_url(24, 46, "glo90").startswith("https://copernicus-dem-90m.s3.amazonaws.com/")
    assert dem.tile_url(-3, -70).endswith(
        "Copernicus_DSM_COG_10_S03_00_W070_00_DEM/Copernicus_DSM_COG_10_S03_00_W070_00_DEM.tif")


def _gn_row(**kw):
    row = dict.fromkeys(geonames_places.COLS, "")
    row.update(geonameid="1", name="Wadi Test", asciiname="Wadi Test",
               latitude="25.0", longitude="47.0", feature_code="WAD", modified="2024-01-01")
    row.update(kw)
    return row


def test_geonames_filters_kind_bbox_and_finds_arabic():
    bbox = [46.4, 24.6, 47.8, 25.9]
    rows = [
        _gn_row(alternatenames="Wadi T,وادي التجربة"),
        _gn_row(geonameid="2", feature_code="PPL"),              # a town: not a landmark
        _gn_row(geonameid="3", longitude="50.0"),                # outside bbox
        _gn_row(geonameid="4", feature_code="WLL", name="بئر سالم", elevation="610"),
    ]
    feats = geonames_places.rows_to_features(rows, bbox)
    assert [f["properties"]["source_id"] for f in feats] == ["1", "4"]
    assert feats[0]["properties"]["name_ar"] == "وادي التجربة"
    assert feats[0]["properties"]["approximate"] is True
    assert feats[1]["properties"]["kind"] == "well"
    assert feats[1]["properties"]["ele"] == 610


@pytest.mark.parametrize("tags,kind", [
    ({"man_made": "water_well", "name": "بئر"}, "well"),
    ({"natural": "valley"}, "wadi"),
    ({"natural": "sand"}, "dune"),
    ({"tourism": "camp_site"}, "camp"),
    ({"highway": "track"}, None),
])
def test_osm_kinds(tags, kind):
    assert osm_desert.kind_of(tags) == kind


def test_osm_normalize_prefers_arabic_and_drops_empty():
    f = {"type": "Feature", "id": "n1", "geometry": {"type": "Point", "coordinates": [47, 25]},
         "properties": {"natural": "peak", "name": "جبل", "name:en": "Jabal"}}
    out = osm_desert.normalize(f)
    assert out["properties"] == {"kind": "peak", "name": "جبل", "name_ar": "جبل",
                                 "name_en": "Jabal", "source": "osm", "source_id": "n1"}
    assert osm_desert.normalize({**f, "properties": {"highway": "track"}}) is None


def test_imagery_picks_least_cloudy_per_tile():
    items = [
        {"id": "S2A_38RQN_1", "properties": {"grid:code": "MGRS-38RQN", "eo:cloud_cover": 3.0}},
        {"id": "S2B_38RQN_2", "properties": {"grid:code": "MGRS-38RQN", "eo:cloud_cover": 0.5}},
        {"id": "S2A_39RTH_1", "properties": {"grid:code": "MGRS-39RTH", "eo:cloud_cover": 1.0}},
    ]
    assert [i["id"] for i in imagery.pick_best(items)] == ["S2A_39RTH_1", "S2B_38RQN_2"]


def test_catalog_lists_only_built_packs(tmp_path):
    rdir = tmp_path / "bh"
    rdir.mkdir()
    (rdir / "base.pmtiles").write_bytes(b"x" * 10)
    (rdir / "imagery.pmtiles").write_bytes(b"y" * 5)
    cat = catalog.build("2026.12", "https://cdn.example.com/", out_dir=tmp_path)
    packs = cat["regions"][0]["packs"]
    assert [p["kind"] for p in packs] == ["base", "imagery"]
    assert cat["regions"][0]["id"] == "bh"
    assert packs[0]["url"] == "https://cdn.example.com/bh--base.pmtiles"
    assert packs[0]["bytes"] == 10 and len(packs[0]["sha256"]) == 64
    assert packs[1]["pro"] is True and packs[0]["license"] == "ODbL-1.0"


def test_catalog_keeps_regions_not_built_this_time(tmp_path):
    (tmp_path / "qa").mkdir()
    (tmp_path / "qa" / "base.pmtiles").write_bytes(b"q" * 3)
    old_sa = {"id": "sa", "name_ar": "x", "name_en": "x", "bbox": [0, 0, 1, 1],
              "packs": [{"id": "sa/base", "kind": "base", "url": "https://old/sa--base.pmtiles", "bytes": 9, "sha256": "a" * 64}]}
    gone = {"id": "riyadh-east", "name_ar": "x", "name_en": "x", "bbox": [0, 0, 1, 1], "packs": []}
    cat = catalog.build("2027.01", "https://new/", out_dir=tmp_path, previous={"regions": [old_sa, gone]})
    by_id = {r["id"]: r for r in cat["regions"]}
    assert set(by_id) == {"sa", "qa"}                       # removed regions disappear
    assert by_id["sa"]["packs"][0]["url"] == "https://old/sa--base.pmtiles"
    assert by_id["sa"]["name_en"] == "Saudi Arabia"         # names come from today's config
    assert by_id["qa"]["packs"][0]["url"] == "https://new/qa--base.pmtiles"


def test_countries_config():
    regions = {r["id"]: r for r in common.load_regions()["regions"]}
    assert set(regions) == {"sa", "ae", "bh", "qa", "om", "jo"}
    assert regions["jo"]["osm_extract"] == "asia/jordan"
    assert dem.settings(regions["sa"])["source"] == "glo90"


def test_coverage_report(tmp_path):
    def fc(*props):
        return {"type": "FeatureCollection",
                "features": [{"type": "Feature", "geometry": None, "properties": p} for p in props]}
    osm = tmp_path / "osm.geojson"
    gn = tmp_path / "gn.geojson"
    osm.write_text(json.dumps(fc({"kind": "well", "name_ar": "بئر"}, {"kind": "wadi"})))
    gn.write_text(json.dumps(fc({"kind": "wadi", "name_ar": "وادي"}, {"kind": "wadi", "name_ar": None})))
    md = coverage.report("r", coverage.count(osm), coverage.count(gn))
    assert "| wadi | 1 | 0 | 2 | 1 |" in md
    assert "| **total** | 2 | 1 | 2 | 1 |" in md
