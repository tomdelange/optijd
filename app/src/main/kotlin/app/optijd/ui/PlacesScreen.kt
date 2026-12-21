package app.optijd.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.optijd.data.AppData
import app.optijd.data.Store
import app.optijd.model.Destination
import app.optijd.model.Place
import app.optijd.model.Station

/** Where you leave from, and where you have to be. */
@Composable
fun PlacesScreen(data: AppData, edit: Edit) {
    var place by remember { mutableStateOf<Place?>(null) }
    var dest by remember { mutableStateOf<Destination?>(null) }
    var adding by remember { mutableStateOf<String?>(null) }

    Screen("Plekken") {
        Section(title = "Vertrekplekken") {
            data.places.forEach { p ->
                ItemRow(p.name, "${p.travelLabel} ${p.toStationMinutes} min naar ${p.station?.name ?: "station (nog invullen)"}") { place = p }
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
    if (d.byTrain) append("Trein naar ${d.station?.name ?: "station (nog invullen)"} · laatste stuk ${d.travelMinutes} min")
    else append("Direct · ${d.travelMinutes} min reizen")
    if (d.marginMinutes > 0) append(" · marge ${d.marginMinutes} min")
}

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

/** Station as plain text for now; fase 3 replaces this with NS station search. */
@Composable
private fun StationField(station: Station?, onChange: (Station?) -> Unit) = OutlinedTextField(
    station?.name.orEmpty(),
    { onChange(it.takeIf(String::isNotBlank)?.let { name -> Station("", name) }) },
    Modifier.fillMaxWidth(),
    label = { Text("Station") },
    supportingText = { Text("Zoeken via NS komt in fase 3") },
    singleLine = true,
)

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
