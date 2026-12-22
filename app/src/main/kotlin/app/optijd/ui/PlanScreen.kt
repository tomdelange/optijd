package app.optijd.ui

import android.location.Location
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.optijd.data.AppData
import app.optijd.engine.Planner
import app.optijd.engine.nearestPlace
import app.optijd.engine.TrainSource
import app.optijd.engine.compute
import app.optijd.model.Destination
import app.optijd.model.Place
import app.optijd.model.PlanInput
import app.optijd.model.Template
import app.optijd.system.ageMinutes
import app.optijd.system.currentLocation
import app.optijd.system.hasLocation
import app.optijd.system.setAlarm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Top: the last list (+ alarm), ✏ turns it into the routine editor. Below: where / when, and ⟳ to make a new list. ⚙ = settings. */
@Composable
fun PlanScreen(data: AppData, edit: Edit, trains: TrainSource, snack: SnackbarHostState, updateDot: Boolean, onSettings: () -> Unit) =
    Screen("optijd", actions = {
        IconButton(onSettings) { BadgedBox({ if (updateDot) Badge() }) { Icon(Ic.Settings, "Instellingen") } }
    }) {
        ListBlock(data, edit, snack)
        PlanForm(data, edit, trains, snack)
    }

/** The list, or (after ✏) the routine editor in the same block. */
@Composable
private fun ListBlock(data: AppData, edit: Edit, snack: SnackbarHostState) = Section {
    val input = data.last
    var editing by rememberSaveable { mutableStateOf(false) }
    BackHandler(editing) { editing = false }
    Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            input?.let { "${it.dest.name} · ${it.arriveBy.format(dayFmt)} · ${it.arriveBy.format(hhmm)}" } ?: if (editing) "Sjabloon" else "Nog geen lijstje",
            Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
        )
        if (editing) FilledTonalButton({ editing = false }, contentPadding = PaddingValues(horizontal = 14.dp)) {
            Icon(Ic.Check, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Klaar")
        } else IconButton({ editing = true }) { Icon(Ic.Edit, "Sjabloon aanpassen") }
    }
    when {
        editing -> TemplateEditor(data, edit)
        input == null -> Text(
            "Kies hieronder waar en hoe laat je er moet zijn, en tik op Maak. Met ✏ pas je je sjabloon aan.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> LastPlan(input, edit, snack, data.settings.moreChoices)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LastPlan(input: PlanInput, edit: Edit, snack: SnackbarHostState, more: Boolean) {
    val plan = remember(input) { input.compute() }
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
    )

    val skipped = input.steps.filter { it.id in input.skipped }
    if (skipped.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Overgeslagen:", Modifier.align(Alignment.CenterVertically), style = MaterialTheme.typography.bodySmall)
        skipped.forEach { s ->
            AssistChip({ tweak { it.copy(skipped = it.skipped - s.id) } }, { Text(s.name) }, leadingIcon = { Icon(Ic.Add, "Terugzetten", Modifier.size(18.dp)) })
        }
    }

    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (input.skipped.isNotEmpty() || input.minutes.isNotEmpty() || input.pick != null) {
            TextButton({ tweak { it.copy(skipped = emptySet(), minutes = emptyMap(), pick = null) } }) { Text("Terug naar sjabloon") }
        }
        Spacer(Modifier.weight(1f))
        AlarmButton(plan.wakeUp, "optijd: ${input.dest.name} ${input.arriveBy.format(hhmm)}", snack)
    }
    Credits(Modifier.padding(top = 4.dp))
}

@Composable
private fun AlarmButton(at: LocalDateTime, message: String, snack: SnackbarHostState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val now = LocalDateTime.now()
    Button({
        val text = when {
            !setAlarm(context, at, message) -> "Geen klok-app gevonden"
            at.isAfter(now.plusDays(1)) -> "Let op: je klok zet de wekker op de eerstvolgende ${at.format(hhmm)}, niet op ${at.format(dayFmt)}"
            else -> "Wekker gezet op ${at.format(hhmm)}"
        }
        scope.launch { snack.showSnackbar(text) }
    }, enabled = at.isAfter(now)) {
        Icon(Ic.Alarm, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Wekker ${at.format(hhmm)}")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanForm(data: AppData, edit: Edit, trains: TrainSource, snack: SnackbarHostState) {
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
    val scope = rememberCoroutineScope()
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

    /** Gets trips and saves the new list; returns a message for the snackbar when that did not work. */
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
        val trips = try {
            trains.trips(start, to, Planner.deadline(dest, arriveBy), bike, settings.rules)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return e.message ?: "Reizen ophalen lukt nu niet"
        }
        val input = PlanInput(
            template.id, template.steps, from.copy(bike = bike), dest, arriveBy, trips,
            preferDirect = settings.directWithin, bike = bike, extra = settings.extraMinutes, weight = settings.ownWeight,
        )
        return when {
            trips.isEmpty() -> "Geen reis gevonden naar ${dest.name}"
            input.compute() == null -> "Geen reis gevonden waarmee je op tijd bent"
            else -> {
                edit { it.copy(last = input, recentTimes = (listOf(time.format(hhmm)) + it.recentTimes).distinct().take(4)) }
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
        scope.launch {
            busy = true
            val problem = try {
                plan(dest, template, arriveBy)
            } finally {
                busy = false
            }
            problem?.let { snack.showSnackbar(it) }
        }
    }

    Section {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Picker(
                    "Waar moet je zijn?", data.destinations, dest, Destination::name, { destId = it.id },
                    addLabel = "Nieuwe bestemming…", onAdd = { dialog = "dest" },
                    onDelete = { d -> edit { it.withoutDestination(d.id) } }, onEdit = { editDest = it },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (data.recentTimes.map(LocalTime::parse) + time).distinct().sorted().forEach { t ->
                        FilterChip(time == t, { time = t }, { Text(t.format(hhmm)) })
                    }
                    AssistChip({ dialog = "time" }, { Text("Anders…") }, leadingIcon = { Icon(Ic.Clock, null, Modifier.size(18.dp)) })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(date == today, { date = today }, { Text("Vandaag") })
                    FilterChip(date == today.plusDays(1), { date = today.plusDays(1) }, { Text("Morgen") })
                    val other = date != today && date != today.plusDays(1)
                    FilterChip(
                        other, { dialog = "date" }, { Text(if (other) date.format(dayFmt) else "Datum") },
                        leadingIcon = { Icon(Ic.Calendar, null, Modifier.size(18.dp)) },
                    )
                }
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
                WayChips(bike) { on ->
                    bike = on
                    if (place.here) edit { it.copy(settings = it.settings.copy(hereBike = on)) }
                }
            }
            Spacer(Modifier.width(12.dp))
            Button(::make, Modifier.size(width = 64.dp, height = 120.dp), shape = MaterialTheme.shapes.large, contentPadding = PaddingValues(0.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (busy) CircularProgressIndicator(Modifier.size(28.dp), MaterialTheme.colorScheme.onPrimary, strokeWidth = 3.dp)
                    else Icon(Ic.Refresh, null, Modifier.size(28.dp))
                    Text("Maak", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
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

/** Under "Vanaf": what the GPS suggested, or (after choosing yourself) a link back to automatic. */
@Composable
private fun FromNote(text: String?, onAuto: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.then(if (text == null) Modifier.clickable(onClick = onAuto) else Modifier).padding(vertical = 2.dp),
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
