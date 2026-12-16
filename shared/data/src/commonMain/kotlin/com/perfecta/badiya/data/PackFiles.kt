package com.perfecta.badiya.data

import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.places.Place
import com.perfecta.badiya.domain.places.PlaceKind
import com.perfecta.badiya.domain.places.PlaceSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.FileSystem
import okio.HashingSink
import okio.Path
import okio.blackholeSink
import okio.buffer
import okio.use
import kotlin.time.Instant

/** Where packs live on disk, and checks on them (PCK-03, NFR-06). */
class PackFiles(private val fs: FileSystem, val root: Path) {
    fun pathFor(packId: String, version: String): Path {
        val (region, kind) = packId.split('/', limit = 2).let { it[0] to it.getOrElse(1) { "pack" } }
        val ext = if (kind.endsWith("-index")) "geojson" else "pmtiles"
        return root / version / region / "$kind.$ext"
    }

    fun sha256(path: Path): String = HashingSink.sha256(blackholeSink()).use { sink ->
        fs.source(path).buffer().use { it.readAll(sink) }
        sink.hash.hex()
    }

    fun verify(path: Path, expectedSha256: String, expectedBytes: Long): Boolean =
        fs.exists(path) && fs.metadata(path).size == expectedBytes && sha256(path) == expectedSha256.lowercase()

    fun delete(path: Path) = fs.delete(path, mustExist = false)

    fun readText(path: Path): String = fs.read(path) { readUtf8() }
}

/** Turns a place-index GeoJSON (from the pipeline) into Place rows. */
object PlaceIndexParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(geojson: String, packId: String, importedAt: Instant): List<Place> {
        val root = json.parseToJsonElement(geojson).jsonObject
        return root["features"]!!.jsonArray.mapNotNull { f ->
            val o = f.jsonObject
            val props = o["properties"]?.jsonObject ?: return@mapNotNull null
            val coords = o["geometry"]?.jsonObject?.get("coordinates")?.jsonArray ?: return@mapNotNull null
            val name = props.str("name") ?: props.str("name_ar") ?: props.str("name_en") ?: return@mapNotNull null
            // Gazetteer names come from GeoNames or NGA GNS; both live in the gazetteer layer.
            val source = if (props.str("source") in setOf("geonames", "gns")) PlaceSource.GEONAMES else PlaceSource.OSM
            val sourceId = props.str("source_id") ?: props.str("id") ?: "${coords[1]},${coords[0]}"
            Place(
                id = "$packId:$sourceId",
                name = name, nameAr = props.str("name_ar"), nameEn = props.str("name_en"),
                kind = refineByName(kindOf(props.str("kind")), props.str("name_ar") ?: name),
                point = GeoPoint(coords[1].jsonPrimitive.double, coords[0].jsonPrimitive.double),
                source = source, sourceId = "$packId:$sourceId", createdAt = importedAt,
                approximate = props["approximate"]?.jsonPrimitive?.booleanOrNull ?: (source == PlaceSource.GEONAMES),
            )
        }
    }

    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

    /** Rawdas and shaibs are rarely tagged; their Arabic names say what they are. */
    fun refineByName(kind: PlaceKind, name: String): PlaceKind {
        val n = com.perfecta.badiya.domain.text.ArabicText.fold(name)
        return when {
            n.startsWith("روضه ") || n.startsWith("روض ") -> PlaceKind.RAWDA
            n.startsWith("شعيب ") -> PlaceKind.SHAIB
            n.startsWith("بير ") || n.startsWith("بئر ") || n.startsWith("قليب ") -> PlaceKind.WELL
            n.startsWith("نفود ") || n.startsWith("عرق ") -> PlaceKind.DUNE
            n.startsWith("جبل ") && kind == PlaceKind.OTHER -> PlaceKind.MOUNTAIN
            n.startsWith("وادي ") && kind == PlaceKind.OTHER -> PlaceKind.WADI
            else -> kind
        }
    }

    fun kindOf(raw: String?): PlaceKind = when (raw?.lowercase()) {
        "rawda", "meadow" -> PlaceKind.RAWDA
        "well" -> PlaceKind.WELL
        "spring" -> PlaceKind.SPRING
        "water", "waterhole", "reservoir", "oasis" -> PlaceKind.WATER
        "wadi", "valley", "stream" -> PlaceKind.WADI
        "shaib" -> PlaceKind.SHAIB
        "dune", "dunes", "sand" -> PlaceKind.DUNE
        "mountain", "hill", "ridge", "plateau", "escarpment", "cliff" -> PlaceKind.MOUNTAIN
        "peak" -> PlaceKind.PEAK
        "camp", "campsite" -> PlaceKind.CAMP
        "cave" -> PlaceKind.CAVE
        "historic", "ruins", "archaeological_site" -> PlaceKind.HISTORIC
        "fuel" -> PlaceKind.FUEL
        "locality", "village", "hamlet", "town", "station", "isolated_dwelling" -> PlaceKind.LOCALITY
        else -> PlaceKind.OTHER
    }
}
