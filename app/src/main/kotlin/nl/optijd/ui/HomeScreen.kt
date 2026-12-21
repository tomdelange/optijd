package nl.optijd.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import nl.optijd.ui.theme.OptijdTheme

// Fase 0 placeholder: the handwritten 09:00 list, hard-coded, to judge the look on a real phone.
// Replaced by the planner engine in fase 1/2.
private val demo = listOf(
    "06:10" to "Opstaan",
    "06:30" to "Aankleden",
    "06:55" to "Tanden / WC",
    "07:05" to "Naar beneden",
    "07:10" to "Fietsen",
    "07:20" to "Trein → 08:28",
    "09:00" to "School",
)

@Composable
fun HomeScreen() {
    Scaffold { inner ->
        Column(
            Modifier.fillMaxSize().padding(inner).padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Optijd", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
            Text(
                "School om 09:00",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    demo.forEachIndexed { i, (time, label) ->
                        val accent = i == 0 || i == demo.lastIndex
                        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                            Text(
                                time,
                                Modifier.width(72.dp),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (accent) FontWeight.Bold else FontWeight.Normal,
                            )
                            Text(label, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            Text(
                "Voorbeeld uit fase 0 — nog niet berekend",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview
@Composable
private fun HomePreview() = OptijdTheme { HomeScreen() }
