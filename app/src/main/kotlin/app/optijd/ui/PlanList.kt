package app.optijd.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.optijd.model.Kind
import app.optijd.model.Plan
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val hhmm: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
internal val dayFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.forLanguageTag("nl"))

/**
 * The computed list, paper style: start time · step · duration.
 * Tap a step to change its minutes or skip it (this plan only); ‹ › picks another train.
 */
@Composable
fun PlanList(
    plan: Plan,
    onMinutes: (stepId: Long, minutes: Int) -> Unit = { _, _ -> },
    onSkip: (stepId: Long) -> Unit = {},
    onShiftTrain: ((delta: Int) -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    var open by remember { mutableStateOf<Long?>(null) }
    Column {
        plan.items.forEachIndexed { i, item ->
            val accent = i == 0 || item.kind == Kind.ARRIVE
            val id = item.stepId
            Row(
                Modifier.fillMaxWidth()
                    .then(if (id != null) Modifier.clickable { open = if (open == id) null else id } else Modifier)
                    .padding(vertical = if (item.kind == Kind.TRAIN) 0.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    item.time.format(hhmm), Modifier.width(60.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (accent) c.primary else c.onSurface,
                    fontWeight = if (accent) FontWeight.Bold else FontWeight.Normal,
                )
                if (item.kind == Kind.TRAIN) {
                    Icon(Ic.Train, null, Modifier.padding(end = 4.dp).size(18.dp), tint = c.primary)
                    Text("Trein → ${item.until!!.format(hhmm)}", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    onShiftTrain?.let { shift ->
                        IconButton({ shift(-1) }, Modifier.size(36.dp)) { Icon(Ic.Left, "Eerdere trein") }
                        IconButton({ shift(1) }, Modifier.size(36.dp)) { Icon(Ic.Right, "Latere trein") }
                    }
                } else {
                    Text(item.label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                }
                item.minutes?.let { Text("$it min", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant) }
            }
            if (id != null && open == id) {
                Row(Modifier.fillMaxWidth().padding(start = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    MinuteStepper(item.minutes ?: 0, { onMinutes(id, it) }, title = item.label)
                    Spacer(Modifier.weight(1f))
                    TextButton({ onSkip(id); open = null }) { Text("Overslaan") }
                }
            }
        }
    }
}
