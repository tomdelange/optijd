package app.optijd.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.optijd.model.Kind
import app.optijd.model.Plan
import java.time.format.DateTimeFormatter

private val hhmm = DateTimeFormatter.ofPattern("HH:mm")

/** The computed list, paper style: start time · step · duration. */
@Composable
fun PlanList(plan: Plan, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = c.surfaceContainer)) {
        Column(Modifier.padding(vertical = 8.dp)) {
            plan.items.forEachIndexed { i, item ->
                val accent = i == 0 || item.kind == Kind.ARRIVE
                val label = when (item.kind) {
                    Kind.TRAIN -> "🚆 ${item.label} → ${item.until!!.format(hhmm)}"
                    else -> item.label
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        item.time.format(hhmm),
                        Modifier.width(68.dp),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (accent) c.primary else c.onSurface,
                        fontWeight = if (accent) FontWeight.Bold else FontWeight.Normal,
                    )
                    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    item.minutes?.let {
                        Text("$it min", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
