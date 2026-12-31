package app.optijd.data

import app.optijd.lang.isHome
import app.optijd.lang.tr
import app.optijd.model.AlarmSet
import app.optijd.model.Bike
import app.optijd.model.By
import app.optijd.model.Destination
import app.optijd.model.Hit
import app.optijd.model.Place
import app.optijd.model.PlanInput
import app.optijd.model.Repeat
import app.optijd.model.Rules
import app.optijd.model.Step
import app.optijd.model.Template
import app.optijd.model.Told
import app.optijd.model.Travel
import app.optijd.model.Trip
import app.optijd.time.between
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A sound of the phone. */
@Serializable
data class Tone(val uri: String, val name: String)

/** A short signal when a next step starts: [on], and how. [tone]: null = optijd's own. */
@Serializable
data class Chime(
    val on: Boolean = true, val sound: Boolean = true, val shake: Boolean = false, val light: Boolean = false, val voice: Boolean = false,
    val tone: Tone? = null,
)

/**
 * Choices on the Instellingen screen (⚙). [preferDirect]: a trip without transfers may leave up to [preferDirectMinutes] earlier.
 * [extraMinutes] on the station to park and reach the platform. From "Hier" (GPS): [hereBy], how you get to the train.
 * [travel]: the last choice between public transport, driving and cycling, and [electric]: on which bike; [bikeSpeed] and [electricSpeed] in km/h.
 * [notify]: tell about delays, also when the app is closed
 * ([askedNotify]: Android's question was shown). [agenda]: show appointments, null = not asked yet. [alarmTone]: null = the alarm sound of the phone. [lastUpdateCheck] = day (epoch day) the app last looked for a new version.
 */
@Serializable
data class Settings(
    val preferDirect: Boolean = false,
    val preferDirectMinutes: Int = 15,
    @SerialName("hereBike") val hereBy: By = By.BIKE,
    val extraMinutes: Int = 3,
    val askedLocation: Boolean = false,
    val lastUpdateCheck: Long = 0,
    val ownWeight: Int = 100,
    val moreChoices: Boolean = false,
    @SerialName("car") val travel: Travel = Travel.TRAIN,
    val electric: Boolean = false,
    val bikeSpeed: Int = 18,
    val electricSpeed: Int = 24,
    val notify: Boolean = true,
    val askedNotify: Boolean = false,
    val agenda: Boolean? = null,
    val chime: Chime = Chime(),
    val alarmTone: Tone? = null,
    val knowsIPhone: Boolean = false,
) {
    /** As stored in a new plan: null = always the latest train that fits. */
    val directWithin get() = preferDirectMinutes.takeIf { preferDirect }

    fun bike(electric: Boolean = this.electric) = Bike(electric, if (electric) electricSpeed else bikeSpeed)

    /** The trip rules for a list: [ownWeight] in percent (200 = a minute of cycling counts as 2). */
    val rules get() = Rules(directWithin, extraMinutes, ownWeight / 100.0)
}

/**
 * Everything the user saves. New fields need a default so older files keep loading. [loose] and [looseFrom]: the last address
 * you chose without saving it. [repeats]: lists that come back every week. [told]: the last news about a delay. [bells]: the
 * steps have 🔔 (since v0.10). The alarms themselves are in [AlarmStore].
 */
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
    val loose: Destination? = null,
    val looseFrom: Place? = null,
    val repeats: List<Repeat> = emptyList(),
    val told: Told? = null,
    val bells: Boolean = false,
) {
    /** The routine for new lists (switched with the chips in the ✏ editor). */
    val template get() = templates.find { it.id == (activeTemplate ?: last?.templateId) } ?: templates.firstOrNull()

    fun withTemplate(t: Template) = copy(templates = templates.upsert(t, Template::id))
    fun withPlace(p: Place) = copy(places = places.upsert(p, Place::id))
    fun withDestination(d: Destination) = copy(destinations = destinations.upsert(d, Destination::id))

    /** A saved destination or the loose one. */
    fun destination(id: Long?) = destinations.find { it.id == id } ?: loose?.takeIf { it.id == id }

    /** The same for where you leave from. */
    fun place(id: Long?) = places.find { it.id == id } ?: looseFrom?.takeIf { it.id == id }

    /** A new list without trips yet, with the current settings. Null without a routine. */
    fun newList(from: Place, dest: Destination, arriveBy: LocalDateTime, by: By, templateId: Long? = null): PlanInput? {
        val t = templates.find { it.id == templateId } ?: template ?: return null
        return PlanInput(
            t.id, t.steps, from.copy(by = by), dest, arriveBy,
            preferDirect = settings.directWithin, by = by, extra = settings.extraMinutes, weight = settings.ownWeight,
        )
    }

    /** The weekly list that [list] belongs to: same destination and time. */
    fun repeatOf(list: PlanInput) = repeats.find { it.dest.id == list.dest.id && LocalTime.parse(it.time) == list.arriveBy.time }

    /** Make [list] come back on [days]; no days = not any more. */
    fun withRepeat(list: PlanInput, days: Set<Int>): AppData {
        val old = repeatOf(list)
        val rest = repeats.filterNot { it.id == old?.id }
        if (days.isEmpty()) return copy(repeats = rest)
        // "Hier" stays "Hier": the GPS says where that is each time.
        val from = if (list.from.here) Place(Place.HERE, list.from.name) else list.from
        val new = Repeat(old?.id ?: Store.newId(), list.dest, from, list.arriveBy.time.toString(), days, list.templateId, list.by, list.travel, list.bike?.electric == true)
        return copy(repeats = (rest + new).sortedBy { it.time })
    }
    fun withoutRepeat(id: Long) = copy(repeats = repeats.filterNot { it.id == id })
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
            p.copy(steps = new.steps, minutes = new.keep(old, p.minutes), skipped = p.skipped intersect ids)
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
        val steps = template?.steps ?: listOf(Step(0, tr.getUp, 20, bell = true))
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
    fun withHome(lat: Double, lon: Double, label: String, by: By): AppData {
        val home = places.find { isHome(it.name) } ?: places.find { it.spot == null } ?: Place(Store.newId(), tr.home)
        return withPlace(home.copy(lat = lat, lon = lon, locationLabel = label, by = by))
    }
    fun withoutPlace(id: Long) = copy(places = places.filterNot { it.id == id })
    fun withoutDestination(id: Long) = copy(destinations = destinations.filterNot { it.id == id })
    fun editLast(change: (PlanInput) -> PlanInput) = copy(last = last?.let(change))

    /**
     * The rest of the trips for [list] came in (more choices for ‹ ›). Your own changes stay, also the trip you picked.
     * Nothing happens when you made another list in the meantime.
     */
    fun withMoreTrips(list: PlanInput, trips: List<Trip>): AppData {
        val now = last?.takeIf { it.trips.take(list.trips.size) == list.trips && it.arriveBy == list.arriveBy && it.dest.id == list.dest.id } ?: return this
        val (picked, kept, held) = listOf(now.pick, now.kept, now.held).map { it?.let(now.trips::getOrNull) }
        val all = (trips + listOfNotNull(picked, kept, held)).distinct()
        return copy(last = now.copy(trips = all, pick = picked?.let(all::indexOf), kept = kept?.let(all::indexOf), held = held?.let(all::indexOf)))
    }

    /**
     * New Instellingen. They count straight away, also for the current list: its trip goes back to the suggestion
     * when the rules changed (no new search needed, the trips are saved).
     */
    fun withSettings(s: Settings): AppData {
        val list = last?.let { p ->
            val new = p.copy(preferDirect = s.directWithin, extra = s.extraMinutes, weight = s.ownWeight)
            if (new == p) p else new.unpicked()
        }
        return copy(settings = s, last = list)
    }

    /** Remember a search pick, newest first, so the next search shows it straight away. */
    fun withRecent(hit: Hit) = copy(recentHits = (listOf(hit) + recentHits.filterNot { it.label == hit.label }).take(8))

    /** Older files, step by step. */
    fun migrated() = withLocations().withBells()

    /** Before v0.10 there was one alarm, for the first step: that one gets the 🔔. */
    private fun withBells(): AppData {
        if (bells) return this
        fun List<Step>.first() = mapIndexed { i, s -> if (i == 0) s.copy(bell = true) else s }
        return copy(bells = true, templates = templates.map { it.copy(steps = it.steps.first()) }, last = last?.let { it.copy(steps = it.steps.first()) })
    }

    /**
     * Files from v0.5–0.6: a place or destination had a station instead of a location. The station becomes
     * the location, so nothing is lost. A saved plan without a destination location can't be redone: dropped.
     */
    private fun withLocations(): AppData {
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
        val seed get() = AppData(
            templates = listOf(
                Template(
                    1, tr.morning,
                    listOf(Step(1, tr.getUp, 20, bell = true), Step(2, tr.getDressed, 25), Step(3, tr.brushTeeth, 10), Step(4, tr.goDown, 5)),
                ),
            ),
            places = listOf(Place(1, tr.home)),
            destinations = listOf(Destination(1, tr.school)),
            bells = true,
        )
    }
}

/** Replace the item with the same id, or append it. */
fun <T> List<T>.upsert(item: T, id: (T) -> Long): List<T> =
    if (any { id(it) == id(item) }) map { if (id(it) == id(item)) item else it } else this + item

/** Move one element, e.g. when dragging a step. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }

/**
 * The alarms that are on. Apart from the rest, so [file] can be where Android can read it before you unlock the phone: when
 * the phone restarts at night, the alarm still rings.
 */
class AlarmStore(private val file: String) {
    private val lock = Lock()
    private val state = MutableStateFlow(runCatching { json.decodeFromString<List<AlarmSet>>(Files.readText(file)) }.getOrDefault(emptyList()))
    val data: StateFlow<List<AlarmSet>> = state.asStateFlow()

    fun update(change: (List<AlarmSet>) -> List<AlarmSet>) = lock.own {
        val next = change(state.value)
        if (next != state.value) {
            state.value = next
            Files.write(file, json.encodeToString(next))
        }
    }
}

/** What happened when the saved file could not be read: the backup was used, or there was none and you start again. */
enum class LoadProblem { RESTORED, LOST }

/**
 * One small JSON file, kept in memory as a StateFlow; every change is written straight away. Each start with a
 * readable file refreshes a backup (.bak). An unreadable file is kept as .kapot, and the backup takes its place.
 */
class Store(private val file: String) {
    private val lock = Lock()
    private val json = Json { ignoreUnknownKeys = true }
    private val backup = "$file.bak"

    /** Set when the file was unreadable at this start; the app tells you once. */
    var problem: LoadProblem? = null
        private set
    private val state = MutableStateFlow(load())
    val data: StateFlow<AppData> = state.asStateFlow()

    fun update(change: (AppData) -> AppData) = lock.own { // the background check writes too
        val next = change(state.value)
        if (next != state.value) {
            state.value = next
            Files.write(file, json.encodeToString(next))
        }
    }

    private fun load(): AppData {
        if (!Files.exists(file)) return AppData.seed
        read(file)?.let { data ->
            val _ = runCatching { Files.write(backup, Files.read(file)) } // no backup (disk full) is no reason not to start
            return data
        }
        val saved = read(backup)
        problem = if (saved != null) LoadProblem.RESTORED else LoadProblem.LOST
        val data = saved ?: AppData.seed
        val _ = runCatching {
            Files.write("$file.kapot", Files.read(file))
            Files.write(file, json.encodeToString(data))
        }
        return data
    }

    private fun read(f: String): AppData? = runCatching { json.decodeFromString<AppData>(Files.readText(f)).migrated() }.getOrNull()

    companion object {
        fun newId() = Random.nextLong()

        /** The id of an address you did not save: follows from where it is, so the same address is the same place. */
        fun looseId(lat: Double, lon: Double) = nameId("${fixed(lat, 5)},${fixed(lon, 5)}")
    }
}
