package app.optijd.data

import app.optijd.model.AlarmSet
import app.optijd.model.Destination
import app.optijd.model.Hit
import app.optijd.model.Place
import app.optijd.model.PlanInput
import app.optijd.model.Rules
import app.optijd.model.Step
import app.optijd.model.Template
import app.optijd.model.Trip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Choices on the Instellingen screen (⚙). [preferDirect]: a trip without transfers may leave up to [preferDirectMinutes] earlier.
 * [extraMinutes] on the station to park and reach the platform. From "Hier" (GPS): [hereBike] cycle or walk.
 * [car]: the last choice between public transport and driving. [lastUpdateCheck] = day (epoch day) the app last looked for a new version.
 */
@Serializable
data class Settings(
    val preferDirect: Boolean = false,
    val preferDirectMinutes: Int = 15,
    val hereBike: Boolean = true,
    val extraMinutes: Int = 3,
    val askedLocation: Boolean = false,
    val lastUpdateCheck: Long = 0,
    val ownWeight: Int = 100,
    val moreChoices: Boolean = false,
    val car: Boolean = false,
) {
    /** As stored in a new plan: null = always the latest train that fits. */
    val directWithin get() = preferDirectMinutes.takeIf { preferDirect }

    /** The trip rules for a list: [ownWeight] in percent (200 = a minute of cycling counts as 2). */
    val rules get() = Rules(directWithin, extraMinutes, ownWeight / 100.0)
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
    val recentHits: List<Hit> = emptyList(),
    val activeTemplate: Long? = null,
    val alarm: AlarmSet? = null,
) {
    /** The routine for new lists (switched with the chips in the ✏ editor). */
    val template get() = templates.find { it.id == (activeTemplate ?: last?.templateId) } ?: templates.firstOrNull()

    fun withTemplate(t: Template) = copy(templates = templates.upsert(t, Template::id))
    fun withPlace(p: Place) = copy(places = places.upsert(p, Place::id))
    fun withDestination(d: Destination) = copy(destinations = destinations.upsert(d, Destination::id))
    /** Remove a routine; when it was the one in use, the next one takes over (also in the current list). */
    fun withoutTemplate(id: Long): AppData {
        val rest = copy(templates = templates.filterNot { it.id == id })
        return if (template?.id == id && rest.templates.isNotEmpty()) rest.useTemplate(rest.templates.first().id) else rest
    }

    /**
     * Change a routine (✏ editor). The current list made with it follows straight away; its own changes for this
     * time stay, except for steps whose minutes you just changed in the routine.
     */
    fun editTemplate(id: Long, change: (Template) -> Template): AppData {
        val old = templates.find { it.id == id } ?: return this
        val new = change(old)
        val list = last?.takeIf { it.templateId == id }?.let { p ->
            val ids = new.steps.map(Step::id).toSet()
            val changed = new.steps.filter { s -> old.steps.find { it.id == s.id }?.minutes != s.minutes }.map(Step::id).toSet()
            p.copy(steps = new.steps, minutes = p.minutes.filterKeys { it in ids && it !in changed }, skipped = p.skipped intersect ids)
        }
        return copy(templates = templates.upsert(new, Template::id), last = list ?: last)
    }

    /** Use another routine: for new lists, and the current list switches straight away. */
    fun useTemplate(id: Long): AppData {
        val t = templates.find { it.id == id } ?: return this
        return copy(activeTemplate = id, last = last?.copy(templateId = id, steps = t.steps, skipped = emptySet(), minutes = emptyMap()))
    }
    /** "+ Nieuw": a copy of the routine in use (or a one-step start), named [name], and switch to it. */
    fun copyTemplate(name: String): AppData {
        val steps = template?.steps ?: listOf(Step(0, "Opstaan", 20))
        val t = Template(Store.newId(), name, steps.map { it.copy(id = Store.newId()) })
        return withTemplate(t).useTemplate(t.id)
    }

    /** A free name for a copy: "Ochtend" → "Ochtend 2", "Ochtend 2" → "Ochtend 3". */
    fun copyName(name: String): String {
        val base = name.replace(Regex(" \\d+$"), "")
        return generateSequence(2) { it + 1 }.map { "$base $it" }.first { n -> templates.none { it.name == n } }
    }

    /** No saved place with a location yet: the welcome screen asks where home is. */
    val needsHome get() = places.none { it.spot != null }

    /** Welcome screen: home goes in "Thuis" (or the first place without a location, or a new one). */
    fun withHome(lat: Double, lon: Double, label: String, bike: Boolean): AppData {
        val home = places.find { it.name.equals("Thuis", ignoreCase = true) } ?: places.find { it.spot == null } ?: Place(Store.newId(), "Thuis")
        return withPlace(home.copy(lat = lat, lon = lon, locationLabel = label, bike = bike))
    }
    fun withoutPlace(id: Long) = copy(places = places.filterNot { it.id == id })
    fun withoutDestination(id: Long) = copy(destinations = destinations.filterNot { it.id == id })
    fun editLast(change: (PlanInput) -> PlanInput) = copy(last = last?.let(change))

    /**
     * The rest of the trips for [list] came in (more choices for ‹ ›). Your own changes stay, also the trip you picked.
     * Nothing happens when you made another list in the meantime.
     */
    fun withMoreTrips(list: PlanInput, trips: List<Trip>): AppData {
        val now = last?.takeIf { it.trips == list.trips && it.arriveBy == list.arriveBy && it.dest.id == list.dest.id } ?: return this
        val picked = now.pick?.let(now.trips::getOrNull)
        val all = if (picked == null || picked in trips) trips else trips + picked
        return copy(last = now.copy(trips = all, pick = picked?.let(all::indexOf)))
    }

    /**
     * New Instellingen. They count straight away, also for the current list: its trip goes back to the suggestion
     * when the rules changed (no new search needed, the trips are saved).
     */
    fun withSettings(s: Settings): AppData {
        val list = last?.let { p ->
            val new = p.copy(preferDirect = s.directWithin, extra = s.extraMinutes, weight = s.ownWeight)
            if (new == p) p else new.copy(pick = null)
        }
        return copy(settings = s, last = list)
    }

    /** Remember a search pick, newest first, so the next search shows it straight away. */
    fun withRecent(hit: Hit) = copy(recentHits = (listOf(hit) + recentHits.filterNot { it.label == hit.label }).take(8))

    /**
     * Files from v0.5–0.6: a place or destination had a station instead of a location. The station becomes
     * the location, so nothing is lost. A saved plan without a destination location can't be redone: dropped.
     */
    fun migrated(): AppData {
        val old = places.any { it.station != null } || destinations.any { it.station != null } || (last != null && last.dest.spot == null)
        if (!old) return this
        return copy(
            places = places.map { p ->
                val s = p.station
                if (s == null) p
                else if (p.spot == null && s.lat != null) p.copy(lat = s.lat, lon = s.lon, locationLabel = s.name, station = null)
                else p.copy(station = null)
            },
            destinations = destinations.map { d ->
                val s = d.station
                if (s == null) d
                else if (d.spot == null && s.lat != null) d.copy(lat = s.lat, lon = s.lon, locationLabel = s.name, station = null)
                else d.copy(station = null)
            },
            last = last?.takeIf { it.dest.spot != null },
        )
    }

    companion object {
        /** First launch: the handwritten 09:00 list as a starting point. */
        val seed = AppData(
            templates = listOf(
                Template(
                    1, "Ochtend",
                    listOf(Step(1, "Opstaan", 20), Step(2, "Aankleden", 25), Step(3, "Tanden / WC", 10), Step(4, "Naar beneden", 5)),
                ),
            ),
            places = listOf(Place(1, "Thuis")),
            destinations = listOf(Destination(1, "School")),
        )
    }
}

/** Replace the item with the same id, or append it. */
fun <T> List<T>.upsert(item: T, id: (T) -> Long): List<T> =
    if (any { id(it) == id(item) }) map { if (id(it) == id(item)) item else it } else this + item

/** Move one element, e.g. when dragging a step. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }

/** What happened when the saved file could not be read: the backup was used, or there was none and you start again. */
enum class LoadProblem { RESTORED, LOST }

/**
 * One small JSON file, kept in memory as a StateFlow; every change is written straight away. Each start with a
 * readable file refreshes a backup (.bak). An unreadable file is kept as .kapot, and the backup takes its place.
 */
class Store(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val backup = File(file.path + ".bak")

    /** Set when the file was unreadable at this start; the app tells you once. */
    var problem: LoadProblem? = null
        private set
    private val state = MutableStateFlow(load())
    val data: StateFlow<AppData> = state.asStateFlow()

    fun update(change: (AppData) -> AppData) {
        val next = change(state.value).takeIf { it != state.value } ?: return
        state.value = next
        write(file, json.encodeToString(next))
    }

    private fun load(): AppData {
        if (!file.exists()) return AppData.seed
        read(file)?.let { data ->
            val _ = runCatching { write(backup, file.readText()) } // no backup (disk full) is no reason not to start
            return data
        }
        val saved = read(backup)
        problem = if (saved != null) LoadProblem.RESTORED else LoadProblem.LOST
        val data = saved ?: AppData.seed
        val _ = runCatching {
            file.copyTo(File(file.path + ".kapot"), overwrite = true)
            write(file, json.encodeToString(data))
        }
        return data
    }

    private fun read(f: File): AppData? = runCatching { json.decodeFromString<AppData>(f.readText()).migrated() }.getOrNull()

    /** First a temporary file, then swap: a crash halfway never leaves half a file. */
    private fun write(to: File, text: String) {
        val tmp = File(to.path + ".tmp")
        tmp.writeText(text)
        tmp.renameTo(to)
    }

    companion object {
        fun newId() = java.util.UUID.randomUUID().mostSignificantBits
    }
}
