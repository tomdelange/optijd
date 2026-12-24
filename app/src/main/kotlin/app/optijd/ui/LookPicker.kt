package app.optijd.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.optijd.lang.tr
import app.optijd.ui.look.Biome
import app.optijd.ui.look.Glyphs
import app.optijd.ui.look.LocalReveal
import app.optijd.ui.look.LocalStage
import app.optijd.ui.look.LocalStyle
import app.optijd.ui.look.Look
import app.optijd.ui.look.LookChoice
import app.optijd.ui.look.Looks
import app.optijd.ui.look.Stage
import app.optijd.ui.look.rememberStyle
import app.optijd.ui.theme.StyleTheme

/** Instellingen → Uiterlijk: a small real screen of every look; under Natuur also the five places and "Afwisselen". */
@Composable
fun LookPicker() {
    val activity = LocalActivity.current ?: return
    val reveal = LocalReveal.current
    val now = Looks.now
    fun choose(choice: LookChoice, at: Offset) {
        if (choice != now) reveal.switch(activity, at) { Looks.choose(activity, choice) }
    }
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Look.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { look -> Tile(look.label, now.look == look, LookChoice(look, now.biome), Modifier.weight(1f)) { at -> choose(now.copy(look = look), at) } }
            }
        }
    }
    Unfold(now.takeIf { it.look == Look.NATURE }) { nature ->
        Column(Modifier.padding(top = 18.dp)) {
            Text(tr.region, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(), Arrangement.spacedBy(10.dp)) {
                Biome.entries.forEach { b ->
                    Tile(b.label, nature.biome == b, LookChoice(Look.NATURE, b), Modifier.width(84.dp), 0.34f) { at -> choose(nature.copy(biome = b, shuffle = false), at) }
                }
            }
            SwitchRow(tr.shuffle, tr.shuffleInfo, nature.shuffle, Modifier.padding(top = 8.dp)) { on -> choose(nature.copy(shuffle = on), Offset.Zero) }
        }
    }
}

/** A look you can choose, shown as it is. */
@Composable
private fun Tile(name: String, on: Boolean, choice: LookChoice, modifier: Modifier, scale: Float = 0.42f, onClick: (Offset) -> Unit) {
    val c = MaterialTheme.colorScheme
    var middle by remember { mutableStateOf(Offset.Zero) }
    val ring by animateFloatAsState(if (on) 1f else 0f, spring(0.7f, 500f), label = "gekozen")
    Column(
        modifier.onGloballyPositioned { middle = it.boundsInRoot().center }.selectable(on, null, null, role = Role.RadioButton) { onClick(middle) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.78f).graphicsLayer { scaleX = 1 - 0.04f * (1 - ring); scaleY = scaleX }
                .border((1 + 1.5f * ring).dp, lerp(c.outlineVariant, c.primary, ring.coerceIn(0f, 1f)), RoundedCornerShape(18.dp))
                .padding(3.dp).clip(RoundedCornerShape(15.dp)),
        ) { Preview(choice, scale) }
        Text(
            name, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelMedium, color = if (on) c.primary else c.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
    }
}

/** The main screen in the small, made of the same parts, so it always looks like the real thing. Stands still. */
@Composable
private fun Preview(choice: LookChoice, scale: Float) {
    val style = rememberStyle(choice, isSystemInDarkTheme())
    val density = LocalDensity.current
    val still = remember { Stage(9f) }
    StyleTheme(style) {
        val c = MaterialTheme.colorScheme
        CompositionLocalProvider(
            LocalStyle provides style, LocalStage provides still, LocalContentColor provides c.onBackground, LocalFluid provides null,
            LocalDensity provides Density(density.density * scale, 1f),
        ) {
            Box(Modifier.fillMaxSize().then(if (style == null) Modifier.background(c.background) else Modifier).clearAndSetSemantics {}) {
                style?.Backdrop(still)
                Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(14.dp)) {
                    PageTitle("optijd", true, Modifier.padding(top = 10.dp, bottom = (style?.meadow ?: 0.dp) * 0.6f))
                    Panel(crown = true) {
                        Column(Modifier.padding(16.dp), Arrangement.spacedBy(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("07:20", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = c.primary, maxLines = 1)
                                Toggle(true)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("07:45", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                Icon(style?.let { Glyphs.icon(it.icons, "Train") } ?: Ic.Train, null, tint = c.onSurfaceVariant)
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    SolidButton({}, Modifier.fillMaxWidth().height(52.dp)) { Icon(style?.let { Glyphs.icon(it.icons, "Refresh") } ?: Ic.Refresh, null, Modifier.size(26.dp)) }
                }
                style?.Front(still)
            }
        }
    }
}
