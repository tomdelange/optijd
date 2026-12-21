package app.optijd.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import app.optijd.model.Destination
import app.optijd.model.Place
import app.optijd.model.Step
import app.optijd.model.Template
import java.io.File

/** Everything the user saves. New fields need a default so older files keep loading. */
@Serializable
data class AppData(
    val templates: List<Template> = emptyList(),
    val places: List<Place> = emptyList(),
    val destinations: List<Destination> = emptyList(),
    val nsApiKey: String = "",
) {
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

/** One small JSON file, kept in memory as a StateFlow; every change is written straight away. */
class Store(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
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
