package app.optijd.data

import app.optijd.engine.BikeSource
import app.optijd.engine.Blow
import app.optijd.engine.Wind
import app.optijd.engine.cycle
import app.optijd.lang.tr
import app.optijd.model.Bike
import app.optijd.model.BikeInfo
import app.optijd.model.Spot
import app.optijd.model.Trip
import app.optijd.time.minusMinutes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.serialization.Serializable

/** Cycling all the way: the route of [Valhalla] at your own speed, and the wind forecast of [OpenMeteo] on top. */
class Cycling(
    private val valhalla: Valhalla,
    private val weather: OpenMeteo,
    private val zone: TimeZone = TimeZoneContext.System.get("Europe/Amsterdam"),
) : BikeSource {
    override suspend fun warm() = withContext(Dispatchers.Default) {
        launch { valhalla.warm() }
        weather.warm()
    }

    override suspend fun trip(from: Spot, to: Spot, arriveBy: LocalDateTime, bike: Bike): Trip? = withContext(Dispatchers.Default) {
        val loading = async { weather.wind((from.lat + to.lat) / 2, (from.lon + to.lon) / 2) } // while the server looks for a route
        val routes = try {
            valhalla.routes(from, to, "bicycle", """"bicycle_type":"City","cycling_speed":${bike.speed}""")
        } catch (e: IOException) {
            if (e.noWay) return@withContext null else throw e
        }
        val wind = loading.await()
        val best = routes.map { cycle(it, arriveBy, bike.speed, wind, zone) }.minByOrNull { it.minutes } ?: return@withContext null
        val notes = listOfNotNull(tr.byFerry.takeIf { best.ferry }, tr.noWind.takeIf { !best.known })
        Trip(
            depart = arriveBy.minusMinutes(best.minutes.toLong()), arrive = arriveBy,
            bike = BikeInfo(
                best.road, best.wind, best.metres, bike.electric, bike.speed, from.lat, from.lon, best.known, notes.joinToString("\n").ifEmpty { null },
            ),
        )
    }
}

/**
 * The wind forecast (https://open-meteo.com): free, without an account, for apps without advertising; it asks for credit in the app. It only
 * hears about which part of the country it is, in tenths of a degree (some 10 km), and not when you travel.
 */
class OpenMeteo(private val http: Fetch, private val base: String = "https://api.open-meteo.com") {
    private val answers = Answers(ttl = 3_600_000)

    suspend fun warm() = http.warm("$base/")

    /** The wind of today and the next 15 days. Null when that fails or takes too long: then you get your list without it. */
    suspend fun wind(lat: Double, lon: Double): Wind? {
        val url = "$base/v1/forecast?latitude=${fixed(lat, 1)}&longitude=${fixed(lon, 1)}&hourly=wind_speed_10m,wind_direction_10m" +
            "&wind_speed_unit=ms&timeformat=unixtime&forecast_days=16"
        return try {
            withTimeoutOrNull(PATIENCE) { parseWind(answers.find(url) ?: http.get(url, "Open-Meteo").also { answers.keep(url, it) }) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        const val PATIENCE = 4_000L
    }
}

@Serializable private class ForecastDto(val hourly: HourlyDto)
@Serializable private class HourlyDto(val time: List<Long>, val wind_speed_10m: List<Double?>, val wind_direction_10m: List<Double?>)

/** An Open-Meteo answer → the wind of each hour it knows. */
internal fun parseWind(body: String): Wind = json.decodeFromString<ForecastDto>(body).hourly.run {
    Wind(time.indices.mapNotNull { i -> Blow(wind_speed_10m[i] ?: return@mapNotNull null, wind_direction_10m[i] ?: return@mapNotNull null).let { time[i] to it } }.toMap())
}
