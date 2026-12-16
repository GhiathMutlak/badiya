package com.perfecta.badiya.data

import com.perfecta.badiya.domain.geo.GeoPoint
import com.perfecta.badiya.domain.packs.Catalog
import com.perfecta.badiya.domain.packs.OverviewInfo
import com.perfecta.badiya.domain.packs.PackInfo
import com.perfecta.badiya.domain.packs.PackKind
import com.perfecta.badiya.domain.packs.RegionInfo
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** catalog.json as written by data-pipeline/pipeline/catalog.py (schema 1). */
@Serializable
internal data class CatalogDto(
    val schema: Int,
    val version: String,
    @SerialName("generated_at") val generatedAt: String,
    val regions: List<RegionDto>,
    val overview: OverviewDto? = null,
)

@Serializable
internal data class OverviewDto(val url: String, val bytes: Long, val sha256: String)

@Serializable
internal data class RegionDto(
    val id: String,
    @SerialName("name_ar") val nameAr: String,
    @SerialName("name_en") val nameEn: String,
    val bbox: List<Double>,
    val packs: List<PackDto>,
    val country: String? = null,
    @SerialName("country_name_ar") val countryNameAr: String? = null,
    @SerialName("country_name_en") val countryNameEn: String? = null,
    @SerialName("areas_ar") val areasAr: String? = null,
    @SerialName("areas_en") val areasEn: String? = null,
    /** Polygons -> rings -> [lon, lat] */
    val polygon: List<List<List<List<Double>>>>? = null,
)

@Serializable
internal data class PackDto(
    val id: String, val kind: String, val pro: Boolean = false, val license: String, val attribution: String,
    val url: String, val bytes: Long, val sha256: String,
)

object CatalogParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): Catalog {
        val dto = json.decodeFromString(CatalogDto.serializer(), text)
        require(dto.schema == 1) { "Unsupported catalog schema ${dto.schema}" }
        return Catalog(dto.version, dto.generatedAt, dto.regions.map { r ->
            require(r.bbox.size == 4) { "Region ${r.id} has a bad bbox" }
            RegionInfo(
                r.id, r.nameAr, r.nameEn, r.bbox,
                r.packs.map { p ->
                    PackInfo(p.id, r.id, PackKind.of(p.kind), p.pro, p.license, p.attribution, p.url, p.bytes, p.sha256.lowercase())
                },
                country = r.country ?: r.id,
                countryNameAr = r.countryNameAr ?: r.nameAr,
                countryNameEn = r.countryNameEn ?: r.nameEn,
                areasAr = r.areasAr?.takeIf { it.isNotBlank() },
                areasEn = r.areasEn?.takeIf { it.isNotBlank() },
                polygon = r.polygon?.map { rings -> rings.map { ring -> ring.filter { it.size >= 2 }.map { GeoPoint(it[1], it[0]) } } }
                    ?.filter { rings -> rings.isNotEmpty() && rings[0].size >= 4 }?.takeIf { it.isNotEmpty() },
            )
        }, dto.overview?.let { OverviewInfo(it.url, it.bytes, it.sha256.lowercase()) })
    }
}

/** Fetches the static catalog from the CDN; no API server in the MVP. */
class CatalogClient(private val http: HttpClient, private val url: String) {
    suspend fun fetch(): Result<String> = runCatching {
        val r = http.get(url)
        check(r.status.isSuccess()) { "Catalog request failed: ${r.status}" }
        r.bodyAsText().also { CatalogParser.parse(it) }
    }
}
