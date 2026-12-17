# Desert map data pipeline. One region at a time:  make build REGION=bh
# Everything lands in out/<region>/ ; downloads are cached in data/.

REGION   ?= bh
VERSION  ?= $(shell date -u +%Y.%m)
REPO     ?= GhiathMutlak/badiya
BASE_URL ?= https://github.com/$(REPO)/releases/download/packs-$(VERSION)
PY       ?= python3
# Optional: the currently published catalog.json, so regions not rebuilt keep their packs.
PREVIOUS ?=
# Retries cover dropped connections too, not only HTTP errors.
CURL     := curl -fL --retry 6 --retry-all-errors --retry-delay 15 --connect-timeout 30

# The region's outline bounds once pipeline.areas has run (see `build`), else its configured box.
BBOX    := $(shell $(PY) -c "from pipeline.common import region_bbox as b; print(','.join(map(str, b('$(REGION)'))))")
AREA    := data/areas/$(REGION).geojson
EXTRACT := $(shell $(PY) -c "from pipeline.common import get_region as g; print(g('$(REGION)')['osm_extract'])")
IMAGERY := $(shell $(PY) -c "from pipeline.common import get_region as g; print(1 if g('$(REGION)').get('imagery') else '')")
FILTERS := $(shell $(PY) -m pipeline.osm_desert --filters)

OSM_SRC  := data/osm/$(subst /,_,$(EXTRACT)).osm.pbf
OSM_REG  := data/osm/$(REGION).osm.pbf
RDIR     := out/$(REGION)
PLANETILER_VERSION := 0.11.2
PLANETILER := data/planetiler-$(PLANETILER_VERSION).jar

.PHONY: build _build area base desert places dem imagery coverage overview catalog upload release test clean

# The outline is written first, then a second make reads its bounds into BBOX.
build: area
	$(MAKE) _build REGION=$(REGION)

_build: base desert places dem $(if $(IMAGERY),imagery) coverage

area: $(OSM_SRC)
	$(PY) -m pipeline.areas $(REGION) $(OSM_SRC)

# --- OpenStreetMap -----------------------------------------------------------
$(OSM_SRC):
	mkdir -p data/osm
	$(CURL) -o $@ https://download.geofabrik.de/$(EXTRACT)-latest.osm.pbf

$(OSM_REG): $(OSM_SRC)
	if [ -f $(AREA) ]; then osmium extract -p $(AREA) $< -o $@ --overwrite; \
	else osmium extract -b $(BBOX) $< -o $@ --overwrite; fi

$(PLANETILER):
	mkdir -p data
	$(CURL) -o $@ https://github.com/onthegomap/planetiler/releases/download/v$(PLANETILER_VERSION)/planetiler.jar

base: $(OSM_REG) $(PLANETILER)
	mkdir -p $(RDIR)
	java -Xmx6g -jar $(PLANETILER) --osm-path=$(OSM_REG) --output=$(RDIR)/base.pmtiles \
	  --bounds=$(BBOX) --download --force --maxzoom=14

desert: $(OSM_REG)
	osmium tags-filter $(OSM_REG) $(FILTERS) -o data/osm/$(REGION)-desert.osm.pbf --overwrite
	osmium export data/osm/$(REGION)-desert.osm.pbf -f geojsonseq --add-unique-id=type_id \
	  -o data/osm/$(REGION)-desert.geojsonseq --overwrite
	$(PY) -m pipeline.osm_desert $(REGION) data/osm/$(REGION)-desert.geojsonseq
	tippecanoe -o $(RDIR)/places_osm.pmtiles -l landmarks -Z 8 -z 14 -r1 --force $(RDIR)/places_osm.geojson

# --- Gazetteer: GeoNames (CC BY 4.0) plus Arabic NGA GNS names; never OSM data ---
places:
	$(PY) -m pipeline.geonames_places $(REGION)
	$(PY) -m pipeline.gns $(REGION)
	$(PY) -m pipeline.wikidata_names $(REGION)
	$(PY) -m pipeline.dedupe $(REGION)
	tippecanoe -o $(RDIR)/places_geonames.pmtiles -l gazetteer -Z 8 -z 14 -r1 --force $(RDIR)/places_geonames.geojson

# --- Terrain and imagery -------------------------------------------------------
dem:
	$(PY) -m pipeline.dem $(REGION)

imagery:
	$(PY) -m pipeline.imagery $(REGION) 12

# --- Overview map bundled in the apps (zoom 0-8, whole area) -------------------
overview: $(PLANETILER)
	$(PY) -m pipeline.overview $(PLANETILER)

# --- Reports, catalog, upload --------------------------------------------------
coverage:
	$(PY) -m pipeline.coverage $(REGION)

catalog:
	$(PY) -m pipeline.catalog $(VERSION) $(BASE_URL) $(PREVIOUS)

# Flat copies of every pack, named as catalog.json expects (<region>--<file>).
staging:
	rm -rf out/_assets && mkdir -p out/_assets
	for f in out/*/*.pmtiles out/*/places_*.geojson; do \
	  [ -e "$$f" ] || continue; r=$$(basename $$(dirname $$f)); cp "$$f" "out/_assets/$$r--$$(basename $$f)"; done

# Free hosting: one GitHub pre-release per pack version, plus a fixed "catalog" pre-release
# whose catalog.json the app reads. Needs the gh CLI with a token that can write releases.
release: staging
	gh release view packs-$(VERSION) -R $(REPO) >/dev/null 2>&1 || \
	  gh release create packs-$(VERSION) -R $(REPO) --prerelease --title "Map packs $(VERSION)" \
	    --notes "Offline map packs built by the data pipeline. Licences and attributions are in catalog.json."
	gh release upload packs-$(VERSION) -R $(REPO) --clobber out/_assets/*
	gh release view catalog -R $(REPO) >/dev/null 2>&1 || \
	  gh release create catalog -R $(REPO) --prerelease --title "Pack catalog" \
	    --notes "catalog.json for the app. Updated by every pack build."
	gh release upload catalog -R $(REPO) --clobber out/catalog.json
	# A fixed URL for the overview map, which the app builds bundle.
	if [ -f out/overview/overview.pmtiles ]; then gh release upload catalog -R $(REPO) --clobber out/overview/overview.pmtiles; fi

# Alternative hosting. Needs S3_BUCKET and S3_ENDPOINT (e.g. Cloudflare R2) plus AWS keys,
# and BASE_URL pointing at the bucket's packs/<version>/ folder.
upload: staging
	aws s3 sync out/_assets/ s3://$(S3_BUCKET)/packs/$(VERSION)/ --endpoint-url $(S3_ENDPOINT)
	aws s3 cp out/catalog.json s3://$(S3_BUCKET)/catalog.json --endpoint-url $(S3_ENDPOINT) \
	  --cache-control "max-age=300" --content-type application/json

test:
	$(PY) -m pytest -q

clean:
	rm -rf out
