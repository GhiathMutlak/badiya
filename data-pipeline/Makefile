# Desert map data pipeline. One region at a time:  make build REGION=riyadh-east
# Everything lands in out/<region>/ ; downloads are cached in data/.

REGION   ?= riyadh-east
VERSION  ?= $(shell date -u +%Y.%m)
BASE_URL ?= https://packs.example.com
PY       ?= python3

BBOX    := $(shell $(PY) -c "from pipeline.common import get_region as g; print(','.join(map(str, g('$(REGION)')['bbox'])))")
EXTRACT := $(shell $(PY) -c "from pipeline.common import get_region as g; print(g('$(REGION)')['osm_extract'])")
IMAGERY := $(shell $(PY) -c "from pipeline.common import get_region as g; print(1 if g('$(REGION)').get('imagery') else '')")
FILTERS := $(shell $(PY) -m pipeline.osm_desert --filters)

OSM_SRC  := data/osm/$(subst /,_,$(EXTRACT)).osm.pbf
OSM_REG  := data/osm/$(REGION).osm.pbf
RDIR     := out/$(REGION)
PLANETILER := data/planetiler.jar

.PHONY: build base desert places dem imagery coverage catalog upload test clean

build: base desert places dem $(if $(IMAGERY),imagery) coverage

# --- OpenStreetMap -----------------------------------------------------------
$(OSM_SRC):
	mkdir -p data/osm
	curl -fL --retry 3 -o $@ https://download.geofabrik.de/$(EXTRACT)-latest.osm.pbf

$(OSM_REG): $(OSM_SRC)
	osmium extract -b $(BBOX) $< -o $@ --overwrite

$(PLANETILER):
	mkdir -p data
	curl -fL --retry 3 -o $@ https://github.com/onthegomap/planetiler/releases/latest/download/planetiler.jar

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

# --- GeoNames gazetteer (separate layer, CC BY 4.0) -----------------------------
places:
	$(PY) -m pipeline.geonames_places $(REGION)
	tippecanoe -o $(RDIR)/places_geonames.pmtiles -l gazetteer -Z 8 -z 14 -r1 --force $(RDIR)/places_geonames.geojson

# --- Terrain and imagery -------------------------------------------------------
dem:
	$(PY) -m pipeline.dem $(REGION) 20

imagery:
	$(PY) -m pipeline.imagery $(REGION) 12

# --- Reports, catalog, upload --------------------------------------------------
coverage:
	$(PY) -m pipeline.coverage $(REGION)

catalog:
	$(PY) -m pipeline.catalog $(VERSION) $(BASE_URL)

# Needs S3_BUCKET and S3_ENDPOINT (e.g. Cloudflare R2) plus AWS_ACCESS_KEY_ID / AWS_SECRET_ACCESS_KEY.
upload:
	aws s3 sync out/ s3://$(S3_BUCKET)/packs/$(VERSION)/ --endpoint-url $(S3_ENDPOINT) \
	  --exclude "*" --include "*.pmtiles" --include "places_*.geojson"
	aws s3 cp out/catalog.json s3://$(S3_BUCKET)/catalog.json --endpoint-url $(S3_ENDPOINT) \
	  --cache-control "max-age=300" --content-type application/json

test:
	$(PY) -m pytest -q

clean:
	rm -rf out
