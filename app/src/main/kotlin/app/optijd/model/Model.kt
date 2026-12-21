package app.optijd.model

import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.LocalDateTime

/** One step of your routine; [minutes] = time until the next step starts. */
@Serializable
data class Step(val id: Long, val name: String, val minutes: Int)

/** A routine, e.g. "Ochtend": only your own steps, no travel. */
@Serializable
data class Template(val id: Long, val name: String, val steps: List<Step>)

@Serializable
data class Station(val code: String, val name: String)

/** Where you leave from, e.g. "Thuis": 10 min fietsen to your station. */
@Serializable
data class Place(
    val id: Long,
    val name: String,
    val station: Station? = null,
    val toStationMinutes: Int = 10,
    val travelLabel: String = "Fietsen",
    val lat: Double? = null,
    val lon: Double? = null,
)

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

/** A train connection (from NS, fase 3). */
data class Trip(val depart: LocalDateTime, val arrive: LocalDateTime, val transfers: Int = 0) {
    val minutes get() = Duration.between(depart, arrive).toMinutes().toInt()
}

enum class Kind { STEP, LEAVE, TRAIN, ARRIVE }

/** One line of the computed list. [until] is set for the train (arrival time). */
data class PlanItem(
    val time: LocalDateTime,
    val label: String,
    val minutes: Int?,
    val kind: Kind,
    val until: LocalDateTime? = null,
)

/** The computed list; [tripIndex] = chosen train in the trip list, [late] = that train arrives too late. */
data class Plan(val items: List<PlanItem>, val tripIndex: Int? = null, val late: Boolean = false) {
    val wakeUp get() = items.first().time
}
