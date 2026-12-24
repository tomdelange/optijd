package app.optijd.ui

import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.optijd.engine.PlaceSearch
import app.optijd.engine.distanceMeters
import app.optijd.model.Hit
import app.optijd.model.HitKind
import app.optijd.system.currentLocation
import app.optijd.system.hasLocation
import app.optijd.system.locationPermissions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Search for the dialogs: the source (PDOK + Transitous), your recent picks, and how to remember a pick. AppRoot provides it. */
class Searcher(val source: PlaceSearch, val recent: List<Hit> = emptyList(), val remember: (Hit) -> Unit = {})

val LocalSearch = compositionLocalOf { Searcher(NoSearch) }

private object NoSearch : PlaceSearch {
    override suspend fun places(query: String) = emptyList<Hit>()
    override suspend fun addressAt(lat: Double, lon: Double): Hit? = null
}

/**
 * Full-screen search: the field on top and the results right under it, so the keyboard never covers them.
 * Recent picks show straight away (filtered as you type); the rest comes from the internet.
 * Tap a result, or the keyboard's search key for the first one. [start] = already typed in for you.
 */
@Composable
fun SearchDialog(hint: String, onDismiss: () -> Unit, start: String = "", onPick: (Hit) -> Unit) =
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        val search = LocalSearch.current
        var query by remember { mutableStateOf(start) }
        var hits by remember { mutableStateOf(emptyList<Hit>()) }
        var busy by remember { mutableStateOf(false) }
        var problem by remember { mutableStateOf<String?>(null) }
        var failed by remember { mutableStateOf(false) }
        var retry by remember { mutableIntStateOf(0) }
        val focus = remember { FocusRequester() }
        val q = query.trim()
        val recent = search.recent.filter { q.isEmpty() || it.label.contains(q, ignoreCase = true) }
        val shown = (recent + hits).distinctBy { it.label.lowercase() }
        fun pick(hit: Hit) {
            search.remember(hit)
            onPick(hit)
            onDismiss()
        }

        LaunchedEffect(Unit) { focus.requestFocus() }
        LaunchedEffect(q, retry) {
            problem = null
            failed = false
            if (q.length < 2) {
                hits = emptyList()
                return@LaunchedEffect
            }
            delay(150) // wait until you stop typing
            busy = true
            try {
                hits = search.source.places(q)
                if (hits.isEmpty()) problem = "Niets gevonden voor \"$q\""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                hits = emptyList()
                failed = true
                problem = e.message ?: "Zoeken lukt nu niet"
            } finally {
                busy = false
            }
        }

        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onDismiss) { Icon(Ic.Back, "Terug") }
                    OutlinedTextField(
                        query, { query = it }, Modifier.weight(1f).focusRequester(focus),
                        placeholder = { Text(hint) },
                        leadingIcon = { Icon(Ic.Search, null) },
                        trailingIcon = if (query.isNotEmpty()) { { IconButton({ query = "" }) { Icon(Ic.Close, "Wissen") } } } else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { shown.firstOrNull()?.let(::pick) }),
                    )
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth()) else HorizontalDivider()
                problem?.takeIf { failed || shown.isEmpty() }?.let {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(it, Modifier.weight(1f), color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        if (failed) TextButton({ retry++ }) { Text("Opnieuw") }
                    }
                }
                LazyColumn(Modifier.fillMaxSize()) {
                    items(shown) { hit -> HitRow(hit, recent = hit in recent) { pick(hit) } }
                }
            }
        }
    }

@Composable
private fun HitRow(hit: Hit, recent: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val icon = when {
        recent -> Ic.History
        hit.kind == HitKind.TRAIN -> Ic.Train
        hit.kind == HitKind.STOP -> Ic.Bus
        hit.kind == HitKind.ADDRESS -> Ic.Home
        else -> Ic.Place
    }
    Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.width(16.dp))
    Column {
        Text(hit.name, style = MaterialTheme.typography.bodyLarge)
        if (hit.area.isNotEmpty() && !hit.name.contains(hit.area)) {
            Text(hit.area, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A field you tap to choose something: label, the current value (or [empty]), ✓ once chosen. */
@Composable
fun PickRow(label: String, value: String?, empty: String, required: Boolean, onClick: () -> Unit) =
    OutlinedCard(onClick, Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val c = MaterialTheme.colorScheme
                Text(value ?: empty, style = MaterialTheme.typography.bodyLarge, color = if (value != null) c.onSurface else if (required) c.error else c.onSurfaceVariant)
            }
            Icon(
                if (value != null) Ic.Check else Ic.Right, null,
                tint = if (value != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

/**
 * Where a place or destination is: search an address, postcode or place (school, shop), or "Ik ben nu hier".
 * The route planner then finds the best way there by itself.
 */
@Composable
fun LocationRow(set: Boolean, label: String, here: String = "Ik ben nu hier", onChange: (lat: Double, lon: Double, label: String) -> Unit) {
    val search = LocalSearch.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val locate = rememberLocation { loc ->
        problem = if (loc == null) "Locatie niet gevonden — staat locatie aan en mag optijd erbij?" else null
        if (loc != null) scope.launch {
            val address = try {
                // PDOK always answers with the nearest Dutch address, however far away: only use one close by.
                search.source.addressAt(loc.latitude, loc.longitude)
                    ?.takeIf { distanceMeters(it.lat, it.lon, loc.latitude, loc.longitude) < 1000 }?.label
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            onChange(loc.latitude, loc.longitude, address ?: "Mijn locatie (±${loc.accuracy.roundToInt()} m)")
        }
    }
    val value = label.ifEmpty { if (set) "Ingesteld" else "" }.ifEmpty { null }
    PickRow("Locatie", value, "Tik om te zoeken", required = true) { open = true }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val tight = PaddingValues(horizontal = 12.dp)
        OutlinedButton(locate.start, enabled = !locate.busy, contentPadding = tight) {
            if (locate.busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Ic.MyLocation, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(here, maxLines = 1)
        }
        OutlinedButton({ open = true }, contentPadding = tight) {
            Icon(Ic.Search, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Zoeken", maxLines = 1)
        }
    }
    problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    if (open) SearchDialog("Adres, postcode of plek", { open = false }) { onChange(it.lat, it.lon, it.label) }
}

/** [start] asks for permission when needed and then gets one fix; [busy] while looking. */
class Locate(val start: () -> Unit, val busy: Boolean)

/** One location fix on request; [onResult] gets null when there is no permission or no fix. */
@Composable
fun rememberLocation(onResult: (Location?) -> Unit): Locate {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val result by rememberUpdatedState(onResult)
    var busy by remember { mutableStateOf(false) }
    fun fetch() {
        scope.launch {
            busy = true
            val location = try {
                currentLocation(context)
            } finally {
                busy = false
            }
            result(location)
        }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) fetch() else result(null)
    }
    return Locate({ if (hasLocation(context)) fetch() else ask.launch(locationPermissions) }, busy)
}
