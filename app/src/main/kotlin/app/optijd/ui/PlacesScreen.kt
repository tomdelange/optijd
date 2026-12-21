package app.optijd.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import app.optijd.data.AppData
import app.optijd.data.Store
import app.optijd.engine.StationSearch
import app.optijd.model.Destination
import app.optijd.model.Place
import app.optijd.model.Station
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** Where you leave from, and where you have to be. */
@Composable
fun PlacesScreen(data: AppData, edit: Edit) {
    var place by remember { mutableStateOf<Place?>(null) }
    var dest by remember { mutableStateOf<Destination?>(null) }
    var adding by remember { mutableStateOf<String?>(null) }

    Screen("Plekken") {
        Section(title = "Vertrekplekken") {
            data.places.forEach { p ->
                ItemRow(p.name, "${p.travelLabel} ${p.toStationMinutes} min naar ${stationName(p.station)}") { place = p }
            }
            AddButton("Nieuwe vertrekplek") { adding = "place" }
        }
        Section(title = "Bestemmingen") {
            data.destinations.forEach { d -> ItemRow(d.name, destSummary(d)) { dest = d } }
            AddButton("Nieuwe bestemming") { adding = "dest" }
        }
    }

    place?.let { p -> PlaceDialog(p, { place = null }, onDelete = { edit { it.withoutPlace(p.id) } }) { new -> edit { it.withPlace(new) } } }
    dest?.let { d -> DestinationDialog(d, { dest = null }, onDelete = { edit { it.withoutDestination(d.id) } }) { new -> edit { it.withDestination(new) } } }
    when (adding) {
        "place" -> PlaceDialog(null, { adding = null }) { new -> edit { it.withPlace(new) } }
        "dest" -> DestinationDialog(null, { adding = null }) { new -> edit { it.withDestination(new) } }
    }
}

private fun destSummary(d: Destination) = buildString {
    if (d.byTrain) append("Trein naar ${stationName(d.station)} · laatste stuk ${d.travelMinutes} min")
    else append("Direct · ${d.travelMinutes} min reizen")
    if (d.marginMinutes > 0) append(" · marge ${d.marginMinutes} min")
}

private fun stationName(s: Station?) = s?.takeIf { it.picked }?.name ?: "station (nog kiezen)"

@Composable
private fun ItemRow(title: String, subtitle: String, onClick: () -> Unit) =
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

@Composable
fun AddButton(label: String, onClick: () -> Unit) = TextButton(onClick) {
    Icon(Ic.Add, null)
    Spacer(Modifier.width(8.dp))
    Text(label)
}

/** Station search for the dialogs below; AppRoot provides Transitous. */
val LocalStations = staticCompositionLocalOf { StationSearch { emptyList() } }

/** Type a name, pick a suggestion: only a picked station counts (it carries the Transitous stop id). */
@Composable
private fun StationField(station: Station?, onChange: (Station?) -> Unit) {
    val search = LocalStations.current
    val focus = LocalFocusManager.current
    var text by remember { mutableStateOf(station?.name.orEmpty()) }
    var found by remember { mutableStateOf(emptyList<Station>()) }
    var problem by remember { mutableStateOf<String?>(null) }
    val picked = station?.picked == true && station.name == text

    LaunchedEffect(text, picked) {
        found = emptyList()
        problem = null
        if (picked || text.trim().length < 2) return@LaunchedEffect
        delay(300) // wait until you stop typing
        try {
            found = search.stations(text.trim())
            if (found.isEmpty()) problem = "Niets gevonden"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            problem = e.message ?: "Zoeken lukt nu niet"
        }
    }

    OutlinedTextField(
        text,
        { text = it; if (station != null) onChange(null) },
        Modifier.fillMaxWidth(),
        label = { Text("Station of halte") },
        trailingIcon = if (picked) { { Icon(Ic.Check, "Gekozen", tint = MaterialTheme.colorScheme.primary) } } else null,
        supportingText = {
            Text(
                when {
                    picked -> "Gekozen"
                    problem != null -> problem!!
                    station != null -> "Kies het station opnieuw uit de lijst"
                    else -> "Typ een naam en kies uit de lijst"
                },
            )
        },
        isError = problem != null || (station != null && !station.picked),
        singleLine = true,
    )
    found.take(6).forEach { s ->
        Row(
            Modifier.fillMaxWidth().clickable { text = s.name; onChange(s); focus.clearFocus() }.padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Ic.Place, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Text(s.name, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun EditDialog(
    title: String,
    canSave: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    content: @Composable () -> Unit,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() } },
    confirmButton = { TextButton({ onSave(); onDismiss() }, enabled = canSave) { Text("Opslaan") } },
    dismissButton = {
        Row {
            onDelete?.let { TextButton({ it(); onDismiss() }) { Text("Verwijderen", color = MaterialTheme.colorScheme.error) } }
            TextButton(onDismiss) { Text("Annuleren") }
        }
    },
)

@Composable
fun PlaceDialog(initial: Place?, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onSave: (Place) -> Unit) {
    var p by remember { mutableStateOf(initial ?: Place(Store.newId(), "")) }
    EditDialog(if (initial == null) "Nieuwe vertrekplek" else "Vertrekplek", p.name.isNotBlank(), onDismiss, { onSave(p.copy(name = p.name.trim())) }, onDelete) {
        OutlinedTextField(p.name, { p = p.copy(name = it) }, Modifier.fillMaxWidth(), label = { Text("Naam, bijv. Thuis") }, singleLine = true)
        StationField(p.station) { p = p.copy(station = it) }
        OutlinedTextField(p.travelLabel, { p = p.copy(travelLabel = it) }, Modifier.fillMaxWidth(), label = { Text("Hoe ga je naar het station?") }, singleLine = true)
        StepperRow("Reistijd naar station", p.toStationMinutes) { p = p.copy(toStationMinutes = it) }
    }
}

@Composable
fun DestinationDialog(initial: Destination?, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onSave: (Destination) -> Unit) {
    var d by remember { mutableStateOf(initial ?: Destination(Store.newId(), "", travelMinutes = 15)) }
    EditDialog(if (initial == null) "Nieuwe bestemming" else "Bestemming", d.name.isNotBlank(), onDismiss, { onSave(d.copy(name = d.name.trim())) }, onDelete) {
        OutlinedTextField(d.name, { d = d.copy(name = it) }, Modifier.fillMaxWidth(), label = { Text("Naam, bijv. School") }, singleLine = true)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Met de trein", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Switch(d.byTrain, { d = d.copy(byTrain = it) })
        }
        if (d.byTrain) StationField(d.station) { d = d.copy(station = it) }
        StepperRow(if (d.byTrain) "Station → hier" else "Reistijd", d.travelMinutes) { d = d.copy(travelMinutes = it) }
        StepperRow("Marge", d.marginMinutes) { d = d.copy(marginMinutes = it) }
    }
}
