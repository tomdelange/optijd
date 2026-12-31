package app.optijd.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.optijd.lang.tr
import app.optijd.model.Arrival
import app.optijd.model.Kind
import app.optijd.model.Plan
import app.optijd.model.PlanItem
import app.optijd.model.Trip
import app.optijd.time.between
import app.optijd.time.clock
import app.optijd.time.minutesBetween
import app.optijd.time.now
import app.optijd.time.plusMinutes
import app.optijd.time.words
import app.optijd.ui.look.Den
import app.optijd.ui.look.LocalStage
import app.optijd.ui.look.LocalStyle
import app.optijd.ui.theme.warning
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

/** "za 26 dec" */
internal fun LocalDate.day() = words(tr.dayPattern, tr.tag)
internal fun LocalDateTime.day() = date.day()

/**
 * The computed list, paper style: start time · step · duration. The time at the destination is blue, yellow when
 * tight and red when late. Tap a step to change its minutes or skip it (this plan only); ‹ › picks an earlier or
 * later trip (greyed out at the end), or another bus to the train; ⌄ shows its rides. A 🔔 = an alarm; extra ones are on a small line under their step.
 */
@Composable
fun PlanList(
    plan: Plan,
    onMinutes: (stepId: Long, minutes: Int) -> Unit = { _, _ -> },
    onSkip: (stepId: Long) -> Unit = {},
    onEarlier: (() -> Unit)? = null,
    onLater: (() -> Unit)? = null,
    onEarlierBus: (() -> Unit)? = null,
    onLaterBus: (() -> Unit)? = null,
    onMaps: () -> Unit = {},
) {
    val bus = plan.items.indexOfFirst { it.kind == Kind.BUS } // of more than one, the first: that is when you leave
    val widest = if (bus < 0) null else plan.items.filter { it.kind == Kind.BUS || it.kind == Kind.TRAIN }.mapNotNull { it.minutes }.maxOrNull()
    val c = MaterialTheme.colorScheme
    val s = LocalStyle.current
    val timeWidth = timeWidth()
    val narrow = narrow()
    val arrow = if (narrow) 28.dp else 36.dp
    var open by remember { mutableStateOf<Long?>(null) }
    val second = if (s == null || underway(plan)) null else secondGuest(plan.items) // on your way: that is where you are now, in ListTop
    Column {
        s?.ListTop(plan, LocalStage.current)
        plan.items.forEachIndexed { i, item ->
            val accent = i == 0 || item.kind == Kind.ARRIVE
            val id = item.stepId
            val (before, after) = if (item.kind == Kind.TRAIN) onEarlier to onLater else if (i == bus) onEarlierBus to onLaterBus else null to null
            val arrows = before != null || after != null
            key(id ?: "${item.kind} $i") {
                Column(Modifier.fluid().arrive(i)) {
                    Row(
                        Modifier.fillMaxWidth()
                            .then(if (id != null) Modifier.clickable { open = if (open == id) null else id } else Modifier)
                            .padding(vertical = if (arrows) 0.dp else 10.dp)
                            .padding(top = if (item.kind == Kind.ARRIVE) space(Den.GOAL) else 0.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val (target, state) = when {
                            item.kind != Kind.ARRIVE -> (if (accent) c.primary else c.onSurface) to null
                            plan.arrival == Arrival.LATE -> c.error to tr.tooLate
                            plan.arrival == Arrival.TIGHT -> c.warning to tr.tight
                            else -> c.primary to tr.inTime
                        }
                        val color by animateColorAsState(target, label = "aankomst")
                        // Too late: the time you wanted struck through, with the time you will really be there under it.
                        val expected = plan.expected?.takeIf { item.kind == Kind.ARRIVE }
                        val marked = item.kind == Kind.ARRIVE && plan.arrival != Arrival.ON_TIME
                        Column(
                            Modifier.width(timeWidth).then(if (state != null) Modifier.semantics { stateDescription = state } else Modifier)
                                .then(if (s != null && marked) Modifier.drawBehind { s.run { mark(plan.arrival == Arrival.LATE) } } else Modifier),
                        ) {
                            Unfold(item.time.takeIf { expected != null }) {
                                Text(it.clock(), style = MaterialTheme.typography.bodyMedium, color = color, textDecoration = TextDecoration.LineThrough)
                            }
                            RollText(
                                (expected ?: item.time).clock(), style = MaterialTheme.typography.titleMedium, color = color,
                                fontWeight = if (accent) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                        if (item.kind == Kind.TRAIN || item.kind == Kind.BUS) {
                            Icon(modeIcon(item.mode), null, Modifier.padding(end = 4.dp).size(18.dp), tint = c.primary)
                            // The arrow apart: it can come from another font, with another height. (Not by baseline: that is lost after rolling.)
                            Text(item.label, style = MaterialTheme.typography.titleMedium)
                            Text(" → ", style = MaterialTheme.typography.titleMedium)
                            RollText(item.until!!.clock(), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.weight(1f).height(20.dp).leader { 0f.takeIf { !arrows } })
                            if (arrows) {
                                val of = if (i == bus) "${item.label}: " else ""
                                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides if (narrow) arrow else LocalMinimumInteractiveComponentSize.current) {
                                    IconTap({ before?.invoke() }, Modifier.size(arrow, 36.dp), enabled = before != null) { Icon(Ic.Left, of + tr.earlierTrip) }
                                    IconTap({ after?.invoke() }, Modifier.size(arrow, 36.dp), enabled = after != null) { Icon(Ic.Right, of + tr.laterTrip) }
                                }
                            }
                        } else {
                            var end by remember { mutableFloatStateOf(0f) } // where the name (or its bell) stops
                            val den = if (item.kind == Kind.ARRIVE) Den.GOAL else Den.TRAIL.takeIf { second == i to it }
                            val high = 10.dp + if (den == Den.GOAL) space(Den.GOAL) else 0.dp // of the row, above and below the name
                            Row(
                                Modifier.weight(1f).leader { end.takeIf { item.minutes != null } }.then(
                                    if (den == null) Modifier
                                    else Modifier.guest(den) { Rect(end + 18.dp.toPx(), 2.dp.toPx() - high.toPx(), size.width - 8.dp.toPx(), size.height + 8.dp.toPx()) },
                                ).padding(end = 6.dp), // a long name never touches its minutes
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val ends = Modifier.onPlaced { end = it.positionInParent().x + it.size.width }
                                Text(item.label, Modifier.weight(1f, fill = false).then(if (item.bell) Modifier else ends), style = MaterialTheme.typography.titleMedium)
                                if (item.bell) Icon(Ic.Bell, tr.alarm, ends.padding(start = 6.dp).size(16.dp), tint = c.primary)
                            }
                        }
                        item.minutes?.let {
                            val style = MaterialTheme.typography.bodyMedium
                            Box(contentAlignment = Alignment.CenterEnd) {
                                // As wide as the longest of the two, so the arrows of the bus and the train are right under each other.
                                if (arrows && widest != null) RollText("$widest min", Modifier.alpha(0f).clearAndSetSemantics {}, style = style)
                                RollText("$it min", style = style, color = c.onSurfaceVariant)
                            }
                        }
                    }
                    val extra = item.extraBells
                    if (extra.isNotEmpty()) Column(
                        Modifier.fillMaxWidth().then(
                            if (second != i to Den.ALARMS) Modifier else Modifier.guest(Den.ALARMS) { Rect((timeWidth + 32.dp).toPx(), 0f, size.width, size.height - 2.dp.toPx()) },
                        ),
                    ) {
                        extra.forEach { m ->
                            Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                RollText(
                                    item.time.plusMinutes(m.toLong()).clock(), Modifier.width(timeWidth), style = MaterialTheme.typography.bodyMedium, color = c.primary,
                                )
                                Icon(Ic.Bell, tr.extraAlarm, Modifier.size(16.dp), tint = c.primary)
                            }
                        }
                    }
                    item.trip?.takeIf { it.rides.isNotEmpty() }?.let { TripInfo(it) }
                    item.trip?.let { RouteLine(it, onMaps) }
                    Unfold(id?.takeIf { open == it }) {
                        Row(Modifier.fillMaxWidth().padding(start = timeWidth - 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            MinuteStepper(item.minutes ?: 0, { m -> onMinutes(it, m) }, title = item.label)
                            Spacer(Modifier.weight(1f))
                            QuietButton({ onSkip(it); open = null }) { Text(tr.skip) }
                        }
                    }
                }
            }
        }
    }
}

/** The extra alarms of a step, in minutes after it begins. */
private val PlanItem.extraBells get() = extra.distinct().sorted().filter { it > 0 }

/**
 * A look puts at most two guests in the list, or it gets too full: one at your goal and this one. Next to the first extra alarms with
 * enough room, or else behind the third step.
 */
internal fun secondGuest(items: List<PlanItem>): Pair<Int, Den> =
    items.indexOfFirst { it.extraBells.size >= 2 }.takeIf { it >= 0 }?.let { it to Den.ALARMS } ?: (2 to Den.TRAIL)

/** Whether you are in the middle of [plan]; changes at the right moment, and when you come back to the app. */
@Composable
private fun underway(plan: Plan): Boolean {
    val from = plan.items.first().time
    val to = plan.expected ?: plan.items.last().time
    val life = LocalLifecycleOwner.current.lifecycle
    return produceState(LocalDateTime.now().let { it >= from && it < to }, plan, life) {
        life.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val now = LocalDateTime.now()
                value = now >= from && now < to
                delay(between(now, (if (now < from) from else if (now < to) to else break)).inWholeMilliseconds + 50)
            }
        }
    }.value
}

/** How wide the times are; a wide letter needs more. */
@Composable
private fun timeWidth() = LocalStyle.current?.run { if (narrow()) timeWidth - 10.dp else timeWidth } ?: 60.dp

/** A small phone: everything on the line of the train a little closer, or "26 min" does not fit. */
@Composable
private fun narrow() = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } < 380.dp

/** What a look draws between the name of a step and its minutes; [from] = where the name ends, null = nothing. */
@Composable
private fun Modifier.leader(from: () -> Float?): Modifier {
    val s = LocalStyle.current ?: return this
    return drawBehind { from()?.let { s.run { leader(it) } } }
}

private fun modeIcon(mode: String?) = if (mode == "BUS" || mode == "COACH") Ic.Bus else Ic.Train

/** Under the train: "1 overstap · +3 min ⌄"; the arrow opens every ride with its track and direction. */
@Composable
private fun TripInfo(trip: Trip) {
    val c = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, spring(0.8f, 500f), label = "pijl")
    Row(
        Modifier.padding(start = timeWidth() - 4.dp).clip(MaterialTheme.shapes.small).clickable { open = !open }.padding(start = 4.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val small = MaterialTheme.typography.bodyMedium
        Text(tr.transfers(trip.transfers) + " · ", style = small, color = c.onSurfaceVariant)
        when {
            trip.broken -> Text(tr.doesNotRun, style = small, color = c.error, fontWeight = FontWeight.Bold)
            trip.delay > 0 -> Text("+${trip.delay} min", style = small, color = c.error, fontWeight = FontWeight.Bold)
            trip.live -> Text(tr.runsOnTime, style = small, color = c.primary)
            else -> Text(tr.noLive, style = small, color = c.onSurfaceVariant)
        }
        Icon(
            Ic.ExpandMore, if (open) tr.lessInfo else tr.moreInfo,
            Modifier.size(22.dp).graphicsLayer { rotationZ = turn }, tint = c.onSurfaceVariant,
        )
    }
    Unfold(trip.takeIf { open }) { RideList(it) }
}

/** Every ride with its track and direction, and the changes in between. */
@Composable
private fun RideList(trip: Trip) {
    val c = MaterialTheme.colorScheme
    // room for "+5"; a look has less space for the names, so there it is only kept when something is late
    val gap = if (LocalStyle.current == null || trip.rides.any { it.delay > 0 || it.arriveDelay > 0 }) 28.dp else 6.dp
    Column(Modifier.padding(start = timeWidth(), bottom = 8.dp)) {
        trip.rides.forEachIndexed { i, r ->
            if (i > 0) {
                val prev = trip.rides[i - 1]
                Text(
                    tr.change(prev.to, minutesBetween(prev.arrive, r.depart)),
                    Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodySmall, color = c.tertiary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(modeIcon(r.mode), null, Modifier.padding(end = 6.dp).size(16.dp), tint = c.primary)
                Text(
                    r.name.ifEmpty { r.kind } + if (r.cancelled) " " + tr.doesNotRun else "",
                    style = MaterialTheme.typography.titleSmall, color = if (r.cancelled) c.error else c.onSurface,
                )
                if (r.headsign.isNotEmpty()) {
                    Text(" " + tr.toward(r.headsign), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                }
            }
            Stop(r.depart, r.delay, r.from, r.track?.let { tr.track(r.vehicle, it) }, gap)
            Stop(r.arrive, r.arriveDelay, r.to, r.arriveTrack?.let { tr.track(r.vehicle, it) }, gap)
        }
    }
}

/** A number stays on the line of what it counts: "12 km" is never split over two lines. */
internal fun String.glued() = replace(' ', '\u00A0')

/**
 * Under a drive "46 min rijden · +7 file (A9) · +2 werkzaamheden", or under a ride "36 min fietsen · +4 tegenwind · 9,2 km", and a button that
 * opens the route in Google Maps. Nothing with public transport.
 */
@Composable
private fun RouteLine(trip: Trip, onMaps: () -> Unit) {
    val car = trip.car
    val bike = trip.bike
    val parts = when {
        car != null -> listOfNotNull(
            tr.driving(car.road),
            if (car.jam > 0) tr.jam(car.jam, car.jamRoad) else tr.noJam,
            if (car.works > 0) tr.works(car.works) else null,
        )
        bike != null -> listOfNotNull(tr.cycling(bike.road), if (bike.wind > 0) tr.headwind(bike.wind) else tr.noHeadwind.takeIf { bike.forecast }, tr.distance(bike.metres))
        else -> return
    }
    Column(Modifier.padding(start = timeWidth(), bottom = 6.dp)) {
        val c = MaterialTheme.colorScheme
        val small = MaterialTheme.typography.bodyMedium
        Text(parts.joinToString(" · ") { it.glued() }, style = small, color = c.onSurfaceVariant)
        (car?.note ?: bike?.note)?.let { Text(it, style = small, color = c.warning) }
        ActionChip(onMaps, "Google Maps", Ic.OpenInNew)
    }
}

/** 07:20 +3  Amersfoort Centraal   spoor 7 */
@Composable
private fun Stop(time: LocalDateTime, delay: Int, name: String, track: String?, gap: Dp) = Row(Modifier.padding(start = 22.dp, top = 2.dp)) {
    val style = MaterialTheme.typography.bodyMedium
    val c = MaterialTheme.colorScheme
    Text(time.clock(), Modifier.width(44.dp), style = style)
    Text(if (delay > 0) "+$delay" else "", Modifier.width(gap), style = style, color = c.error, fontWeight = FontWeight.Bold)
    Text(name, Modifier.weight(1f), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
    track?.let { Text(it, Modifier.padding(start = 8.dp), style = style, color = c.onSurfaceVariant) }
}

