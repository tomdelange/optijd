package app.optijd.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.optijd.model.Arrival
import app.optijd.model.CarInfo
import app.optijd.model.Kind
import app.optijd.model.Plan
import app.optijd.model.Trip
import app.optijd.ui.theme.warning
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val hhmm: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
internal val dayFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.forLanguageTag("nl"))

/**
 * The computed list, paper style: start time · step · duration. The time at the destination is blue, yellow when
 * tight and red when late. Tap a step to change its minutes or skip it (this plan only); ‹ › picks an earlier or
 * later trip (greyed out at the end), ⌄ shows its rides. A 🔔 = an alarm; extra ones are on a small line under their step.
 */
@Composable
fun PlanList(
    plan: Plan,
    onMinutes: (stepId: Long, minutes: Int) -> Unit = { _, _ -> },
    onSkip: (stepId: Long) -> Unit = {},
    onEarlier: (() -> Unit)? = null,
    onLater: (() -> Unit)? = null,
    onMaps: () -> Unit = {},
) {
    val arrows = onEarlier != null || onLater != null
    val c = MaterialTheme.colorScheme
    var open by remember { mutableStateOf<Long?>(null) }
    Column {
        plan.items.forEachIndexed { i, item ->
            val accent = i == 0 || item.kind == Kind.ARRIVE
            val id = item.stepId
            key(id ?: "${item.kind} $i") {
                Column(Modifier.fluid()) {
                    Row(
                        Modifier.fillMaxWidth()
                            .then(if (id != null) Modifier.clickable { open = if (open == id) null else id } else Modifier)
                            .padding(vertical = if (item.kind == Kind.TRAIN && arrows) 0.dp else 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val (target, state) = when {
                            item.kind != Kind.ARRIVE -> (if (accent) c.primary else c.onSurface) to null
                            plan.arrival == Arrival.LATE -> c.error to "te laat"
                            plan.arrival == Arrival.TIGHT -> c.warning to "krap"
                            else -> c.primary to "op tijd"
                        }
                        val color by animateColorAsState(target, label = "aankomst")
                        // Too late: the time you wanted struck through, with the time you will really be there under it.
                        val expected = plan.expected?.takeIf { item.kind == Kind.ARRIVE }
                        Column(Modifier.width(60.dp).then(if (state != null) Modifier.semantics { stateDescription = state } else Modifier)) {
                            Unfold(item.time.takeIf { expected != null }) {
                                Text(it.format(hhmm), style = MaterialTheme.typography.bodyMedium, color = color, textDecoration = TextDecoration.LineThrough)
                            }
                            RollText(
                                (expected ?: item.time).format(hhmm), style = MaterialTheme.typography.titleMedium, color = color,
                                fontWeight = if (accent) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                        if (item.kind == Kind.TRAIN) {
                            Icon(modeIcon(item.trip?.rides?.firstOrNull()?.mode), null, Modifier.padding(end = 4.dp).size(18.dp), tint = c.primary)
                            Text("${item.label} → ", style = MaterialTheme.typography.titleMedium)
                            RollText(item.until!!.format(hhmm), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.weight(1f))
                            if (arrows) {
                                IconButton({ onEarlier?.invoke() }, Modifier.size(36.dp), enabled = onEarlier != null) { Icon(Ic.Left, "Eerdere reis") }
                                IconButton({ onLater?.invoke() }, Modifier.size(36.dp), enabled = onLater != null) { Icon(Ic.Right, "Latere reis") }
                            }
                        } else {
                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Text(item.label, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium)
                                if (item.bell) Icon(Ic.Bell, "Wekker", Modifier.padding(start = 6.dp).size(16.dp), tint = c.primary)
                            }
                        }
                        item.minutes?.let { RollText("$it min", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant) }
                    }
                    item.extra.distinct().sorted().filter { it > 0 }.forEach { m ->
                        Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            RollText(
                                item.time.plusMinutes(m.toLong()).format(hhmm), Modifier.width(60.dp), style = MaterialTheme.typography.bodyMedium, color = c.primary,
                            )
                            Icon(Ic.Bell, "Extra wekker", Modifier.size(16.dp), tint = c.primary)
                        }
                    }
                    item.trip?.takeIf { it.rides.isNotEmpty() }?.let { TripInfo(it) }
                    item.trip?.car?.let { CarLine(it, onMaps) }
                    Unfold(id?.takeIf { open == it }) {
                        Row(Modifier.fillMaxWidth().padding(start = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                            MinuteStepper(item.minutes ?: 0, { m -> onMinutes(it, m) }, title = item.label)
                            Spacer(Modifier.weight(1f))
                            TextButton({ onSkip(it); open = null }) { Text("Overslaan") }
                        }
                    }
                }
            }
        }
    }
}

private fun modeIcon(mode: String?) = if (mode == "BUS" || mode == "COACH") Ic.Bus else Ic.Train

/** Under the train: "1 overstap · +3 min ⌄"; the arrow opens every ride with its track and direction. */
@Composable
private fun TripInfo(trip: Trip) {
    val c = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, spring(0.8f, 500f), label = "pijl")
    Row(
        Modifier.padding(start = 56.dp).clip(MaterialTheme.shapes.small).clickable { open = !open }.padding(start = 4.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val small = MaterialTheme.typography.bodyMedium
        Text(transfers(trip.transfers) + " · ", style = small, color = c.onSurfaceVariant)
        when {
            trip.broken -> Text("rijdt niet", style = small, color = c.error, fontWeight = FontWeight.Bold)
            trip.delay > 0 -> Text("+${trip.delay} min", style = small, color = c.error, fontWeight = FontWeight.Bold)
            trip.live -> Text("rijdt op tijd", style = small, color = c.primary)
            else -> Text("nog geen live-info", style = small, color = c.onSurfaceVariant)
        }
        Icon(
            Ic.ExpandMore, if (open) "Minder info" else "Meer info",
            Modifier.size(22.dp).graphicsLayer { rotationZ = turn }, tint = c.onSurfaceVariant,
        )
    }
    Unfold(trip.takeIf { open }) { RideList(it) }
}

/** Every ride with its track and direction, and the changes in between. */
@Composable
private fun RideList(trip: Trip) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(start = 60.dp, bottom = 8.dp)) {
        trip.rides.forEachIndexed { i, r ->
            if (i > 0) {
                val prev = trip.rides[i - 1]
                Text(
                    "Overstappen in ${prev.to} · ${Duration.between(prev.arrive, r.depart).toMinutes()} min",
                    Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodySmall, color = c.tertiary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(modeIcon(r.mode), null, Modifier.padding(end = 6.dp).size(16.dp), tint = c.primary)
                Text(
                    r.name.ifEmpty { r.kind } + if (r.cancelled) " rijdt niet" else "",
                    style = MaterialTheme.typography.titleSmall, color = if (r.cancelled) c.error else c.onSurface,
                )
                if (r.headsign.isNotEmpty()) {
                    Text(" richting ${r.headsign}", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                }
            }
            val track = if (r.kind == "Trein") "spoor" else "perron"
            Stop(r.depart, r.delay, r.from, r.track?.let { "$track $it" })
            Stop(r.arrive, r.arriveDelay, r.to, r.arriveTrack?.let { "$track $it" })
        }
    }
}

/** Under the drive: "46 min rijden · +7 file (A9) · +2 werk", and a button that opens the route in Google Maps. */
@Composable
private fun CarLine(car: CarInfo, onMaps: () -> Unit) = Column(Modifier.padding(start = 60.dp, bottom = 6.dp)) {
    val c = MaterialTheme.colorScheme
    val small = MaterialTheme.typography.bodyMedium
    val parts = listOfNotNull(
        "${car.road} min rijden",
        if (car.jam > 0) "+${car.jam} file" + (car.jamRoad?.let { " ($it)" } ?: "") else "geen file",
        if (car.works > 0) "+${car.works} werkzaamheden" else null,
    )
    Text(parts.joinToString(" · "), style = small, color = c.onSurfaceVariant)
    car.note?.let { Text(it, style = small, color = c.warning) }
    AssistChip(onMaps, { Text("Google Maps") }, leadingIcon = { Icon(Ic.OpenInNew, null, Modifier.size(18.dp)) })
}

/** 07:20 +3  Amersfoort Centraal   spoor 7 */
@Composable
private fun Stop(time: LocalDateTime, delay: Int, name: String, track: String?) = Row(Modifier.padding(start = 22.dp, top = 2.dp)) {
    val style = MaterialTheme.typography.bodyMedium
    val c = MaterialTheme.colorScheme
    Text(time.format(hhmm), Modifier.width(44.dp), style = style)
    Text(if (delay > 0) "+$delay" else "", Modifier.width(28.dp), style = style, color = c.error, fontWeight = FontWeight.Bold)
    Text(name, Modifier.weight(1f), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
    track?.let { Text(it, Modifier.padding(start = 8.dp), style = style, color = c.onSurfaceVariant) }
}

private fun transfers(n: Int) = when (n) {
    0 -> "direct"
    1 -> "1 overstap"
    else -> "$n overstappen"
}
