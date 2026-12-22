package app.optijd.ui

import android.location.Location
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.optijd.data.AppData
import app.optijd.engine.AlarmCheck
import app.optijd.engine.CarSource
import app.optijd.engine.Planner
import app.optijd.engine.TrainSource
import app.optijd.engine.checkAlarm
import app.optijd.engine.compute
import app.optijd.engine.nearestPlace
import app.optijd.engine.outdated
import app.optijd.model.AlarmSet
import app.optijd.model.Destination
import app.optijd.model.Place
import app.optijd.model.Plan
import app.optijd.model.PlanInput
import app.optijd.model.Spot
import app.optijd.model.Template
import app.optijd.model.Trip
import app.optijd.system.ageMinutes
import app.optijd.system.currentLocation
import app.optijd.system.hasLocation
import app.optijd.system.openMaps
import app.optijd.system.setAlarm
import app.optijd.system.showAlarms
import app.optijd.ui.theme.warning
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Top: the last list (+ alarm), ✏ turns it into the routine editor. Below: where / when, and ⟳ to make a new list. ⚙ = settings. */
@Composable
fun PlanScreen(data: AppData, edit: Edit, trains: TrainSource, car: CarSource, planning: CoroutineScope, snack: SnackbarHostState, updateDot: Boolean, onSettings: () -> Unit) {
    val searching = remember { mutableStateOf(false) } // the list is there, more choices for ‹ › are coming
    val scroll = rememberScrollState()
    Screen("optijd", scroll = scroll, actions = {
        IconButton(onSettings) { BadgedBox({ if (updateDot) Badge() }) { Icon(Ic.Settings, "Instellingen") } }
    }) {
        ListBlock(data, edit, snack, searching.value)
        PlanForm(
            data, edit, trains, car, planning, snack, onSearching = { searching.value = it },
            onList = { planning.launch { scroll.animateScrollTo(0, spring(Spring.DampingRatioNoBouncy, 200f)) } }, // up to the new list
        )
    }
}

/** What the list block shows. */
private data class Shown(val editing: Boolean, val input: PlanInput?, val plan: Plan?) {
    /** The same rows = the same look: then only the times roll. Other rows: the whole list fades over. */
    val look: Any get() = if (editing) "edit" else plan?.items?.map { it.stepId ?: it.kind.name } ?: (input != null)
}

/** The list, or (after ✏) the routine editor in the same block. */
@Composable
private fun ListBlock(data: AppData, edit: Edit, snack: SnackbarHostState, searching: Boolean) = Section {
    val input = data.last
    val plan = remember(input) { input?.compute() }
    var editing by rememberSaveable { mutableStateOf(false) }
    BackHandler(editing) { editing = false }
    Row(Modifier.fluid().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        RollText(
            input?.let { "${it.dest.name} · ${it.arriveBy.format(dayFmt)} · ${it.arriveBy.format(hhmm)}" } ?: if (editing) "Sjabloon" else "Nog geen lijstje",
            Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
        )
        AnimatedContent(editing, transitionSpec = { swap() }, contentAlignment = Alignment.CenterEnd, label = "potlood") { on ->
            if (on) FilledTonalButton({ editing = false }, ButtonDefaults.shapes(), contentPadding = PaddingValues(horizontal = 14.dp)) {
                Icon(Ic.Check, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Klaar")
            } else IconButton({ editing = true }) { Icon(Ic.Edit, "Sjabloon aanpassen") }
        }
    }
    // Always takes its 2 dp, so the list does not jump when it comes and goes.
    Box(Modifier.fillMaxWidth().height(2.dp)) {
        Fade(searching) {
            LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp).semantics { contentDescription = "Meer reizen zoeken" })
        }
    }
    AnimatedContent(Shown(editing, input, plan), transitionSpec = { swap() }, contentKey = { it.look }, label = "lijstje") { now ->
        Column {
            when {
                now.editing -> TemplateEditor(data, edit)
                now.input == null -> Text(
                    "Kies hieronder waar en hoe laat je er moet zijn, en tik op Maak lijstje. Met ✏ pas je je sjabloon aan.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> LastPlan(now.input, now.plan, edit, snack, data.settings.moreChoices, data.alarm)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LastPlan(input: PlanInput, plan: Plan?, edit: Edit, snack: SnackbarHostState, more: Boolean, alarm: AlarmSet?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun tweak(change: (PlanInput) -> PlanInput) = edit { it.editLast(change) }
    if (plan == null) {
        Text("Geen reis gevonden waarmee je op tijd bent.", color = MaterialTheme.colorScheme.error)
        return
    }
    // ‹ › step through the sensible choices only (see Planner.choices); null = nothing further that way.
    val (earlier, later) = remember(input, plan, more) {
        val from = plan.tripIndex ?: 0
        fun step(by: Int) = Planner.shift(input.trips, from, by, Planner.deadline(input.dest, input.arriveBy), input.rules, more)
        step(-1) to step(1)
    }
    PlanList(
        plan,
        onMinutes = { id, m -> tweak { it.copy(minutes = it.minutes + (id to m)) } },
        onSkip = { id -> tweak { it.copy(skipped = it.skipped + id) } },
        onEarlier = earlier?.let { i -> { tweak { it.copy(pick = i) } } },
        onLater = later?.let { i -> { tweak { it.copy(pick = i) } } },
        onMaps = {
            val drive = input.trips.firstNotNullOfOrNull { it.car }
            val to = input.dest.spot
            if (drive != null && to != null && !openMaps(context, Spot(drive.lat, drive.lon), to)) scope.launch { snack.showSnackbar("Google Maps openen lukt niet") }
        },
    )

    val skipped = input.steps.filter { it.id in input.skipped }
    if (skipped.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Overgeslagen:", Modifier.align(Alignment.CenterVertically), style = MaterialTheme.typography.bodySmall)
        skipped.forEach { s ->
            AssistChip({ tweak { it.copy(skipped = it.skipped - s.id) } }, { Text(s.name) }, leadingIcon = { Icon(Ic.Add, "Terugzetten", Modifier.size(18.dp)) })
        }
    }

    val old = alarm?.takeIf { it.outdated(input, plan.wakeUp, LocalDateTime.now()) }
    Unfold(old) { AlarmWarning(it.at, plan.wakeUp) }
    Row(Modifier.fluid().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Fade(input.skipped.isNotEmpty() || input.minutes.isNotEmpty() || input.pick != null) {
            TextButton({ tweak { it.copy(skipped = emptySet(), minutes = emptyMap(), pick = null) } }) { Text("Terug naar sjabloon") }
        }
        Spacer(Modifier.weight(1f))
        AlarmButton(plan.wakeUp, "optijd: ${input.dest.name} ${input.arriveBy.format(hhmm)}", old?.at, snack) {
            edit { it.copy(alarm = AlarmSet(plan.wakeUp, input.dest.id, input.arriveBy)) }
        }
    }
    Credits(Modifier.padding(top = 4.dp), input.car)
}

/** You changed the list after setting the alarm: the clock app still has the old time. */
@Composable
private fun AlarmWarning(old: LocalDateTime, new: LocalDateTime) = Row(
    Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val c = MaterialTheme.colorScheme
    Icon(Ic.Alarm, null, Modifier.padding(end = 8.dp).size(18.dp), tint = c.warning)
    Text(
        "Je wekker staat nog op ${old.format(hhmm)}, je lijstje begint nu om ${new.format(hhmm)}. Zet hem opnieuw.",
        style = MaterialTheme.typography.bodyMedium, color = c.warning,
    )
}

/** Sets the alarm in the clock app; [old] = the time of an earlier alarm for this trip, which you have to switch off yourself. */
@Composable
private fun AlarmButton(at: LocalDateTime, message: String, old: LocalDateTime?, snack: SnackbarHostState, onSet: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun say(text: String) = scope.launch { snack.showSnackbar(text) }
    MainButton({
        // Look at the time again: the screen can have been open since yesterday.
        when (checkAlarm(at, LocalDateTime.now())) {
            AlarmCheck.PAST -> say("${at.format(hhmm)} is al geweest")
            AlarmCheck.TOO_EARLY -> say("Nog niet gezet: je klok-app kan maar 24 uur vooruit. Het kan vanaf ${at.minusDays(1).format(dayFmt)} ${at.format(hhmm)}.")
            AlarmCheck.OK -> if (!setAlarm(context, at, message)) say("Geen klok-app gevonden") else {
                onSet()
                if (old == null) say("Wekker gezet op ${at.format(hhmm)}")
                else scope.launch {
                    val answer = snack.showSnackbar(
                        "Wekker gezet op ${at.format(hhmm)}. Die van ${old.format(hhmm)} moet je zelf uitzetten.", "Open klok", duration = SnackbarDuration.Long,
                    )
                    if (answer == SnackbarResult.ActionPerformed && !showAlarms(context)) say("Geen klok-app gevonden")
                }
            }
        }
    }, Ic.Alarm, "Wekker ${at.format(hhmm)}", enabled = at.isAfter(LocalDateTime.now()))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanForm(
    data: AppData, edit: Edit, trains: TrainSource, car: CarSource, planning: CoroutineScope, snack: SnackbarHostState,
    onSearching: (Boolean) -> Unit, onList: () -> Unit,
) {
    val last = data.last
    var destId by rememberSaveable { mutableStateOf(last?.dest?.id) }
    var placeId by rememberSaveable { mutableStateOf(last?.from?.id) }
    var time by rememberSaveable { mutableStateOf(last?.arriveBy?.toLocalTime() ?: LocalTime.of(9, 0)) }
    var date by rememberSaveable { mutableStateOf(defaultDate(time)) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var editDest by remember { mutableStateOf<Destination?>(null) }
    var editPlace by remember { mutableStateOf<Place?>(null) }
    var busy by remember { mutableStateOf(false) }
    var auto by rememberSaveable { mutableStateOf(true) } // GPS suggests "Vanaf" until you choose yourself
    var note by remember { mutableStateOf<String?>(null) }
    var here by remember { mutableStateOf<Location?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    val context = LocalContext.current
    val settings = data.settings

    val herePlace = Place(Place.HERE, "Hier", bike = settings.hereBike)
    val fromChoices = listOf(herePlace) + data.places
    val dest = data.destinations.find { it.id == destId } ?: data.destinations.firstOrNull()
    val template = data.template
    val place = fromChoices.find { it.id == placeId } ?: data.places.firstOrNull() ?: herePlace
    var bike by rememberSaveable(place.id) { mutableStateOf(place.bike) } // this time only; the place keeps its own
    val today = LocalDate.now()

    // Suggest where you leave from: the saved place you are at (within 300 m), otherwise "Hier".
    val locate = rememberLocation { loc ->
        if (loc != null) here = loc
        if (auto && loc != null) {
            if (loc.accuracy > 500) {
                note = "Locatie te onnauwkeurig — kies zelf"
            } else {
                val at = nearestPlace(data.places, loc.latitude, loc.longitude)
                placeId = at?.id ?: Place.HERE
                note = at?.let { "Je bent bij ${it.name}" } ?: "Je bent niet bij een opgeslagen plek"
            }
        }
    }
    LaunchedEffect(Unit) {
        if (!auto) return@LaunchedEffect
        if (hasLocation(context)) {
            locate.start()
        } else if (!settings.askedLocation) {
            edit { it.copy(settings = it.settings.copy(askedLocation = true)) }
            locate.start()
        }
    }

    LaunchedEffect(settings.car) { if (settings.car) car.warm() else trains.warm() }

    /**
     * Gets trips and saves the new list; returns a message for the snackbar when that did not work. The list
     * is there as soon as the best trip is known ([busy] ends); more choices for ‹ › follow.
     */
    suspend fun plan(dest: Destination, template: Template, arriveBy: LocalDateTime): String? {
        val to = dest.spot ?: return "Kies eerst waar ${dest.name} is"
        var from = place
        if (place.here) {
            val loc = here?.takeIf { it.ageMinutes < 5 } ?: currentLocation(context)
            if (loc == null) {
                if (hasLocation(context)) return "Je locatie is niet gevonden — staat locatie aan?"
                locate.start()
                return "Sta locatie toe om vanaf Hier te plannen"
            }
            here = loc
            from = place.copy(lat = loc.latitude, lon = loc.longitude)
        }
        val start = from.spot ?: return "Kies eerst waar ${place.name} is"
        fun list(trips: List<Trip>) = PlanInput(
            template.id, template.steps, from.copy(bike = bike), dest, arriveBy, trips,
            preferDirect = settings.directWithin, bike = bike, extra = settings.extraMinutes, weight = settings.ownWeight,
        )
        fun save(input: PlanInput) {
            edit { it.copy(last = input, recentTimes = (listOf(time.format(hhmm)) + it.recentTimes).distinct().take(4)) }
            onList()
        }
        var shown: PlanInput? = null
        val trips = try {
            val deadline = Planner.deadline(dest, arriveBy)
            if (settings.car) listOfNotNull(car.trip(start, to, deadline))
            else trains.trips(start, to, deadline, bike, settings.rules) { first ->
                val input = list(first)
                if (input.compute() != null) withContext(Dispatchers.Main) {
                    save(input)
                    shown = input
                    busy = false
                    onSearching(true)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return if (shown != null) null else e.message ?: "Reizen ophalen lukt nu niet"
        }
        shown?.let { input ->
            edit { it.withMoreTrips(input, trips) }
            return null
        }
        val input = list(trips)
        return when {
            trips.isEmpty() -> "Geen reis gevonden naar ${dest.name}"
            input.compute() == null -> "Geen reis gevonden waarmee je op tijd bent"
            else -> {
                save(input)
                null
            }
        }
    }

    fun make() {
        if (busy) return
        if (dest == null || template == null) {
            if (dest == null) dialog = "dest"
            return
        }
        // No location yet: open its ✏ window straight away instead of only saying so.
        if (dest.spot == null) {
            editDest = dest
            return
        }
        if (!place.here && place.spot == null) {
            editPlace = place
            return
        }
        val arriveBy = date.atTime(time)
        job?.cancel() // still looking for more choices for the previous list
        job = planning.launch {
            val me = coroutineContext[Job]
            busy = true
            onSearching(false)
            val problem = try {
                plan(dest, template, arriveBy)
            } finally {
                if (job == me) {
                    busy = false
                    onSearching(false)
                }
            }
            problem?.let { snack.showSnackbar(it) }
        }
    }

    // Close together = belongs together; the wide gap starts the next question.
    Section {
        SlideSwitch(
            listOf(false, true), settings.car, { on -> edit { it.copy(settings = it.settings.copy(car = on)) } },
            { if (it) "Auto" else "Trein" }, { if (it) Ic.Car else Ic.Train }, Modifier.fluid(),
        )
        Picker(
            "Waar moet je zijn?", data.destinations, dest, Destination::name, { destId = it.id }, Modifier.padding(top = GAP).fluid(),
            addLabel = "Nieuwe bestemming…", onAdd = { dialog = "dest" },
            onDelete = { d -> edit { it.withoutDestination(d.id) } }, onEdit = { editDest = it },
        )
        Column(Modifier.padding(top = GAP).fluid()) {
            Text("Hoe laat moet je er zijn?", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // Chips are 32 dp high; 40 to tap (not 48) keeps the time and the day together.
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 40.dp) {
                TimeRow((data.recentTimes.map(LocalTime::parse) + time).distinct().sorted(), time, { time = it }) { dialog = "time" }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PickChip(date == today, { date = today }, "Vandaag")
                    PickChip(date == today.plusDays(1), { date = today.plusDays(1) }, "Morgen")
                    val other = date != today && date != today.plusDays(1)
                    PickChip(other, { dialog = "date" }, if (other) date.format(dayFmt) else "Datum", icon = Ic.Calendar)
                }
            }
        }
        Column(Modifier.padding(top = GAP).fluid()) {
            Picker(
                "Vanaf", fromChoices, place, Place::name, { placeId = it.id; auto = false },
                addLabel = "Nieuwe plek…", onAdd = { dialog = "place" },
                onDelete = { p -> edit { it.withoutPlace(p.id) } }, canDelete = { !it.here },
                icon = { if (it.here) Ic.MyLocation else Ic.Place }, onEdit = { editPlace = it },
            )
            FromNote(if (!auto) null else if (locate.busy) "Locatie zoeken…" else note) {
                auto = true
                note = null
                locate.start()
            }
            // The same height for both, so nothing moves under your finger when you switch.
            AnimatedContent(settings.car, Modifier.padding(top = 6.dp), transitionSpec = { swap() }, label = "hoe") { car ->
                Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (car) Text(
                        "Files en werkzaamheden zijn meegerekend.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) else WayChips(bike) { on ->
                        bike = on
                        if (place.here) edit { it.copy(settings = it.settings.copy(hereBike = on)) }
                    }
                }
            }
        }
        MainButton(::make, Ic.Refresh, if (busy) "Zoeken…" else "Maak lijstje", Modifier.padding(top = GAP).fluid().fillMaxWidth().height(48.dp), busy = busy)
    }

    val close = { dialog = null }
    when (dialog) {
        "dest" -> DestinationDialog(null, close) { d -> edit { it.withDestination(d) }; destId = d.id }
        "place" -> PlaceDialog(null, close) { p -> edit { it.withPlace(p) }; placeId = p.id; auto = false }
        "time" -> TimeDialog(time, close) { time = it; close() }
        "date" -> DateDialog(date, close) { date = it; close() }
    }
    editDest?.let { d ->
        DestinationDialog(d, { editDest = null }, onDelete = { edit { it.withoutDestination(d.id) } }) { new -> edit { it.withDestination(new) } }
    }
    editPlace?.let { p ->
        PlaceDialog(p, { editPlace = null }, onDelete = { edit { it.withoutPlace(p.id) } }) { new ->
            edit { it.withPlace(new) }
            if (new.id == place.id) bike = new.bike
        }
    }
}

/** Space between the questions of the form. */
private val GAP = 24.dp

/** The times you use most on one line, the chosen one in view (swipe for more), with "Anders" always at the end. */
@Composable
private fun TimeRow(times: List<LocalTime>, chosen: LocalTime, onChoose: (LocalTime) -> Unit, onOther: () -> Unit) = Row(
    horizontalArrangement = Arrangement.spacedBy(6.dp),
) {
    val scroll = rememberScrollState()
    val middles = remember { mutableMapOf<LocalTime, Float>() }
    LaunchedEffect(chosen, scroll.maxValue) {
        withFrameNanos {} // the new chip has to have a place first
        middles[chosen]?.let { scroll.animateScrollTo((it - scroll.viewportSize / 2).toInt().coerceIn(0, scroll.maxValue)) }
    }
    Row(
        Modifier.weight(1f, fill = false)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                // Fades out at the side where there is more.
                val edge = 20.dp.toPx() / size.width
                val left = if (scroll.canScrollBackward) Color.Transparent else Color.Black
                val right = if (scroll.canScrollForward) Color.Transparent else Color.Black
                drawRect(Brush.horizontalGradient(0f to left, edge to Color.Black, 1 - edge to Color.Black, 1f to right), blendMode = BlendMode.DstIn)
            }
            .horizontalScroll(scroll),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        times.forEach { t ->
            key(t) {
                PickChip(chosen == t, { onChoose(t) }, t.format(hhmm), Modifier.onPlaced { middles[t] = it.positionInParent().x + it.size.width / 2f })
            }
        }
    }
    AssistChip(onOther, { Text("Anders") }, leadingIcon = { Icon(Ic.Clock, null, Modifier.size(18.dp)) })
}

/** Under "Vanaf": what the GPS suggested, or (after choosing yourself) a link back to automatic. */
@Composable
private fun FromNote(text: String?, onAuto: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.then(if (text == null) Modifier.clickable(onClick = onAuto) else Modifier).padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Ic.MyLocation, null, Modifier.padding(end = 6.dp).size(16.dp), tint = c.primary)
        Text(text ?: "Automatisch kiezen", style = MaterialTheme.typography.bodySmall, color = if (text == null) c.primary else c.onSurfaceVariant)
    }
}

/** Today if there is still time to get ready, otherwise tomorrow. */
private fun defaultDate(t: LocalTime): LocalDate =
    if (LocalTime.now().isBefore(t.minusHours(2))) LocalDate.now() else LocalDate.now().plusDays(1)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: LocalTime, onDismiss: () -> Unit, onDone: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hoe laat moet je er zijn?") },
        text = { TimePicker(state) },
        confirmButton = { TextButton({ onDone(LocalTime.of(state.hour, state.minute)) }) { Text("OK") } },
        dismissButton = { TextButton(onDismiss) { Text("Annuleren") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(initial: LocalDate, onDismiss: () -> Unit, onDone: (LocalDate) -> Unit) {
    val day = 86_400_000L
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.toEpochDay() * day)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton({ state.selectedDateMillis?.let { onDone(LocalDate.ofEpochDay(it / day)) } }) { Text("OK") } },
        dismissButton = { TextButton(onDismiss) { Text("Annuleren") } },
    ) { DatePicker(state) }
}
