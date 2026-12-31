@file:UseSerializers(DateTimeAsText::class)

package app.optijd.model

import app.optijd.lang.Vehicle
import app.optijd.lang.tr
import app.optijd.time.isAfter
import app.optijd.time.minusMinutes
import app.optijd.time.minutesBetween
import app.optijd.time.number
import app.optijd.time.plusDays
import app.optijd.time.plusMinutes
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atTime
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.jsonPrimitive

/**
 * One step of your routine; [minutes] = time until the next step starts. [bell]: an alarm when it starts;
 * [extra]: more alarms, so many minutes after that. They don't take time themselves.
 */
@Serializable
data class Step(val id: Long, val name: String, val minutes: Int, val bell: Boolean = false, val extra: List<Int> = emptyList())

/** A routine, e.g. "Ochtend": only your own steps, no travel. */
@Serializable
data class Template(val id: Long, val name: String, val steps: List<Step>) {
    /** Your own [minutes] for one time, after this routine was [old]: they stay, except for steps that are gone or whose minutes you just changed here. */
    fun keep(old: Template, minutes: Map<Long, Int>) = minutes.filterKeys { id -> steps.any { s -> s.id == id && s.minutes == old.steps.find { it.id == id }?.minutes } }
}

/** A point on the map, e.g. Padualaan 99 in Utrecht. */
data class Spot(val lat: Double, val lon: Double)

/** Old (v0.5–0.6): places and destinations had a station. Only read to turn it into a location. */
@Serializable
data class Station(val code: String, val name: String, val lat: Double? = null, val lon: Double? = null)

/** How you get to the train: cycle or walk to the first stop, or walk to a bus stop and take the [BUS] (or tram or metro) from there. */
@Serializable(ByAsBike::class)
enum class By { BIKE, WALK, BUS }

/** How you travel: by public transport ([TRAIN]), or the whole way by [CAR] or [BIKE]. */
@Serializable(TravelAsCar::class)
enum class Travel { TRAIN, CAR, BIKE }

/** A choice that used to be true or false: it is still written like that, with [word] for the [third]. */
open class OrWord<T : Enum<T>>(name: String, private val yes: T, private val no: T, private val third: T, private val word: String) : KSerializer<T> {
    override val descriptor = PrimitiveSerialDescriptor(name, PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: T) = if (value == third) encoder.encodeString(word) else encoder.encodeBoolean(value == yes)
    override fun deserialize(decoder: Decoder) = when ((decoder as JsonDecoder).decodeJsonElement().jsonPrimitive.content) {
        "true" -> yes
        word -> third
        else -> no
    }
}

/** Up to v0.13 it was "bike". */
object ByAsBike : OrWord<By>("By", By.BIKE, By.WALK, By.BUS, "bus")

/** Up to v0.17 it was "car". */
object TravelAsCar : OrWord<Travel>("Travel", Travel.CAR, Travel.TRAIN, Travel.BIKE, "bike")

/** Your bike: [electric] or not, and how fast it goes without wind, in km/h. */
data class Bike(val electric: Boolean, val speed: Int)

/**
 * Where you leave from, e.g. "Thuis": a location ([lat]/[lon], shown as [locationLabel]) and how you
 * usually get to the train. The route planner picks the stop, train or bus itself.
 * The special place [HERE] is your GPS position.
 */
@Serializable
data class Place(
    val id: Long,
    val name: String,
    val lat: Double? = null,
    val lon: Double? = null,
    val locationLabel: String = "",
    @SerialName("bike") val by: By = By.BIKE,
    val station: Station? = null,
) {
    val here get() = id == HERE
    val spot get() = if (lat != null && lon != null) Spot(lat, lon) else null

    companion object {
        const val HERE = -1L
    }
}

/** Where you have to be: a location, and [marginMinutes] to be there early. */
@Serializable
data class Destination(
    val id: Long,
    val name: String,
    val lat: Double? = null,
    val lon: Double? = null,
    val locationLabel: String = "",
    val marginMinutes: Int = 0,
    val station: Station? = null,
) {
    val spot get() = if (lat != null && lon != null) Spot(lat, lon) else null
}

/** A search result: an address, a place (school, shop), or a stop. [area] = town, if not in [name]. */
@Serializable
data class Hit(val id: String, val name: String, val area: String, val lat: Double, val lon: Double, val kind: HitKind) {
    val label get() = if (area.isEmpty() || name.contains(area)) name else "$name, $area"
}

enum class HitKind { ADDRESS, PLACE, TRAIN, STOP }

/**
 * One vehicle of a trip, e.g. the IC 31 from Utrecht Centraal (spoor 7) towards Dordrecht.
 * Times are the timetable; [delay]/[arriveDelay] are live minutes on top ([live] = there is live info).
 * [tripId] asks for this very train again later (empty in lists from before v0.9); [cancelled] = it does not run (or not
 * at your stop); [walk] = minutes to walk here from the ride before.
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
    val tripId: String = "",
    val cancelled: Boolean = false,
    val walk: Int = 0,
) {
    val departLive: LocalDateTime get() = depart.plusMinutes(delay.toLong())
    val arriveLive: LocalDateTime get() = arrive.plusMinutes(arriveDelay.toLong())

    /** On the safe side: be there by [leaves], and off again by [there]. */
    val leaves: LocalDateTime get() = minOf(depart, departLive)
    val there: LocalDateTime get() = maxOf(arrive, arriveLive)

    val vehicle
        get() = when (mode) {
            "BUS", "COACH" -> Vehicle.BUS
            "TRAM" -> Vehicle.TRAM
            "SUBWAY", "METRO" -> Vehicle.METRO
            "FERRY" -> Vehicle.FERRY
            else -> Vehicle.TRAIN
        }

    /** The same vehicle; you can get on somewhere else. */
    fun same(o: Ride) = if (tripId.isNotEmpty() && o.tripId.isNotEmpty()) tripId == o.tripId else name == o.name && from == o.from && depart == o.depart

    /** "Trein", "Bus", ... for the list. */
    val kind get() = tr.vehicle(vehicle)
}

/**
 * Driving all the way: minutes [road] without traffic, [jam] usual jams (most on [jamRoad], "A9") and [works] roadworks.
 * [lat]/[lon] = where you leave (for Google Maps); [note] = something to watch out for.
 */
@Serializable
data class CarInfo(
    val road: Int, val jam: Int, val works: Int, val jamRoad: String? = null, val lat: Double, val lon: Double, val note: String? = null,
)

/**
 * Cycling all the way, [metres] far: minutes [road] without wind, and [wind] on top for what blows against you. [electric] and [speed]: on
 * which [Bike]. [lat]/[lon] = where you leave (for Google Maps); [forecast]: the wind was known; [note] = something to watch out for.
 */
@Serializable
data class BikeInfo(
    val road: Int, val wind: Int, val metres: Int, val electric: Boolean, val speed: Int, val lat: Double, val lon: Double,
    val forecast: Boolean = true, val note: String? = null,
)

/**
 * A connection door to door. [depart] = the first vehicle leaves, [arrive] = you are at the door
 * (both on the safe side: earliest departure, latest arrival). [access] = minutes cycling/walking to the
 * first vehicle, [egress] = walking after the last one. Without [rides] it is just cycling/walking, from [depart].
 */
@Serializable
data class Trip(
    val depart: LocalDateTime,
    val arrive: LocalDateTime,
    val transfers: Int = 0,
    val rides: List<Ride> = emptyList(),
    val access: Int = 0,
    val egress: Int = 0,
    val car: CarInfo? = null,
    val bike: BikeInfo? = null,
) {
    /** The whole way by car or by bike, planned to be there exactly in time: where it starts. Null with public transport, or when that comes down to a walk or a short ride. */
    val route get() = car?.let { Spot(it.lat, it.lon) } ?: bike?.let { Spot(it.lat, it.lon) }

    /** When you leave the door (before any extra minutes on the station). */
    val start: LocalDateTime get() = depart.minusMinutes(access.toLong())
    val rideEnd: LocalDateTime get() = arrive.minusMinutes(egress.toLong())
    val minutes get() = minutesBetween(depart, rideEnd).toInt()

    /** Door to door, in minutes. */
    val doorMinutes get() = minutesBetween(start, arrive).toInt()

    /** Minutes you cycle or walk yourself: to the first stop and from the last, or the whole way. */
    val ownMinutes get() = if (rides.isEmpty()) doorMinutes else access + egress
    val live get() = rides.any { it.live }

    /** The first vehicle is a bus, tram, metro or ferry. */
    val busFirst get() = rides.isNotEmpty() && rides[0].vehicle != Vehicle.TRAIN

    /** The first train in [rides]; what is before it brings you there. 0 when it starts with a train, or when there is none. */
    val main get() = rides.indexOfFirst { it.vehicle == Vehicle.TRAIN }.coerceAtLeast(0)

    /** Largest live delay of any ride, in minutes. */
    val delay get() = rides.maxOfOrNull { maxOf(it.delay, it.arriveDelay) } ?: 0

    /** The first ride you can't take any more because the one before it is too late: the change is missed. */
    val missed: Ride?
        get() = rides.zipWithNext().firstOrNull { (a, b) -> a.arriveLive.plusMinutes(maxOf(b.walk, 1).toLong()).isAfter(b.departLive) }
            // A change that was already that tight in the timetable is not suddenly missed.
            ?.takeIf { (a, b) -> a.arriveDelay > b.delay }?.second

    /** You can't travel like this any more: something is cancelled, or a change is missed. */
    val broken get() = rides.any { it.cancelled } || missed != null

    /** The same trip with new live info in its [rides]; on the safe side: earliest departure, latest arrival. */
    fun withRides(rides: List<Ride>) = if (rides.isEmpty()) this else copy(
        depart = rides.first().leaves,
        arrive = rides.last().there.plusMinutes(egress.toLong()),
        rides = rides,
    )
}

/**
 * Everything needed to (re)compute one list: snapshots of template/place/destination, the trains
 * that were found, and this plan's own tweaks (skipped steps, changed minutes, chosen train).
 * [kept] = the trip this list stays with once there is live info about it: a delay shows, but never quietly picks another train.
 * [held] = the trip you had when you started to look for another bus to the train: its train stays when it can.
 * Settings (kept in step with Instellingen): [preferDirect] = take a trip without transfers if it leaves at most this
 * many minutes earlier; [by] = how you get to the train; [extra] = minutes on the station to park and reach
 * the platform; [weight] = how much each minute of cycling or walking counts, in percent (200 = as 2 minutes).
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
    @SerialName("bike") val by: By = By.BIKE,
    val extra: Int = 0,
    val weight: Int = 100,
    val kept: Int? = null,
    val held: Int? = null,
) {
    /** Which list this is: same destination, same moment. */
    val key get() = "${dest.id} $arriveBy"
    val travel get() = if (trips.any { it.car != null }) Travel.CAR else if (bike != null) Travel.BIKE else Travel.TRAIN
    val bike get() = trips.firstNotNullOfOrNull { it.bike }
    val rules get() = Rules(preferDirect, extra, weight / 100.0)

    /** Back to the trip optijd suggests, or to stay with [kept]. */
    fun unpicked(kept: Int? = null) = copy(pick = null, held = null, kept = kept)

    /** Another bus to the train: [new] instead of [old]. */
    fun withBus(old: Trip, new: Trip): PlanInput {
        val all = if (new in trips) trips else trips + new
        return copy(trips = all, pick = all.indexOf(new), held = held ?: trips.indexOf(old).takeIf { it >= 0 })
    }
}

/**
 * A list that comes back every week, e.g. School 09:00 on Monday and Wednesday ([days]: 1 = Monday … 7). [dest] and [from]
 * are as they were; saved places are looked up again, so a changed address counts here too. [electric]: on which bike.
 */
@Serializable
data class Repeat(
    val id: Long, val dest: Destination, val from: Place, val time: String, val days: Set<Int>, val templateId: Long,
    @SerialName("bike") val by: By, @SerialName("car") val travel: Travel, val electric: Boolean = false,
) {
    /** The first time from [now] on, or null without days. */
    fun next(now: LocalDateTime): LocalDateTime? =
        (0L..7L).map { now.date.plusDays(it).atTime(LocalTime.parse(time)) }.firstOrNull { it.dayOfWeek.number in days && it.isAfter(now) }
}

/**
 * What you were last told about [trip] (its first train) in list [list]: so many minutes of [delay], and too [late] or not.
 * [text] stays above the list when it had to change to another trip.
 */
@Serializable
data class Told(val list: String, val trip: String, val delay: Int = 0, val late: Boolean = false, val text: String = "")

/** One alarm: rings [at], [after] minutes after the start of step [step] (0 = its 🔔, otherwise an extra one), called [label]. */
@Serializable
data class Ring(val at: LocalDateTime, val label: String, val step: Long, val after: Int = 0) {
    /** The same alarm, also when its time changes. */
    val id get() = "$step+$after"
}

/**
 * The alarms you switched on for one list: being at [dest] by [arriveBy]. [rings] still have to go off; [done] = the ones
 * that rang or that you don't need because you are awake, with the time they were meant for. [chimes]: a short signal when a
 * next step starts; they rang or not in [done] too. [basis] = where they come from (not known for alarms from before v0.14).
 */
@Serializable
data class AlarmSet(
    val destId: Long, val dest: String, val arriveBy: LocalDateTime, val rings: List<Ring>, val done: Map<String, LocalDateTime> = emptyMap(),
    val chimes: List<Ring> = emptyList(), val basis: Basis? = null,
)

/**
 * What the alarms of a list were made from: the routine, when you leave, and what you changed for this time. Enough to make them
 * again when you change that routine while another list is on the screen.
 */
@Serializable
data class Basis(val template: Long, val leave: LocalDateTime, val skipped: Set<Long> = emptySet(), val minutes: Map<Long, Int> = emptyMap())

/**
 * How to pick a trip. [preferDirect]: a trip without transfers wins if you leave for it at most N min earlier.
 * [extra]: minutes on the station. [weight]: each minute you cycle or walk counts as this many minutes earlier away.
 */
data class Rules(val preferDirect: Int? = null, val extra: Int = 0, val weight: Double = 1.0)

enum class Kind { STEP, LEAVE, BUS, TRAIN, LEG, ARRIVE }

/**
 * One line of the computed list. [until] = when you get off, [mode] = the vehicle ([Ride.mode]), [trip] its details; [stepId] links back
 * to the template step.
 */
data class PlanItem(
    val time: LocalDateTime,
    val label: String,
    val minutes: Int?,
    val kind: Kind,
    val until: LocalDateTime? = null,
    val mode: String? = null,
    val stepId: Long? = null,
    val trip: Trip? = null,
    val bell: Boolean = false,
    val extra: List<Int> = emptyList(),
)

/** The computed list; [tripIndex] = chosen trip in the trip list. [expected] = when you will be there, if that is too late. */
data class Plan(
    val items: List<PlanItem>, val tripIndex: Int? = null, val arrival: Arrival = Arrival.ON_TIME, val expected: LocalDateTime? = null,
) {
    val wakeUp get() = items.first().time
    val late get() = arrival == Arrival.LATE
}

/** How you arrive: in time, [TIGHT] (5 min or less to spare, or inside the destination's margin), or [LATE]. */
enum class Arrival { ON_TIME, TIGHT, LATE }

object DateTimeAsText : KSerializer<LocalDateTime> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDateTime", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDateTime) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDateTime = LocalDateTime.parse(decoder.decodeString())
}
