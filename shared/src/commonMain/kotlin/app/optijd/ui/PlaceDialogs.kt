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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.optijd.data.Store
import app.optijd.lang.Vehicle
import app.optijd.lang.tr
import app.optijd.model.By
import app.optijd.model.Destination
import app.optijd.model.Place

@Composable
fun AddButton(label: String, icon: ImageVector = Ic.Add, onClick: () -> Unit) = QuietButton(onClick) {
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
) = Popup(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() } },
    confirmButton = { QuietButton({ onSave(); onDismiss() }, enabled = canSave) { Text(tr.save) } },
    dismissButton = {
        Row {
            onDelete?.let { QuietButton({ it(); onDismiss() }) { Text(tr.delete, color = MaterialTheme.colorScheme.error) } }
            QuietButton(onDismiss) { Text(tr.cancel) }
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
    EditDialog(if (initial == null) tr.newFrom else tr.fromPlace, name.isNotEmpty(), onDismiss, { onSave(p.copy(name = name)) }, onDelete) {
        NameField(p.name, tr.nameOfPlace, p.locationLabel) { p = p.copy(name = it) }
        LocationRow(p.spot != null, p.locationLabel) { lat, lon, label -> p = p.copy(lat = lat, lon = lon, locationLabel = label) }
        Text(tr.toFirstStop, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelMedium)
        WayChips(p.by) { p = p.copy(by = it) }
    }
}

@Composable
fun DestinationDialog(initial: Destination?, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onSave: (Destination) -> Unit) {
    var d by remember { mutableStateOf(initial ?: Destination(Store.newId(), "")) }
    val name = d.name.trim().ifEmpty { shortName(d.locationLabel) }
    EditDialog(if (initial == null) tr.newDestination else tr.destination, name.isNotEmpty(), onDismiss, { onSave(d.copy(name = name)) }, onDelete) {
        NameField(d.name, tr.nameOfDestination, d.locationLabel) { d = d.copy(name = it) }
        LocationRow(d.spot != null, d.locationLabel) { lat, lon, label -> d = d.copy(lat = lat, lon = lon, locationLabel = label) }
        StepperRow(tr.margin, d.marginMinutes) { d = d.copy(marginMinutes = it) }
    }
}

/** Gewoon or E-bike: each has its own speed in the settings. */
@Composable
fun BikeChips(electric: Boolean, onChange: (Boolean) -> Unit) = SlideSwitch(
    listOf(false, true), electric, onChange, { if (it) tr.electricBike else tr.plainBike }, { if (it) Ic.Bolt else Ic.Bike },
)

/** Fiets, Lopen or Bus: how you get to the train (or all the way, when that is quicker). With Bus you walk to the bus stop. */
@Composable
fun WayChips(way: By, onChange: (By) -> Unit) = SlideSwitch(
    By.entries, way, onChange,
    { when (it) { By.BIKE -> tr.bike; By.WALK -> tr.walk; By.BUS -> tr.vehicle(Vehicle.BUS) } },
    { when (it) { By.BIKE -> Ic.Bike; By.WALK -> Ic.Walk; By.BUS -> Ic.Bus } },
)
