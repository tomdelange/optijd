package app.optijd.data

import app.optijd.engine.PlaceSearch
import app.optijd.model.Hit
import app.optijd.model.HitKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Search for a location, two sources at once:
 * PDOK Locatieserver (Dutch government, free: every address, postcode, street and town) and
 * Transitous/OpenStreetMap (schools, shops, stations). When you type a number, addresses come first.
 */
class Places(private val http: Fetch, private val transitous: Transitous) : PlaceSearch {

    override suspend fun places(query: String): List<Hit> = coroutineScope {
        val types = enc("type:(adres OR postcode OR weg OR woonplaats)")
        val pdok = async { attempt { parsePdok(http.get("$PDOK/suggest?q=${enc(query)}&rows=8&fl=$FIELDS&fq=$types", "PDOK")) } }
        val osm = async { attempt { transitous.geocode(query) } }
        merge(query, pdok.await(), osm.await())
    }

    override suspend fun addressAt(lat: Double, lon: Double): Hit? =
        parsePdok(http.get("$PDOK/reverse?lat=${coord(lat)}&lon=${coord(lon)}&type=adres&rows=1&fl=$FIELDS", "PDOK")).firstOrNull()

    private companion object {
        const val PDOK = "https://api.pdok.nl/bzk/locatieserver/search/v3_1"
        const val FIELDS = "id,weergavenaam,type,centroide_ll"
    }
}

private suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}

/** Both lists in one: addresses first when the query has a digit (house number, postcode). Fails only if both failed. */
internal fun merge(query: String, pdok: Result<List<Hit>>, osm: Result<List<Hit>>): List<Hit> {
    if (pdok.isFailure && osm.isFailure) throw pdok.exceptionOrNull()!!
    val addresses = pdok.getOrDefault(emptyList())
    val places = osm.getOrDefault(emptyList())
    val list = if (query.any(Char::isDigit)) addresses + places else places + addresses
    return list.distinctBy { it.label.lowercase() }.take(12)
}

@Serializable private class PdokAnswer(val response: PdokDocs)
@Serializable private class PdokDocs(val docs: List<PdokDoc> = emptyList())

@Serializable
private class PdokDoc(
    val id: String = "",
    val weergavenaam: String,
    @SerialName("centroide_ll") val point: String? = null,
)

/** PDOK docs → hits; the point comes as "POINT(lon lat)". */
internal fun parsePdok(body: String): List<Hit> =
    json.decodeFromString<PdokAnswer>(body).response.docs.mapNotNull { d ->
        val xy = d.point?.removePrefix("POINT(")?.removeSuffix(")")?.split(' ')?.mapNotNull(String::toDoubleOrNull)
        if (xy == null || xy.size != 2) null else Hit(d.id, d.weergavenaam, "", xy[1], xy[0], HitKind.ADDRESS)
    }
