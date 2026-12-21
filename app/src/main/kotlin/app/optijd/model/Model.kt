@file:UseSerializers(DateTimeAsText::class)

package app.optijd.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.Duration
import java.time.LocalDateTime

/** One step of your routine; [minutes] = time until the next step starts. */
@Serializable
data class Step(val id: Long, val name: String, val minutes: Int)

/** A routine, e.g. "Ochtend": only your own steps, no travel. */
@Serializable
data class Template(val id: Long, val name: String, val steps: List<Step>)

/** A stop from Transitous; [code] is its stop id ("" = typed by hand in v0.4, must be picked again). */
@Serializable
data class Station(val code: String, val name: String, val lat: Double? = null, val lon: Double? = null) {
    val picked get() = code.isNotEmpty()
}

/**
 * Where you leave from, e.g. "Thuis": 10 min fietsen to your station.
 * [lat]/[lon] = where the place is (to pick it automatically when you are there), [locationLabel] e.g. "Stationsplein 1, Amersfoort".
 * The special place [HERE] is your GPS position: Transitous then picks the station and the way there.
 */
@Serializable
data class Place(
    val id: Long,
    val name: String,
    val station: Station? = null,
    val toStationMinutes: Int = 10,
    val travelLabel: String = "Fietsen",
    val lat: Double? = null,
    val lon: Double? = null,
    val locationLabel: String = "",
) {
    val here get() = id == HERE

    companion object {
        const val HERE = -1L
    }
}

/** A search result: a stop (with its Transitous [id]) or an address/place (id may be empty). [area] = town. */
data class Hit(val id: String, val name: String, val area: String, val lat: Double, val lon: Double, val kind: HitKind) {
    fun station() = Station(id, name, lat, lon)
    val label get() = if (area.isEmpty() || name.contains(area)) name else "$name, $area"
}

enum class HitKind { TRAIN, STOP, ADDRESS }

/**
 * Where you have to be.
 * byTrain: [travelMinutes] = station → destination ("laatste stuk").
 * direct:  [travelMinutes] = the whole trip from where you leave.
 */
@Serializable
data class Destination(
    val id: Long,
    val name: String,
    val byTrain: Boolean = true,
    val station: Station? = null,
    val travelMinutes: Int = 0,
    val marginMinutes: Int = 0,
)

/**
 * One vehicle of a trip, e.g. the IC 31 from Utrecht Centraal (spoor 7) towards Dordrecht.
 * Times are the timetable; [delay]/[arriveDelay] are live minutes on top ([live] = there is live info).
 */
@Serializable
data class Ride(
    val mode: String,
    val name: String,
    val headsign: String = "",
    val from: String,
    val to: String,
    val depart: LocalDateTime,
    val arrive: LocalDateTime,
    val track: String? = null,
    val arriveTrack: String? = null,
    val delay: Int = 0,
    val arriveDelay: Int = 0,
    val live: Boolean = false,
) {
    /** "Trein", "Bus", ... for the list. */
    val kind
        get() = when (mode) {
            "BUS", "COACH" -> "Bus"
            "TRAM" -> "Tram"
            "SUBWAY", "METRO" -> "Metro"
            "FERRY" -> "Pont"
            else -> "Trein"
        }
}

/**
 * A connection: the first vehicle leaves at [depart], you are there at [arrive] (both on the safe side:
 * earliest departure, latest arrival). [access] = minutes cycling/walking before the first vehicle, when
 * starting from a GPS point. [rides] is empty for hand-made trips.
 */
@Serializable
data class Trip(
    val depart: LocalDateTime,
    val arrive: LocalDateTime,
    val transfers: Int = 0,
    val rides: List<Ride> = emptyList(),
    val access: Int = 0,
) {
    val minutes get() = Duration.between(depart, arrive).toMinutes().toInt()
    val label get() = rides.firstOrNull()?.kind ?: "Trein"
    val live get() = rides.any { it.live }

    /** Largest live delay of any ride, in minutes. */
    val delay get() = rides.maxOfOrNull { maxOf(it.delay, it.arriveDelay) } ?: 0
}

/**
 * Everything needed to (re)compute one list: snapshots of template/place/destination, the trains
 * that were found, and this plan's own tweaks (skipped steps, changed minutes, chosen train).
 * [preferDirect] = the setting when it was made: take a trip without transfers if it leaves at most this many minutes earlier.
 */
@Serializable
data class PlanInput(
    val templateId: Long,
    val steps: List<Step>,
    val from: Place,
    val dest: Destination,
    val arriveBy: LocalDateTime,
    val trips: List<Trip> = emptyList(),
    val pick: Int? = null,
    val skipped: Set<Long> = emptySet(),
    val minutes: Map<Long, Int> = emptyMap(),
    val preferDirect: Int? = null,
)

enum class Kind { STEP, LEAVE, TRAIN, LEG, ARRIVE }

/** One line of the computed list. [until] = train arrival, [trip] its details; [stepId] links back to the template step. */
data class PlanItem(
    val time: LocalDateTime,
    val label: String,
    val minutes: Int?,
    val kind: Kind,
    val until: LocalDateTime? = null,
    val stepId: Long? = null,
    val trip: Trip? = null,
)

/** The computed list; [tripIndex] = chosen train in the trip list, [late] = that train arrives too late. */
data class Plan(val items: List<PlanItem>, val tripIndex: Int? = null, val late: Boolean = false) {
    val wakeUp get() = items.first().time
}

object DateTimeAsText : KSerializer<LocalDateTime> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDateTime", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDateTime) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDateTime = LocalDateTime.parse(decoder.decodeString())
}
