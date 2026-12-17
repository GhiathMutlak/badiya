import json

import pytest

from pipeline import areas, catalog, common, coverage, dem, geonames_places, gns, imagery, osm_desert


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
        _gn_row(geonameid="2", feature_code="AIRP"),             # an airport: not a landmark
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
    old_om = {"id": "om", "name_ar": "x", "name_en": "x", "bbox": [0, 0, 1, 1],
              "packs": [{"id": "om/base", "kind": "base", "url": "https://old/om--base.pmtiles", "bytes": 9, "sha256": "a" * 64}]}
    gone = {"id": "riyadh-east", "name_ar": "x", "name_en": "x", "bbox": [0, 0, 1, 1], "packs": []}
    cat = catalog.build("2027.01", "https://new/", out_dir=tmp_path, previous={"regions": [old_om, gone]})
    by_id = {r["id"]: r for r in cat["regions"]}
    assert set(by_id) == {"om", "qa"}                       # removed regions disappear
    assert by_id["om"]["packs"][0]["url"] == "https://old/om--base.pmtiles"
    assert by_id["om"]["name_en"] == "Oman"                 # names come from today's config
    assert by_id["om"]["country"] == "om"
    assert by_id["qa"]["packs"][0]["url"] == "https://new/qa--base.pmtiles"


def test_countries_config():
    cfg = common.load_regions()
    regions = {r["id"]: r for r in cfg["regions"]}
    assert set(regions) == {"sa-n", "sa-c", "sa-e", "sa-w", "sa-s", "ae", "bh", "qa", "om", "jo", "sy", "lb",
                            "eg-sinai", "eg-west", "eg-north", "eg-south"}
    assert set(cfg["countries"]) == {"sa", "ae", "bh", "qa", "om", "jo", "sy", "lb", "eg"}
    eg = sorted(c for r in regions.values() if r["country"] == "eg" for c in r["admin_areas"])
    assert len(eg) == 27 and len(set(eg)) == 27                     # every governorate once
    assert regions["jo"]["osm_extract"] == "asia/jordan"
    assert dem.settings(regions["sa-c"])["source"] == "glo90"
    # Every Saudi province is in exactly one part.
    codes = [c for r in regions.values() if r["country"] == "sa" for c in r["admin_areas"]]
    assert sorted(codes) == sorted(f"SA-{n:02d}" for n in [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 14])
    assert cfg["overview"]["maxzoom"] <= 9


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


def _square(x0, y0, x1, y1, code):
    return {"type": "Feature", "properties": {"ISO3166-2": code},
            "geometry": {"type": "Polygon", "coordinates": [[[x0, y0], [x1, y0], [x1, y1], [x0, y1], [x0, y0]]]}}


def test_outline_joins_provinces_and_rejects_missing_ones():
    feats = [_square(40, 20, 41, 21, "SA-01"), _square(41, 20, 42, 21, "SA-05"), _square(50, 20, 51, 21, "SA-04")]
    geom = areas.outline(feats, ["SA-01", "SA-05"])
    assert geom.geom_type == "Polygon"                      # neighbours merge into one shape
    w, s, e, n = geom.bounds
    assert 39.9 < w < 40 and 42 < e < 42.1                 # widened slightly, SA-04 left out
    with pytest.raises(SystemExit):
        areas.outline(feats, ["SA-01", "SA-99"])


def test_catalog_has_country_outline_and_overview(tmp_path, monkeypatch):
    rdir = tmp_path / "sa-c"
    rdir.mkdir()
    (rdir / "base.pmtiles").write_bytes(b"x")
    fc = {"type": "FeatureCollection", "features": [_square(41.0, 19.0, 51.0, 28.0, "SA-01")]}
    (rdir / "area.geojson").write_text(json.dumps(fc))
    (tmp_path / "overview").mkdir()
    (tmp_path / "overview" / "overview.pmtiles").write_bytes(b"o" * 7)
    cat = catalog.build("2026.12", "https://h/", out_dir=tmp_path)
    r = cat["regions"][0]
    assert r["id"] == "sa-c" and r["country"] == "sa" and r["country_name_ar"] == "السعودية"
    assert r["areas_ar"] == "الرياض، القصيم"
    assert r["bbox"] == [41.0, 19.0, 51.0, 28.0]
    assert r["polygon"][0][0][0] == [41.0, 19.0]
    assert cat["overview"]["url"] == "https://h/overview--overview.pmtiles" and cat["overview"]["bytes"] == 7
    assert "Geographic Names" in cat["gns_citation"]
    # A later partial build keeps the overview it did not rebuild.
    (tmp_path / "overview" / "overview.pmtiles").unlink()
    again = catalog.build("2026.12", "https://h/", out_dir=tmp_path, previous=cat)
    assert again["overview"]["bytes"] == 7


def test_point_filter_uses_outline(tmp_path, monkeypatch):
    monkeypatch.setattr(common, "DATA", tmp_path)
    (tmp_path / "areas").mkdir()
    tri = {"type": "Feature", "properties": {},
           "geometry": {"type": "Polygon", "coordinates": [[[46, 24], [48, 24], [46, 26], [46, 24]]]}}
    (tmp_path / "areas" / "sa-c.geojson").write_text(json.dumps({"type": "FeatureCollection", "features": [tri]}))
    inside = common.point_filter("sa-c")
    assert inside(46.5, 24.5) and not inside(47.8, 25.8)   # in the box, outside the triangle
    assert common.region_bbox("sa-c") == [46.0, 24.0, 48.0, 26.0]
    assert common.point_filter("bh")(50.5, 26.0)            # no outline: the box


def test_gns_rows_keep_arabic_names_only():
    rows = [
        {"ufi": "1", "desig_cd": "WAD", "lat_dd": "24.5", "long_dd": "46.5", "full_name": "وادي حنيفة", "name_rank": "1"},
        {"ufi": "1", "desig_cd": "WAD", "lat_dd": "24.5", "long_dd": "46.5", "full_name": "Wadi Hanifah"},
        {"ufi": "2", "desig_cd": "WLL", "lat_dd": "24.6", "long_dd": "46.6", "full_name": "Bir Only Latin"},
        {"ufi": "3", "desig_cd": "PPL", "lat_dd": "24.7", "long_dd": "46.7", "full_name": "هجرة قديمة", "term_dt_n": "2001-01-01"},
        {"ufi": "4", "desig_cd": "STM", "lat_dd": "24.8", "long_dd": "46.8", "full_name": "شعيب الحاير"},
        {"ufi": "5", "desig_cd": "ADM1", "lat_dd": "24.9", "long_dd": "46.9", "full_name": "منطقة"},
    ]
    feats = gns.features_from_rows(rows, lambda lon, lat: True)
    by_id = {f["properties"]["source_id"]: f["properties"] for f in feats}
    assert set(by_id) == {"gns:1", "gns:4"}                  # no Latin-only, retired or unused kinds
    assert by_id["gns:1"]["name_ar"] == "وادي حنيفة" and by_id["gns:1"]["name_en"] == "Wadi Hanifah"
    assert by_id["gns:4"]["kind"] == "wadi" and by_id["gns:1"]["source"] == "gns" and by_id["gns:1"]["approximate"]


def test_gns_read_rows_by_header():
    text = "UFI\tFULL_NAME\tLAT_DD\tLONG_DD\tDESIG_CD\n7\tروضة خريم\t25.38\t47.27\tMDW\n"
    import io as _io
    rows = list(gns.read_rows(_io.StringIO(text)))
    assert rows[0]["full_name"] == "روضة خريم" and rows[0]["desig_cd"] == "MDW"


def test_gns_merge_fills_and_dedupes():
    def pt(lon, lat, **p):
        return {"type": "Feature", "geometry": {"type": "Point", "coordinates": [lon, lat]}, "properties": p}
    geonames = [pt(46.50, 24.50, name="Wadi Hanifah", name_en="Wadi Hanifah", name_ar=None),
                pt(46.60, 24.60, name="روضة نورة", name_en="Rawdat Nurah", name_ar="روضة نورة")]
    found = [pt(46.505, 24.502, name_ar="وادي حنيفة", name_en="Wadi Ḩanīfah"),   # same place, fills Arabic
             pt(46.601, 24.601, name_ar="روضة نوره", name_en="Rawdat Nura"),     # same Arabic name: duplicate
             pt(47.00, 25.00, name_ar="شعيب جديد", name_en="Shu'ayb Jadid")]     # new
    merged, stats = gns.merge(geonames, found)
    assert stats == {"filled": 1, "added": 1, "duplicate": 1}
    assert merged[0]["properties"]["name_ar"] == "وادي حنيفة"
    assert len(merged) == 3 and merged[-1]["properties"]["name_ar"] == "شعيب جديد"


def test_normalize_arabic():
    assert gns.normalize_ar("الرَّوضَة") == gns.normalize_ar("روضه")
    assert gns.normalize_ar("أبو  علي") == gns.normalize_ar("ابوعلي")


def test_fetch_osm_falls_back_to_the_mirror(tmp_path, monkeypatch):
    from pipeline import fetch_osm
    calls = []

    def fake_download(url, dest, overwrite=False, tries=6):
        calls.append(url)
        if "geofabrik" in url:
            raise ConnectionError("refused")
        dest.write_bytes(b"pbf")
        return dest

    merged = []
    monkeypatch.setattr(fetch_osm, "download", fake_download)
    monkeypatch.setattr(fetch_osm.subprocess, "run", lambda cmd, check: (merged.append(cmd), (tmp_path / "asia_gcc-states.osm.pbf").write_bytes(b"m")))
    assert fetch_osm.main([str(tmp_path), "asia/gcc-states", "asia/jordan"]) == 0
    assert (tmp_path / "asia_jordan.osm.pbf").read_bytes() == b"pbf"
    assert merged and merged[0][:2] == ["osmium", "merge"] and len(merged[0]) == 2 + 6 + 3
    # Geofabrik is tried once, then the mirror is used for everything else.
    assert sum("geofabrik" in u for u in calls) == 1


def test_fetch_osm_best_effort_stops_after_a_failure(tmp_path, monkeypatch):
    from pipeline import fetch_osm
    monkeypatch.setattr(fetch_osm, "download", lambda *a, **k: (_ for _ in ()).throw(ConnectionError("down")))
    assert fetch_osm.main([str(tmp_path), "--best-effort", "asia/iran", "africa/egypt"]) == 0
    assert fetch_osm.main([str(tmp_path), "asia/iran"]) == 1


def test_wikidata_fills_missing_arabic_by_geonames_id():
    from pipeline import wikidata_names
    data = {"results": {"bindings": [
        {"gn": {"value": "101"}, "label": {"value": "وادي الرمة"}},
        {"gn": {"value": "102"}, "label": {"value": "Latin only"}},
    ]}}
    labels = wikidata_names.labels_from_result(data)
    assert labels == {"101": "وادي الرمة"}
    feats = [{"properties": {"source": "geonames", "source_id": "101", "name": "Wadi ar Rimah", "name_ar": None}},
             {"properties": {"source": "geonames", "source_id": "103", "name": "x", "name_ar": "قائم"}},
             {"properties": {"source": "gns", "source_id": "gns:101", "name_ar": None}}]
    assert wikidata_names.fill(feats, labels) == 1
    assert feats[0]["properties"]["name_ar"] == "وادي الرمة" and feats[0]["properties"]["name_ar_source"] == "wikidata"
    assert feats[1]["properties"]["name_ar"] == "قائم"


def _f(geom, **p):
    return {"type": "Feature", "geometry": geom, "properties": {"source": "osm", **p}}


def test_one_point_per_wadi_and_sand_sea():
    seg1 = {"type": "LineString", "coordinates": [[46.0, 24.0], [46.1, 24.0], [46.2, 24.0]]}
    seg2 = {"type": "LineString", "coordinates": [[46.2, 24.0], [46.3, 24.0]]}            # same wadi, next segment
    far = {"type": "LineString", "coordinates": [[48.0, 25.0], [48.1, 25.0]]}             # same name, far away
    sand = {"type": "Polygon", "coordinates": [[[45, 22], [46, 22], [46, 23], [45, 23], [45, 22]]]}
    feats = [
        _f(seg1, kind="wadi", name="وادي حنيفة", name_ar="وادي حنيفة"),
        _f(seg2, kind="wadi", name="وادي حنيفة", name_ar="وادي حنيفة"),
        _f(far, kind="wadi", name="وادي حنيفة", name_ar="وادي حنيفة"),
        _f(sand, kind="dune", name="نفود الدحي", name_ar="نفود الدحي"),
        _f(sand, kind="dune"),                                                            # unnamed area: dropped
        _f({"type": "Point", "coordinates": [47.0, 24.5]}, kind="well"),                  # unnamed well: kept
    ]
    out = osm_desert.one_point_per_place(feats)
    assert all(f["geometry"]["type"] == "Point" for f in out)
    wadis = [f for f in out if f["properties"]["kind"] == "wadi"]
    assert len(wadis) == 2
    joined = next(f for f in wadis if f["properties"].get("parts") == 2)
    assert joined["geometry"]["coordinates"] == [46.15, 24.0]                             # middle of the joined line
    dune = next(f for f in out if f["properties"]["kind"] == "dune")
    lon, lat = dune["geometry"]["coordinates"]
    assert 45 < lon < 46 and 22 < lat < 23
    assert len(out) == 4


def test_named_point_wins_over_line_middle():
    line = {"type": "LineString", "coordinates": [[46.0, 24.0], [46.4, 24.0]]}
    out = osm_desert.one_point_per_place([
        _f(line, kind="wadi", name="وادي نساح", name_ar="وادي نساح"),
        _f({"type": "Point", "coordinates": [46.05, 24.001]}, kind="wadi", name="وادي نساح", name_ar="وادي نساح"),
    ])
    assert len(out) == 1 and out[0]["geometry"]["coordinates"] == [46.05, 24.001]


def test_dedupe_gazetteer_against_osm_and_itself():
    from pipeline import dedupe
    pt = lambda lon, lat, **p: {"type": "Feature", "geometry": {"type": "Point", "coordinates": [lon, lat]}, "properties": p}  # noqa: E731
    osm = [pt(46.15, 24.0, kind="wadi", name_ar="وادي حنيفة")]
    gaz = [pt(46.25, 24.05, kind="shaib", name_ar="وادي حنيفه", source="geonames"),   # same wadi, 12 km away, other tag
           pt(47.0, 24.5, kind="hill", name_ar="جبل طويق", source="geonames"),
           pt(47.001, 24.501, kind="mountain", name_ar="جبل طويق", source="gns"),       # same hill twice in the gazetteer
           pt(47.5, 24.5, kind="hill", name_ar="جبل طويق", source="geonames"),         # same name, 50 km away: another hill
           pt(46.5, 24.2, kind="well", name_ar=None, name="Bir X", source="geonames")]  # no Arabic name: untouched
    kept, dropped = dedupe.dedupe(osm, gaz)
    assert dropped == 2
    assert [f["geometry"]["coordinates"] for f in kept] == [[47.0, 24.5], [47.5, 24.5], [46.5, 24.2]]
