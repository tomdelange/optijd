package app.optijd.ui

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.optijd.data.AppData
import app.optijd.data.Store
import app.optijd.engine.Appointment
import app.optijd.engine.Maker
import app.optijd.engine.Planner
import app.optijd.engine.compute
import app.optijd.engine.fits
import app.optijd.engine.nearestPlace
import app.optijd.engine.query
import app.optijd.engine.saved
import app.optijd.lang.tr
import app.optijd.model.By
import app.optijd.model.Destination
import app.optijd.model.Hit
import app.optijd.model.Place
import app.optijd.model.Plan
import app.optijd.model.PlanInput
import app.optijd.model.Template
import app.optijd.model.Travel
import app.optijd.model.Trip
import app.optijd.phone.Fix
import app.optijd.phone.LocalPhone
import app.optijd.phone.Permit
import app.optijd.phone.Ringer
import app.optijd.time.between
import app.optijd.time.clock
import app.optijd.time.isBefore
import app.optijd.time.minusHours
import app.optijd.time.now
import app.optijd.time.number
import app.optijd.time.plusDays
import app.optijd.time.short
import app.optijd.time.wholeMinute
import app.optijd.ui.look.Den
import app.optijd.ui.look.LocalStage
import app.optijd.ui.look.LocalStyle
import app.optijd.ui.theme.warning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atTime

/** Top: the last list (+ alarm), ✏ turns it into the routine editor. Below: where / when, and ⟳ to make a new list. ⚙ = settings. */
@Composable
fun PlanScreen(
    data: AppData, edit: Edit, ringer: Ringer, maker: Maker, planning: CoroutineScope, snack: SnackbarHostState,
    updateDot: Boolean, onSettings: () -> Unit,
) {
    val searching = remember { mutableStateOf(false) } // the list is there, more choices for ‹ › are coming
    val scroll = rememberScrollState()
    KeepSpeed(data, edit, maker) { searching.value = it }
    Screen("optijd", scroll = scroll, actions = {
        IconTap(onSettings, plate = true) { BadgedBox({ if (updateDot) Badge() }) { Icon(Ic.Settings, tr.settings) } }
    }) {
        ListBlock(data, edit, ringer, snack, searching.value)
        PlanForm(
            data, edit, maker, planning, snack, onSearching = { searching.value = it },
            onList = { planning.launch { scroll.animateScrollTo(0, spring(Spring.DampingRatioNoBouncy, 200f)) } }, // up to the new list
        )
        Credits(Modifier.fluidBlock().fillMaxWidth(), data.last?.travel ?: data.settings.travel)
    }
}

/** You cycle faster or slower than when this list was made (in the settings): the same ride at the new speed, once you are back here. */
@Composable
private fun KeepSpeed(data: AppData, edit: Edit, maker: Maker, onSearching: (Boolean) -> Unit) {
    val list = data.last ?: return
    val ride = list.bike ?: return
    val bike = data.settings.bike(ride.electric)
    val front = LocalFront.current
    LaunchedEffect(front, list.key, bike) {
        if (!front || bike.speed == ride.speed || list.arriveBy.isBefore(LocalDateTime.now())) return@LaunchedEffect
        onSearching(true)
        try {
            val new = maker.search(list, Travel.BIKE, bike)
            if (new.trips.isNotEmpty()) edit { d -> if (d.last?.trips == list.trips) d.editLast { it.copy(trips = new.trips) } else d }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // no internet: the list stays as it was
        } finally {
            onSearching(false)
        }
    }
}

/** What the list block shows. */
private data class Shown(val editing: Boolean, val input: PlanInput?, val plan: Plan?) {
    /** The same rows = the same look: then only the times roll. Other rows: the whole list fades over. */
    val look: Any get() = if (editing) "edit" else plan?.items?.map { it.stepId ?: it.kind.name } ?: (input != null)
}

/** The list, or (after ✏) the routine editor in the same block. */
@Composable
private fun ListBlock(data: AppData, edit: Edit, ringer: Ringer, snack: SnackbarHostState, searching: Boolean) = Section(crown = true) {
    val input = data.last
    val plan = remember(input) { input?.compute() }
    var editing by rememberSaveable { mutableStateOf(false) }
    Back(editing && LocalFront.current) { editing = false }
    var repeating by remember { mutableStateOf(false) }
    if (repeating && input != null) RepeatDialog(input, data.repeatOf(input)?.days, { repeating = false }) { days -> edit { it.withRepeat(input, days) } }
    Row(Modifier.fluid().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        RollText(
            input?.let { "${it.dest.name} · ${it.arriveBy.day()} · ${it.arriveBy.clock()}" } ?: if (editing) tr.routine else tr.noPlan,
            Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
        )
        Fade(input != null && !editing) {
            IconTap({ repeating = true }) {
                val on = input != null && data.repeatOf(input) != null
                Icon(Ic.Repeat, if (on) tr.comesBack else tr.letComeBack, tint = if (on) MaterialTheme.colorScheme.primary else LocalContentColor.current)
            }
        }
        AnimatedContent(editing, transitionSpec = { swap() }, contentAlignment = Alignment.CenterEnd, label = "potlood") { on ->
            if (on) TonalButton({ editing = false }, padding = PaddingValues(horizontal = 14.dp)) {
                Icon(Ic.Check, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(tr.done)
            } else IconTap({ editing = true }) { Icon(Ic.Edit, tr.editRoutine) }
        }
    }
    // Always takes its 2 dp, so the list does not jump when it comes and goes.
    Box(Modifier.fillMaxWidth().height(2.dp)) {
        Fade(searching) {
            Bar(Modifier.fillMaxWidth().height(2.dp).semantics { contentDescription = tr.searchingMore })
        }
    }
    AnimatedContent(Shown(editing, input, plan), transitionSpec = { swap() }, contentKey = { it.look }, label = "lijstje") { now ->
        Column {
            when {
                now.editing -> TemplateEditor(data, edit)
                now.input == null -> Text(
                    tr.startHint,
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> LastPlan(now.input, now.plan, edit, ringer, snack, data)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LastPlan(input: PlanInput, plan: Plan?, edit: Edit, ringer: Ringer, snack: SnackbarHostState, data: AppData) {
    val more = data.settings.moreChoices
    Unfold(data.told?.takeIf { it.list == input.key }?.text?.ifEmpty { null }) { Notice(Ic.Refresh, it) }
    val phone = LocalPhone.current
    val scope = rememberCoroutineScope()
    fun tweak(change: (PlanInput) -> PlanInput) = edit { it.editLast(change) }
    if (plan == null) {
        Text(tr.noTripInTime, color = MaterialTheme.colorScheme.error)
        return
    }
    // ‹ › step through the sensible choices only (see Planner.choices); null = nothing further that way.
    val (earlier, later) = remember(input, plan, more) {
        val from = plan.tripIndex ?: 0
        fun step(by: Int) = Planner.shift(input.trips, from, by, Planner.deadline(input.dest, input.arriveBy), input.rules, more)
        step(-1) to step(1)
    }
    val now = plan.tripIndex?.let(input.trips::getOrNull)
    val (earlierBus, laterBus) = remember(input, plan) {
        fun bus(by: Int) = plan.tripIndex?.takeIf { input.by == By.BUS }?.let { Planner.otherBus(input.trips, it, by, input.held ?: it) }
        bus(-1) to bus(1)
    }
    fun take(bus: Trip) = tweak { if (now == null) it else it.withBus(now, bus) }
    val noBus = input.by == By.BUS && input.travel == Travel.TRAIN && now?.busFirst == false
    Unfold(tr.noBus.takeIf { noBus }) { Notice(Ic.Bus, it) }
    PlanList(
        plan,
        onMinutes = { id, m -> tweak { it.copy(minutes = it.minutes + (id to m)) } },
        onSkip = { id -> tweak { it.copy(skipped = it.skipped + id) } },
        onEarlier = earlier?.let { i -> { tweak { it.copy(pick = i, held = null) } } },
        onLater = later?.let { i -> { tweak { it.copy(pick = i, held = null) } } },
        onEarlierBus = earlierBus?.let { { take(it) } },
        onLaterBus = laterBus?.let { { take(it) } },
        onMaps = {
            val from = now?.route
            val to = input.dest.spot
            if (from != null && to != null && !phone.openMaps(from, to, now.bike != null)) scope.launch { snack.showSnackbar(tr.mapsFailed) }
        },
    )

    val skipped = input.steps.filter { it.id in input.skipped }
    if (skipped.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(tr.skipped, Modifier.align(Alignment.CenterVertically), style = MaterialTheme.typography.bodySmall)
        skipped.forEach { s ->
            ActionChip({ tweak { it.copy(skipped = it.skipped - s.id) } }, s.name, Ic.Add, about = tr.putBack)
        }
    }

    Fade(input.skipped.isNotEmpty() || input.minutes.isNotEmpty() || input.pick != null) {
        QuietButton({ tweak { it.unpicked().copy(skipped = emptySet(), minutes = emptyMap()) } }) { Text(tr.backToRoutine) }
    }
    AlarmBlock(input, plan, ringer, snack, data.settings.chime.on)
}

/** Something you have to know about the list, in yellow. */
@Composable
internal fun Notice(icon: ImageVector, text: String) = Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    val c = MaterialTheme.colorScheme
    Icon(icon, null, Modifier.padding(end = 8.dp).size(18.dp), tint = c.warning)
    Text(text, style = MaterialTheme.typography.bodyMedium, color = c.warning)
}

/** On which days this list comes back; optijd then has it ready the evening before. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepeatDialog(input: PlanInput, old: Set<Int>?, onDismiss: () -> Unit, onSave: (Set<Int>) -> Unit) {
    var days by remember { mutableStateOf(old ?: setOf(input.arriveBy.dayOfWeek.number)) }
    Popup(
        onDismissRequest = onDismiss,
        title = { Text(tr.everyWeek) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr.weekly(input.dest.name, input.arriveBy.clock(), input.from.name))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WEEK.forEachIndexed { i, day -> PickChip(i + 1 in days, { days = if (i + 1 in days) days - (i + 1) else days + (i + 1) }, day) }
                }
                Text(
                    tr.weeklyInfo,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { QuietButton({ onSave(days); onDismiss() }, enabled = days.isNotEmpty()) { Text(tr.save) } },
        dismissButton = {
            Row {
                if (old != null) QuietButton({ onSave(emptySet()); onDismiss() }) { Text(tr.stopWeekly, color = MaterialTheme.colorScheme.error) }
                QuietButton(onDismiss) { Text(tr.cancel) }
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanForm(
    data: AppData, edit: Edit, maker: Maker, planning: CoroutineScope, snack: SnackbarHostState,
    onSearching: (Boolean) -> Unit, onList: () -> Unit,
) {
    val last = data.last
    var destId by rememberSaveable { mutableStateOf(last?.dest?.id) }
    var placeId by rememberSaveable { mutableStateOf(last?.from?.id) }
    var time by rememberSaveable(stateSaver = TimeSaver) { mutableStateOf(last?.arriveBy?.time ?: LocalTime(9, 0)) }
    var date by rememberSaveable(stateSaver = DateSaver) { mutableStateOf(defaultDate(time)) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var editDest by remember { mutableStateOf<Destination?>(null) }
    var editPlace by remember { mutableStateOf<Place?>(null) }
    var busy by remember { mutableStateOf(false) }
    var auto by rememberSaveable { mutableStateOf(true) } // GPS suggests tr.from until you choose yourself
    var note by remember { mutableStateOf<String?>(null) }
    var here by remember { mutableStateOf<Fix?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    val phone = LocalPhone.current
    val stage = LocalStage.current
    DisposableEffect(busy) {
        stage.busy = busy
        onDispose { stage.busy = false }
    }
    val settings = data.settings

    val herePlace = Place(Place.HERE, tr.here, by = settings.hereBy)
    val fromChoices = listOf(herePlace) + data.places
    val dest = data.destination(destId) ?: data.destinations.firstOrNull() ?: data.loose
    val template = data.template
    val place = fromChoices.find { it.id == placeId } ?: data.place(placeId) ?: data.places.firstOrNull() ?: herePlace
    var way by rememberSaveable(place.id) { mutableStateOf(place.by) } // this time only; the place keeps its own
    val today = LocalDate.now()

    // Suggest where you leave from: the saved place you are at (within 300 m), otherwise "Hier".
    val locate = rememberLocation { loc ->
        if (loc != null) here = loc
        if (auto && loc != null) {
            if (loc.accuracy > 500) {
                note = tr.inaccurate
            } else {
                val at = nearestPlace(data.places, loc.lat, loc.lon)
                placeId = at?.id ?: Place.HERE
                note = at?.let { tr.youAreAt(it.name) } ?: tr.notAtPlace
            }
        }
    }
    LaunchedEffect(Unit) {
        if (!auto) return@LaunchedEffect
        if (phone.may(Permit.LOCATION)) {
            locate.start()
        } else if (!settings.askedLocation) {
            edit { it.copy(settings = it.settings.copy(askedLocation = true)) }
            locate.start()
        }
    }

    LaunchedEffect(settings.travel) { maker.warm(settings.travel) }

    // With your first list by public transport: may optijd tell when that train is late? Android asks only once.
    val askPermission = rememberAsk(Permit.NOTIFY) {}
    fun askNotify(list: PlanInput) {
        if (list.travel != Travel.TRAIN || settings.askedNotify || !settings.notify || phone.may(Permit.NOTIFY)) return
        edit { it.copy(settings = it.settings.copy(askedNotify = true)) }
        askPermission()
    }

    /** Go to an address without saving it. */
    fun goLoose(hit: Hit, name: String = shortName(hit.label)) {
        val d = Destination(Store.looseId(hit.lat, hit.lon), name, hit.lat, hit.lon, hit.label)
        edit { it.copy(loose = d) }
        destId = d.id
    }
    val search = LocalSearch.current
    var asking by remember { mutableStateOf<Appointment?>(null) } // an appointment optijd can't place: you search

    /** An appointment from your calendar: fills in when, and where if that is clear. */
    fun take(a: Appointment) {
        time = a.at.time.wholeMinute()
        date = a.at.date
        a.saved(data.destinations)?.let { destId = it.id; return }
        planning.launch {
            val q = a.query()
            val hit = try {
                if (q.isEmpty()) null else withTimeoutOrNull(3_000) { search.source.places(q).firstOrNull(a::fits) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (hit != null) goLoose(hit, a.title) else asking = a
        }
    }

    /**
     * Gets trips and saves the new list; returns a message for the snackbar when that did not work. The list
     * is there as soon as the best trip is known ([busy] ends); more choices for ‹ › follow.
     */
    suspend fun plan(dest: Destination, template: Template, arriveBy: LocalDateTime): String? {
        val to = dest.spot ?: return tr.chooseWhere(dest.name)
        var from = place
        if (place.here) {
            val loc = here?.takeIf { it.ageMinutes < 5 } ?: phone.here()
            if (loc == null) {
                if (phone.may(Permit.LOCATION)) return tr.noLocation
                locate.start()
                return tr.allowLocation
            }
            here = loc
            from = place.copy(lat = loc.lat, lon = loc.lon)
        }
        val start = from.spot ?: return tr.chooseWhere(place.name)
        val blank = data.newList(from, dest, arriveBy, way, template.id) ?: return null
        fun save(input: PlanInput) {
            stage.arrive()
            edit { it.copy(last = input, recentTimes = (listOf(time.clock()) + it.recentTimes).distinct().take(4)) }
            onList()
            askNotify(input)
        }
        var shown: PlanInput? = null
        val list = try {
            maker.search(blank, settings.travel, settings.bike()) { first ->
                if (first.compute() != null) withContext(Dispatchers.Main) {
                    save(first)
                    shown = first
                    busy = false
                    onSearching(true)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return if (shown != null) null else e.message ?: tr.tripsFailed
        }
        shown?.let { input ->
            edit { it.withMoreTrips(input, list.trips) }
            return null
        }
        return when {
            list.trips.isEmpty() -> tr.noTripTo(dest.name)
            list.compute() == null -> tr.noTripInTime.removeSuffix(".")
            else -> {
                save(list)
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
            Travel.entries, settings.travel, { how -> edit { it.copy(settings = it.settings.copy(travel = how)) } },
            { when (it) { Travel.TRAIN -> tr.train; Travel.CAR -> tr.car; Travel.BIKE -> tr.bike } },
            { when (it) { Travel.TRAIN -> Ic.Train; Travel.CAR -> Ic.Car; Travel.BIKE -> Ic.Bike } }, Modifier.fluid(),
        )
        AgendaRow(settings.agenda, { on -> edit { it.copy(settings = it.settings.copy(agenda = on)) } }, ::take)
        Column(Modifier.padding(top = GAP).fluid()) {
            Picker(
                tr.whereTo, data.destinations, dest, { looseLabel(data.destinations.any { d -> d.id == it.id }, it.name, it.locationLabel) }, { destId = it.id },
                addLabel = tr.newDestinationMenu, onAdd = { dialog = "dest" },
                onDelete = { d -> edit { it.withoutDestination(d.id) } }, onEdit = { editDest = it }, onSearch = { dialog = "find" },
            )
            Unfold(dest?.takeIf { d -> data.destinations.none { it.id == d.id } }) { d -> SaveRow { editDest = d } }
        }
        Column(Modifier.padding(top = GAP).fluid()) {
            Text(tr.whenThere, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // Chips are 32 dp high; 40 to tap (not 48) keeps the time and the day together.
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 40.dp) {
                TimeRow((data.recentTimes.map(LocalTime::parse) + time).distinct().sorted(), time, { time = it }) { dialog = "time" }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PickChip(date == today, { date = today }, tr.today)
                    PickChip(date == today.plusDays(1), { date = today.plusDays(1) }, tr.tomorrow)
                    val other = date != today && date != today.plusDays(1)
                    PickChip(other, { dialog = "date" }, if (other) date.day() else tr.date, icon = Ic.Calendar)
                }
            }
        }
        Column(Modifier.padding(top = GAP + space(Den.FROM)).fluid().guest(Den.FROM, free(Den.FROM))) {
            Picker(
                tr.from, fromChoices, place, { looseLabel(it.here || data.places.any { p -> p.id == it.id }, it.name, it.locationLabel) }, { placeId = it.id; auto = false },
                addLabel = tr.newPlaceMenu, onAdd = { dialog = "place" },
                onDelete = { p -> edit { it.withoutPlace(p.id) } }, canDelete = { !it.here },
                icon = { if (it.here) Ic.MyLocation else Ic.Place }, onEdit = { editPlace = it },
                onSearch = { dialog = "findFrom" },
            )
            Unfold(place.takeIf { p -> !p.here && data.places.none { it.id == p.id } }) { p -> SaveRow { editPlace = p } }
            FromNote(if (!auto) null else if (locate.busy) tr.locating else note) {
                auto = true
                note = null
                locate.start()
            }
            // The same height for all three, so nothing moves under your finger when you switch.
            AnimatedContent(settings.travel, Modifier.padding(top = 6.dp), transitionSpec = { swap() }, label = "hoe") { travel ->
                Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                    when (travel) {
                        Travel.TRAIN -> WayChips(way) { on ->
                            way = on
                            if (place.here) edit { it.copy(settings = it.settings.copy(hereBy = on)) }
                        }
                        Travel.CAR -> Text(
                            tr.jamsIncluded,
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Travel.BIKE -> BikeChips(settings.electric) { on -> edit { it.copy(settings = it.settings.copy(electric = on)) } }
                    }
                }
            }
        }
        MainButton(::make, Ic.Refresh, if (busy) tr.searching else tr.makePlan, Modifier.padding(top = GAP + space(Den.BUTTON)).fluid().fillMaxWidth().guest(Den.BUTTON, free(Den.BUTTON)), busy = busy)
    }

    val close = { dialog = null }
    asking?.let { a -> SearchDialog(tr.whereIs(a.title), { asking = null }, a.query()) { goLoose(it, a.title) } }
    when (dialog) {
        "find" -> SearchDialog(tr.addressOrPlace, close) { goLoose(it) }
        "findFrom" -> SearchDialog(tr.addressOrPlace, close) { hit ->
            val p = Place(Store.looseId(hit.lat, hit.lon), shortName(hit.label), hit.lat, hit.lon, hit.label, way)
            edit { it.copy(looseFrom = p) }
            placeId = p.id
            auto = false
        }
        "dest" -> DestinationDialog(null, close) { d -> edit { it.withDestination(d) }; destId = d.id }
        "place" -> PlaceDialog(null, close) { p -> edit { it.withPlace(p) }; placeId = p.id; auto = false }
        "time" -> TimeDialog(time, close) { time = it; close() }
        "date" -> DateDialog(date, close) { date = it; close() }
    }
    editDest?.let { d ->
        DestinationDialog(d, { editDest = null }, onDelete = { edit { it.withoutDestination(d.id) } }.takeIf { data.destinations.any { it.id == d.id } }) { new ->
            edit { it.withDestination(new) }
            destId = new.id
        }
    }
    editPlace?.let { p ->
        PlaceDialog(p, { editPlace = null }, onDelete = { edit { it.withoutPlace(p.id) } }.takeIf { data.places.any { it.id == p.id } }) { new ->
            edit { it.withPlace(new) }
            if (new.id == place.id) way = new.by
        }
    }
}

/** "ma", "di", ... */
internal val WEEK get() = DayOfWeek.entries.map { it.short(tr.tag) }

/** Space between the questions of the form. */
private val GAP = 24.dp

/** That space, of what is under it. */
@Composable
private fun free(den: Den): DrawScope.() -> Rect {
    val high = GAP + space(den) - 4.dp
    return { Rect(14.dp.toPx(), -high.toPx(), size.width - 14.dp.toPx(), 2.dp.toPx()) }
}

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
                PickChip(chosen == t, { onChoose(t) }, t.clock(), Modifier.onPlaced { middles[t] = it.positionInParent().x + it.size.width / 2f })
            }
        }
    }
    ActionChip(onOther, tr.other, Ic.Clock)
}

/** How a place shows in its field: an address you did not save in full, with what it is for if that is known. */
private fun looseLabel(saved: Boolean, name: String, address: String) =
    if (saved || address.isEmpty()) name else if (name == shortName(address)) address else "$name · $address"

/** Under an address you did not save: you can go there just like that, or keep it. */
@Composable
private fun SaveRow(onSave: () -> Unit) = Row(Modifier.fillMaxWidth().padding(top = 4.dp).height(32.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(tr.onlyOnce, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    QuietButton(onSave) { Text(tr.keep) }
}

/**
 * The first appointments from your calendar; a tap fills in the form. [on] null = not asked yet: then one line that offers it.
 * Reads the calendar again each time you come back to the app.
 */
@Composable
private fun AgendaRow(on: Boolean?, onChoice: (Boolean) -> Unit, onTake: (Appointment) -> Unit) {
    val phone = LocalPhone.current
    var list by remember { mutableStateOf(emptyList<Appointment>()) }
    var looks by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        looks++
        onPauseOrDispose {}
    }
    LaunchedEffect(on, looks) { list = if (on == true) phone.appointments() else emptyList() }
    val ask = rememberAsk(Permit.AGENDA) { onChoice(it) }
    Unfold(Unit.takeIf { on == null }) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            ActionChip({ if (phone.may(Permit.AGENDA)) onChoice(true) else ask() }, tr.showAgenda, Ic.Calendar)
            Spacer(Modifier.weight(1f))
            IconTap({ onChoice(false) }) { Icon(Ic.Close, tr.dontUse, Modifier.size(18.dp)) }
        }
    }
    Unfold(list.ifEmpty { null }) { items ->
        Column(Modifier.padding(top = GAP)) {
            Text(tr.fromAgenda, Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                items.forEach { a ->
                    Field({ onTake(a) }) {
                        Column(Modifier.widthIn(max = 180.dp).padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(a.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${a.at.day()} · ${a.at.clock()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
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
        Text(text ?: tr.autoChoose, style = MaterialTheme.typography.bodySmall, color = if (text == null) c.primary else c.onSurfaceVariant)
    }
}

private val TimeSaver = Saver<LocalTime, String>({ it.toString() }, LocalTime::parse)
private val DateSaver = Saver<LocalDate, String>({ it.toString() }, { LocalDate.parse(it) })

/** Today if there is still time to get ready, otherwise tomorrow. */
private fun defaultDate(t: LocalTime): LocalDate =
    if (LocalTime.now().isBefore(t.minusHours(2))) LocalDate.now() else LocalDate.now().plusDays(1)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: LocalTime, onDismiss: () -> Unit, onDone: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    Popup(
        onDismissRequest = onDismiss,
        title = { Text(tr.whenThere) },
        text = { TimePicker(state) },
        confirmButton = { QuietButton({ onDone(LocalTime(state.hour, state.minute)) }) { Text("OK") } },
        dismissButton = { QuietButton(onDismiss) { Text(tr.cancel) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(initial: LocalDate, onDismiss: () -> Unit, onDone: (LocalDate) -> Unit) {
    val day = 86_400_000L
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.toEpochDays() * day)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = { QuietButton({ state.selectedDateMillis?.let { onDone(LocalDate.fromEpochDays(it / day)) } }) { Text("OK") } },
        modifier = LocalStyle.current?.run { frame(shapes.extraLarge) } ?: Modifier,
        dismissButton = { QuietButton(onDismiss) { Text(tr.cancel) } },
    ) { DatePicker(state) }
}
