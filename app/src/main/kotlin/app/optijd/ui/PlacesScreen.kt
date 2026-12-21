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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.optijd.data.AppData
import app.optijd.data.Store
import app.optijd.model.Destination
import app.optijd.model.Place

/** Where you leave from, and where you have to be. */
@Composable
fun PlacesScreen(data: AppData, edit: Edit) {
    var place by remember { mutableStateOf<Place?>(null) }
    var dest by remember { mutableStateOf<Destination?>(null) }
    var adding by remember { mutableStateOf<String?>(null) }

    Screen("Plekken") {
        Section(title = "Vertrekplekken") {
            data.places.forEach { p -> ItemRow(p.name, "${where(p.locationLabel, p.spot != null)} · ${if (p.bike) "fiets" else "lopen"}") { place = p } }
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

private fun destSummary(d: Destination) =
    where(d.locationLabel, d.spot != null) + if (d.marginMinutes > 0) " · marge ${d.marginMinutes} min" else ""

private fun where(label: String, set: Boolean) = label.ifEmpty { if (set) "Locatie ingesteld" else "Locatie nog kiezen" }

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
        LocationRow(p.spot != null, p.locationLabel) { lat, lon, label -> p = p.copy(lat = lat, lon = lon, locationLabel = label) }
        Text("Naar de eerste halte of het station", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelMedium)
        WayChips(p.bike) { p = p.copy(bike = it) }
    }
}

@Composable
fun DestinationDialog(initial: Destination?, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onSave: (Destination) -> Unit) {
    var d by remember { mutableStateOf(initial ?: Destination(Store.newId(), "")) }
    EditDialog(if (initial == null) "Nieuwe bestemming" else "Bestemming", d.name.isNotBlank(), onDismiss, { onSave(d.copy(name = d.name.trim())) }, onDelete) {
        OutlinedTextField(d.name, { d = d.copy(name = it) }, Modifier.fillMaxWidth(), label = { Text("Naam, bijv. School") }, singleLine = true)
        LocationRow(d.spot != null, d.locationLabel) { lat, lon, label -> d = d.copy(lat = lat, lon = lon, locationLabel = label) }
        StepperRow("Marge (eerder zijn)", d.marginMinutes) { d = d.copy(marginMinutes = it) }
    }
}

/** Fiets or Lopen: how you get to the first stop or station (or all the way, when that is quicker). */
@Composable
fun WayChips(bike: Boolean, onChange: (Boolean) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    FilterChip(bike, { onChange(true) }, { Text("Fiets") }, leadingIcon = { Icon(Ic.Bike, null, Modifier.size(18.dp)) })
    FilterChip(!bike, { onChange(false) }, { Text("Lopen") }, leadingIcon = { Icon(Ic.Walk, null, Modifier.size(18.dp)) })
}
