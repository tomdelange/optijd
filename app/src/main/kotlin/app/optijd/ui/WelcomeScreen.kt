package app.optijd.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.optijd.lang.tr
import app.optijd.model.By
import app.optijd.ui.look.LocalStyle

/** First start (no place with a location yet): where do you live? After "Later" it asks again the next time. */
@Composable
fun WelcomeScreen(edit: Edit, onLater: () -> Unit) {
    var lat by rememberSaveable { mutableStateOf<Double?>(null) }
    var lon by rememberSaveable { mutableStateOf(0.0) }
    var label by rememberSaveable { mutableStateOf("") }
    var way by rememberSaveable { mutableStateOf(By.BIKE) }
    val faint = MaterialTheme.colorScheme.onSurfaceVariant
    val loose = LocalStyle.current?.loose ?: Modifier

    Screen(tr.welcome) {
        Text(tr.whereHome, loose, style = MaterialTheme.typography.bodyLarge)
        Section(title = tr.home) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LocationRow(lat != null, label, here = tr.useMyLocation) { a, o, l -> lat = a; lon = o; label = l }
                Text(tr.toFirstStop, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelMedium)
                WayChips(way) { way = it }
            }
        }
        Text(
            tr.welcomeInfo, loose,
            style = MaterialTheme.typography.bodySmall, color = faint,
        )
        Row(loose, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SolidButton({ lat?.let { a -> edit { it.withHome(a, lon, label, way) } } }, enabled = lat != null) { Text(tr.done) }
            QuietButton(onLater) { Text(tr.later) }
        }
    }
}
