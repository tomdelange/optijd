package app.optijd.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.optijd.data.Tone
import app.optijd.lang.tr
import app.optijd.system.Listen
import app.optijd.system.Sounding

private val ROW = 48.dp

/**
 * Choose a sound of the phone; [standard] is the name of the first choice (null). You hear every sound you tap, and the menu
 * stays open so you can compare; tap next to it when you are done. [small]: only the name with an arrow.
 */
@Composable
fun SoundPicker(what: Sounding, chosen: Tone?, standard: String, modifier: Modifier = Modifier, small: Boolean = false, onChoose: (Tone?) -> Unit) {
    val context = LocalContext.current
    val listen = remember { Listen(context, what) }
    var open by remember { mutableStateOf(false) }
    val tones by produceState(emptyList<Tone>()) { value = what.tones(context) }
    LifecycleResumeEffect(Unit) { onPauseOrDispose { listen.stop() } }
    Box(modifier) {
        OutlinedCard({ open = true }, if (small) Modifier.semantics { contentDescription = "${tr.sound}: ${chosen?.name ?: standard}" } else Modifier.fillMaxWidth()) {
            if (small) {
                Row(Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(chosen?.name ?: standard, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Ic.DropDown, null, Modifier.size(18.dp))
                }
            } else {
                Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)) {
                    Text(tr.sound, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(chosen?.name ?: standard, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Icon(Ic.DropDown, null)
                    }
                }
            }
        }
        DropdownMenu(open, { open = false; listen.stop() }) {
            val choices = listOf(null) + tones
            val now = choices.indexOfFirst { it?.name == chosen?.name }.coerceAtLeast(0)
            // Only draws what you see: a phone can have a hundred sounds.
            LazyColumn(Modifier.size(280.dp, ROW * minOf(choices.size, 7)), rememberLazyListState((now - 2).coerceAtLeast(0))) {
                items(choices) { tone ->
                    val on = tone?.name == chosen?.name
                    DropdownMenuItem(
                        text = { Text(tone?.name ?: standard, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        onClick = {
                            listen.play(tone)
                            if (!on) {
                                what.keep(context, tone)
                                onChoose(tone)
                            }
                        },
                        modifier = Modifier.semantics { selected = on },
                        trailingIcon = if (on) { { Icon(Ic.Check, tr.chosen, tint = MaterialTheme.colorScheme.primary) } } else null,
                    )
                }
            }
        }
    }
}
