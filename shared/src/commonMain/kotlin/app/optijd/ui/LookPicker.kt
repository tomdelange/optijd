package app.optijd.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.optijd.lang.tr
import app.optijd.ui.look.Behind
import app.optijd.ui.look.Biome
import app.optijd.ui.look.Blend
import app.optijd.ui.look.Glyphs
import app.optijd.ui.look.LocalReveal
import app.optijd.ui.look.LocalStage
import app.optijd.ui.look.LocalStyle
import app.optijd.ui.look.Look
import app.optijd.ui.look.LookChoice
import app.optijd.ui.look.Looks
import app.optijd.ui.look.Minimal
import app.optijd.ui.look.Sky
import app.optijd.ui.look.Stage
import app.optijd.ui.look.rememberGallery
import app.optijd.ui.look.rememberStyle
import app.optijd.ui.look.rememberWallpaper
import app.optijd.ui.theme.StyleTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Instellingen → Uiterlijk: a small real screen of every look; what else there is to choose in it is right below. */
@Composable
fun LookPicker() {
    val reveal = LocalReveal.current
    val now = Looks.now
    fun choose(choice: LookChoice, at: Offset) {
        if (choice != now) reveal.switch(at) { Looks.choose(choice) }
    }
    var failed by remember { mutableStateOf(false) }
    val gallery = rememberGallery { photo ->
        failed = photo == null
        framing = photo
    }
    val phone = rememberWallpaper() != null
    // One small screen at a time: the phone has to learn all the ways of drawing, and the bar must unfold at once.
    var made by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        delay(120)
        while (made < Look.entries.size + maxOf(Blend.entries.size, Biome.entries.size)) {
            made++
            repeat(2) { withFrameNanos {} }
        }
    }
    ClearSlider()
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Look.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { look ->
                    val empty = look == Look.CUSTOM && now.photo == null && !(phone && now.behind == Behind.PHONE)
                    Tile(look.label, now.look == look, look.ordinal < made, now.copy(look = look), Modifier.weight(1f), empty = empty) { at -> if (empty) gallery() else choose(now.copy(look = look), at) }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    Unfold(now.takeIf { it.look == Look.MODERN }) { modern ->
        More(tr.colors) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(), Arrangement.spacedBy(10.dp)) {
                Blend.entries.forEach { b ->
                    Tile(b.label, modern.blend == b, Look.entries.size + b.ordinal < made, LookChoice(Look.MODERN, blend = b), Modifier.width(84.dp), 0.34f) { at -> choose(modern.copy(blend = b), at) }
                }
            }
        }
    }
    Unfold(now.takeIf { it.look == Look.GALAXY }) { galaxy ->
        More(tr.sky) {
            Row(Modifier.selectableGroup(), Arrangement.spacedBy(10.dp)) {
                Sky.entries.forEach { s ->
                    Tile(s.label, galaxy.sky == s, Look.entries.size + s.ordinal < made, LookChoice(Look.GALAXY, sky = s), Modifier.width(100.dp), 0.4f) { at -> choose(galaxy.copy(sky = s), at) }
                }
            }
        }
    }
    if (failed) Text(tr.photoFailed, Modifier.padding(top = 12.dp), MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    Unfold(now.takeIf { it.look == Look.CUSTOM }) { custom ->
        More(tr.sky) {
            if (phone) Row(Modifier.selectableGroup(), Arrangement.spacedBy(10.dp)) {
                Behind.entries.forEach { b ->
                    val empty = b == Behind.PHOTO && custom.photo == null
                    Tile(b.label, custom.behind == b, Look.entries.size + b.ordinal < made, custom.copy(behind = b), Modifier.width(100.dp), 0.4f, empty) { at -> if (empty) gallery() else choose(custom.copy(behind = b), at) }
                }
            }
            if (custom.photo != null) EdgeButton(gallery, Modifier.padding(top = if (phone) 8.dp else 0.dp)) { Text(tr.otherPhoto) }
        }
    }
    Unfold(now.takeIf { it.look == Look.MINIMAL }) { minimal ->
        More(tr.backdrop) {
            ShadeSlider(minimal.shade, { Looks.show(Looks.now.copy(shade = it)) }) { Looks.choose(Looks.now) }
            val like = (LocalStyle.current as? Minimal)?.level ?: 50 // off: it stays as it is now, until you slide
            SwitchRow(tr.likePhone, tr.likePhoneInfo, minimal.shade == null, Modifier.padding(top = 4.dp)) { on -> Looks.choose(minimal.copy(shade = if (on) null else like)) }
        }
    }
    Unfold(now.takeIf { it.look == Look.NATURE }) { nature ->
        More(tr.region) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(), Arrangement.spacedBy(10.dp)) {
                Biome.entries.forEach { b ->
                    Tile(b.label, nature.biome == b, Look.entries.size + b.ordinal < made, LookChoice(Look.NATURE, b), Modifier.width(84.dp), 0.34f) { at -> choose(nature.copy(biome = b, shuffle = false), at) }
                }
            }
            SwitchRow(tr.shuffle, tr.shuffleInfo, nature.shuffle, Modifier.padding(top = 8.dp)) { on -> choose(nature.copy(shuffle = on), Offset.Zero) }
        }
    }
}

/** How see-through the blocks are, in every look; all of them change along with your finger. */
@Composable
private fun ClearSlider() {
    val clear = Looks.clear
    val shown = clear ?: ((LocalStyle.current?.through ?: 0f) * 100).roundToInt()
    val c = MaterialTheme.colorScheme
    Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        val style = MaterialTheme.typography.bodyLarge
        Text(tr.glass, Modifier.weight(1f), autoSize = TextAutoSize.StepBased(10.sp, style.fontSize), maxLines = 1, style = style) // one long word
        if (clear != null) QuietButton({ Looks.see(null); Looks.keep() }) { Text(tr.glassReset) }
        Text("$shown%", Modifier.widthIn(min = 48.dp), style = MaterialTheme.typography.titleMedium, color = c.primary, textAlign = TextAlign.End)
    }
    Dial(shown.toFloat(), 0, 100f, Modifier.padding(bottom = 12.dp).semantics { contentDescription = tr.glass }, Looks::keep) { v -> v.roundToInt().let { if (it != shown) Looks.see(it) } }
}

/** What else there is to choose in the look you chose. */
@Composable
private fun More(title: String, content: @Composable () -> Unit) = Column(Modifier.padding(top = 18.dp)) {
    Text(title, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    content()
}

/** The background from black to white; the whole screen changes along with your finger. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShadeSlider(shade: Int?, onChange: (Int) -> Unit, onDone: () -> Unit) {
    val style = LocalStyle.current as? Minimal ?: return
    val state = rememberSliderState((shade ?: style.level).toFloat(), 0, 0f..100f)
    LaunchedEffect(shade) { if (shade == null) state.value = style.level.toFloat() }
    val ink = MaterialTheme.colorScheme.onSurface
    val paper = MaterialTheme.colorScheme.background
    Slider(
        state,
        { v ->
            state.value = v
            v.roundToInt().let { if (it != shade) onChange(it) }
        },
        Modifier.semantics { contentDescription = tr.backdrop },
        onValueChangeFinished = onDone,
        thumb = {
            Spacer(Modifier.size(32.dp).drawBehind {
                drawCircle(ink)
                drawCircle(paper, size.minDimension / 2 - 2.5.dp.toPx())
            })
        },
        track = {
            Spacer(Modifier.fillMaxWidth().height(32.dp).drawBehind {
                val h = 18.dp.toPx()
                val y = (size.height - h) / 2
                val round = CornerRadius(h / 2)
                drawRoundRect(Brush.horizontalGradient(listOf(Color.Black, Color.White)), Offset(0f, y), Size(size.width, h), round)
                drawRoundRect(ink.copy(alpha = 0.35f), Offset(0f, y), Size(size.width, h), round, Stroke(1.dp.toPx()))
            })
        },
    )
}

/** A look you can choose, shown as it is as soon as it is its turn to be [made]. [empty] = it needs a photo first. */
@Composable
private fun Tile(name: String, on: Boolean, made: Boolean, choice: LookChoice, modifier: Modifier, scale: Float = 0.42f, empty: Boolean = false, onClick: (Offset) -> Unit) {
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
            Alignment.Center,
        ) {
            if (empty) Box(Modifier.fillMaxSize().background(c.surfaceContainerHighest), Alignment.Center) { Icon(Ic.Add, tr.choosePhoto, Modifier.size(32.dp), tint = c.primary) }
            else Fade(made) { BoxWithConstraints { Preview(choice, minOf(scale, maxWidth / ROOM)) } }
        }
        Text(
            name, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelMedium, color = if (on) c.primary else c.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
    }
}

/** As wide as a [Preview] has to think it is, or its button does not fit: on a narrow phone it becomes a little smaller. */
private val ROOM = 246.dp

/** The main screen in the small, made of the same parts, so it always looks like the real thing. Stands still. */
@Composable
private fun Preview(choice: LookChoice, scale: Float) {
    val style = rememberStyle(choice, isSystemInDarkTheme())
    val density = LocalDensity.current
    val still = remember { Stage(9f, example = true) }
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
