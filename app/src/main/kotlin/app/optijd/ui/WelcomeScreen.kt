package app.optijd.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** First start (no place with a location yet): where do you live? After "Later" it asks again the next time. */
@Composable
fun WelcomeScreen(edit: Edit, onLater: () -> Unit) {
    var lat by rememberSaveable { mutableStateOf<Double?>(null) }
    var lon by rememberSaveable { mutableStateOf(0.0) }
    var label by rememberSaveable { mutableStateOf("") }
    var bike by rememberSaveable { mutableStateOf(true) }
    val faint = MaterialTheme.colorScheme.onSurfaceVariant

    Screen("Welkom bij optijd") {
        Text("Waar woon je? Dan rekent optijd je reis vanaf thuis uit.", style = MaterialTheme.typography.bodyLarge)
        Section(title = "Thuis") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LocationRow(lat != null, label, here = "Gebruik mijn locatie") { a, o, l -> lat = a; lon = o; label = l }
                Text("Naar de eerste halte of het station", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelMedium)
                WayChips(bike) { bike = it }
            }
        }
        Text(
            "Je adres blijft op je telefoon. Alleen om te zoeken en te plannen gaat een locatie naar PDOK, Transitous (OV) of Valhalla (auto). " +
                "Aanpassen kan later met ✏ bij Vanaf.",
            style = MaterialTheme.typography.bodySmall, color = faint,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button({ lat?.let { a -> edit { it.withHome(a, lon, label, bike) } } }, enabled = lat != null) { Text("Klaar") }
            TextButton(onLater) { Text("Later") }
        }
    }
}
