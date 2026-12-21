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

/** A train connection (example timetable now, NS in fase 3). */
@Serializable
data class Trip(val depart: LocalDateTime, val arrive: LocalDateTime, val transfers: Int = 0) {
    val minutes get() = Duration.between(depart, arrive).toMinutes().toInt()
}

/**
 * Everything needed to (re)compute one list: snapshots of template/place/destination, the trains
 * that were found, and this plan's own tweaks (skipped steps, changed minutes, chosen train).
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
)

enum class Kind { STEP, LEAVE, TRAIN, LEG, ARRIVE }

/** One line of the computed list. [until] = train arrival; [stepId] links back to the template step. */
data class PlanItem(
    val time: LocalDateTime,
    val label: String,
    val minutes: Int?,
    val kind: Kind,
    val until: LocalDateTime? = null,
    val stepId: Long? = null,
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
