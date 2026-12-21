package app.optijd.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.optijd.data.AppData
import app.optijd.engine.Planner
import app.optijd.model.Trip
import app.optijd.ui.theme.OptijdTheme
import java.time.LocalDate

// Fase 1: the real planner on your saved data, but still with example trains (NS comes in fase 3)
// and fixed "School om 09:00" (plan screen comes in fase 2).
@Composable
fun HomeScreen(data: AppData) {
    val arriveBy = remember { LocalDate.now().plusDays(1).atTime(9, 0) }
    val plan = remember(data, arriveBy) {
        val trips = listOf(6 to 50, 7 to 20, 7 to 50).map { (h, m) ->
            arriveBy.withHour(h).withMinute(m).let { Trip(it, it.plusMinutes(68)) }
        }
        Planner.plan(data.templates.first().steps, data.places.first(), data.destinations.first(), arriveBy, trips)
    }
    val dest = data.destinations.first().name

    Scaffold { inner ->
        Column(
            Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("optijd", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
            Text(
                "$dest om 09:00 · morgen",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            plan?.let { PlanList(it) }
            Text(
                "Berekend met voorbeeldtreinen — echte NS-tijden volgen in fase 3",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview
@Composable
private fun HomePreview() = OptijdTheme { HomeScreen(AppData.seed) }
