package app.optijd.data

import app.optijd.model.Destination
import app.optijd.model.Place
import app.optijd.model.PlanInput
import app.optijd.model.Step
import app.optijd.model.Template
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Choices on the Instellingen tab. [preferDirect]: a train without transfers may leave up to [preferDirectMinutes] earlier.
 * From "Hier" (GPS): [hereBike] cycle or walk to the station, plus [hereExtraMinutes] to park and reach the platform.
 */
@Serializable
data class Settings(
    val preferDirect: Boolean = false,
    val preferDirectMinutes: Int = 15,
    val hereBike: Boolean = true,
    val hereExtraMinutes: Int = 3,
    val askedLocation: Boolean = false,
) {
    /** As stored in a new plan: null = always the latest train that fits. */
    val directWithin get() = preferDirectMinutes.takeIf { preferDirect }
}

/** Everything the user saves. New fields need a default so older files keep loading. */
@Serializable
data class AppData(
    val templates: List<Template> = emptyList(),
    val places: List<Place> = emptyList(),
    val destinations: List<Destination> = emptyList(),
    val last: PlanInput? = null,
    val recentTimes: List<String> = listOf("09:00", "12:00", "17:00"),
    val settings: Settings = Settings(),
) {
    fun withTemplate(t: Template) = copy(templates = templates.upsert(t, Template::id))
    fun withPlace(p: Place) = copy(places = places.upsert(p, Place::id))
    fun withDestination(d: Destination) = copy(destinations = destinations.upsert(d, Destination::id))
    fun withoutTemplate(id: Long) = copy(templates = templates.filterNot { it.id == id })
    fun withoutPlace(id: Long) = copy(places = places.filterNot { it.id == id })
    fun withoutDestination(id: Long) = copy(destinations = destinations.filterNot { it.id == id })
    fun editLast(change: (PlanInput) -> PlanInput) = copy(last = last?.let(change))

    companion object {
        /** First launch: the handwritten 09:00 list as a starting point. */
        val seed = AppData(
            templates = listOf(
                Template(
                    1, "Ochtend",
                    listOf(Step(1, "Opstaan", 20), Step(2, "Aankleden", 25), Step(3, "Tanden / WC", 10), Step(4, "Naar beneden", 5)),
                ),
            ),
            places = listOf(Place(1, "Thuis", toStationMinutes = 10)),
            destinations = listOf(Destination(1, "School", travelMinutes = 30)),
        )
    }
}

/** Replace the item with the same id, or append it. */
fun <T> List<T>.upsert(item: T, id: (T) -> Long): List<T> =
    if (any { id(it) == id(item) }) map { if (id(it) == id(item)) item else it } else this + item

/** Move one element, e.g. when dragging a step. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }

/** One small JSON file, kept in memory as a StateFlow; every change is written straight away. */
class Store(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val state = MutableStateFlow(load())
    val data: StateFlow<AppData> = state.asStateFlow()

    fun update(change: (AppData) -> AppData) {
        val next = change(state.value).takeIf { it != state.value } ?: return
        state.value = next
        val tmp = File(file.path + ".tmp")
        tmp.writeText(json.encodeToString(next))
        tmp.renameTo(file)
    }

    private fun load(): AppData =
        runCatching { json.decodeFromString<AppData>(file.readText()) }.getOrNull() ?: AppData.seed

    companion object {
        fun newId() = java.util.UUID.randomUUID().mostSignificantBits
    }
}
