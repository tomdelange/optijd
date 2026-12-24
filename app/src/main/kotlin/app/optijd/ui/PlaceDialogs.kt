package app.optijd.ui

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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.optijd.data.Store
import app.optijd.model.Destination
import app.optijd.model.Place

@Composable
fun AddButton(label: String, icon: ImageVector = Ic.Add, onClick: () -> Unit) = TextButton(onClick) {
    Icon(icon, null, Modifier.size(20.dp))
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

/** "Kalverstraat 1, 1012NX Amsterdam" → "Kalverstraat 1": the name of a place you did not name. */
fun shortName(label: String) = label.substringBefore(',').trim()

/** A name is optional: without one the address is the name, shown in grey. */
@Composable
private fun NameField(name: String, label: String, address: String, onChange: (String) -> Unit) = OutlinedTextField(
    name, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
    placeholder = shortName(address).ifEmpty { null }?.let { { Text(it) } },
)

@Composable
fun PlaceDialog(initial: Place?, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onSave: (Place) -> Unit) {
    var p by remember { mutableStateOf(initial ?: Place(Store.newId(), "")) }
    val name = p.name.trim().ifEmpty { shortName(p.locationLabel) }
    EditDialog(if (initial == null) "Nieuwe vertrekplek" else "Vertrekplek", name.isNotEmpty(), onDismiss, { onSave(p.copy(name = name)) }, onDelete) {
        NameField(p.name, "Naam, bijv. Thuis (mag leeg)", p.locationLabel) { p = p.copy(name = it) }
        LocationRow(p.spot != null, p.locationLabel) { lat, lon, label -> p = p.copy(lat = lat, lon = lon, locationLabel = label) }
        Text("Naar de eerste halte of het station", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelMedium)
        WayChips(p.bike) { p = p.copy(bike = it) }
    }
}

@Composable
fun DestinationDialog(initial: Destination?, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onSave: (Destination) -> Unit) {
    var d by remember { mutableStateOf(initial ?: Destination(Store.newId(), "")) }
    val name = d.name.trim().ifEmpty { shortName(d.locationLabel) }
    EditDialog(if (initial == null) "Nieuwe bestemming" else "Bestemming", name.isNotEmpty(), onDismiss, { onSave(d.copy(name = name)) }, onDelete) {
        NameField(d.name, "Naam, bijv. School (mag leeg)", d.locationLabel) { d = d.copy(name = it) }
        LocationRow(d.spot != null, d.locationLabel) { lat, lon, label -> d = d.copy(lat = lat, lon = lon, locationLabel = label) }
        StepperRow("Marge (eerder zijn)", d.marginMinutes) { d = d.copy(marginMinutes = it) }
    }
}

/** Fiets or Lopen: how you get to the first stop or station (or all the way, when that is quicker). */
@Composable
fun WayChips(bike: Boolean, onChange: (Boolean) -> Unit) =
    SlideSwitch(listOf(true, false), bike, onChange, { if (it) "Fiets" else "Lopen" }, { if (it) Ic.Bike else Ic.Walk })
