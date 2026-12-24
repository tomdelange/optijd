package app.optijd.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.optijd.system.Ringer
import app.optijd.system.about
import app.optijd.system.clocks

/** An alarm rings: what for, a big Stop, and "Ik ben wakker" when more alarms follow for this step. */
@Composable
fun RingScreen(ringer: Ringer) {
    val live by ringer.ringing.collectAsState()
    var last by remember { mutableStateOf(live) } // stays on the screen while it closes
    live?.let { last = it }
    val r = last ?: return
    BackHandler {} // only a button stops it
    val c = MaterialTheme.colorScheme
    val swing by rememberInfiniteTransition(label = "bel").animateFloat(-14f, 14f, infiniteRepeatable(tween(350), RepeatMode.Reverse), label = "bel")
    Surface(Modifier.fillMaxSize(), color = c.surface) {
        Column(Modifier.safeDrawingPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(1f))
            Icon(
                Ic.Bell, null, Modifier.size(56.dp).graphicsLayer { rotationZ = swing; transformOrigin = TransformOrigin(0.5f, 0.1f) }, tint = c.primary,
            )
            Text(r.ring.at.format(hhmm), Modifier.padding(top = 16.dp), fontSize = 88.sp, fontWeight = FontWeight.SemiBold, color = c.primary)
            Text(r.ring.label, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(r.about(), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.weight(1f))
            val wide = Modifier.widthIn(max = 420.dp).fillMaxWidth()
            Button({ ringer.stop() }, wide.height(80.dp)) { Text("Stop", style = MaterialTheme.typography.headlineSmall) }
            if (r.more.isNotEmpty()) {
                FilledTonalButton({ ringer.stop(awake = true) }, wide.padding(top = 12.dp).height(64.dp)) {
                    Text("Ik ben wakker", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    "Stop: de volgende gaat om ${r.more.take(1).clocks()}. Ik ben wakker: ${r.more.clocks()} ${if (r.more.size > 1) "gaan" else "gaat"} niet meer af.",
                    Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, textAlign = TextAlign.Center,
                )
            }
        }
    }
}
