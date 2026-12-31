package app.optijd.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import app.optijd.time.between
import app.optijd.ui.look.Den
import app.optijd.ui.look.LocalStage
import app.optijd.ui.look.LocalStyle
import app.optijd.ui.look.Looks
import app.optijd.ui.look.Pane
import app.optijd.ui.look.Press
import app.optijd.ui.look.Style
import app.optijd.ui.look.cloud
import app.optijd.ui.look.paint
import kotlin.math.abs
import kotlinx.coroutines.delay

// Everything you can tap or that holds something, once: what it does and how big it is. Standaard uses the parts of Material
// for it; every other look draws them itself (see Style).

/** A block of the page; tappable when [onClick] is set. With [crown] it is the one with your list. */
@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, crown: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val s = LocalStyle.current
    if (s == null) {
        val block = MaterialTheme.colorScheme.surfaceContainer
        val asIs by remember { derivedStateOf { Looks.clear == null } }
        val colors = CardDefaults.cardColors(if (asIs) block else Color.Transparent, contentColorFor(block))
        val shape = CardDefaults.shape
        val m = modifier.fillMaxWidth().then(if (asIs) Modifier else Modifier.drawBehind { drawOutline(shape.createOutline(size, layoutDirection, this), block, Pane.of(Looks.clear, 0f).body) })
        if (onClick != null) Card(onClick, m, colors = colors, content = content) else Card(m, colors = colors, content = content)
        return
    }
    val stage = LocalStage.current
    var at by remember { mutableStateOf(Offset.Zero) }
    CompositionLocalProvider(LocalContentColor provides s.colors.onSurface) {
        Column(
            modifier.fillMaxWidth().onGloballyPositioned { at = it.positionInRoot() }
                .drawBehind { s.run { panel(at, stage, Pane.of(Looks.clear, s.through)) } }
                .then(if (crown) Modifier.paint { s.run { crown(stage) } }.graphicsLayer() else Modifier) // the crown moves: the block and what is in it do not have to be drawn again
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .then(if (s.busy) Modifier.cloud(s.colors.surfaceContainer) { Looks.clear?.let { ((it - 55) / 45f).coerceAtLeast(0f) } ?: 0f } else Modifier),
            content = content,
        )
    }
}

/** Free space in a block, [room], in which a look can put something; null = no room now. */
@Composable
fun Modifier.guest(den: Den, room: DrawScope.() -> Rect?): Modifier {
    val s = LocalStyle.current ?: return this
    return drawWithContent {
        drawContent()
        room()?.let { s.run { guest(den, it) } }
    }
}

/** How much higher the look makes [den]. */
@Composable
fun space(den: Den): Dp = LocalStyle.current?.space(den) ?: 0.dp

/** The title of a block. */
@Composable
fun Heading(text: String, modifier: Modifier = Modifier) {
    val s = LocalStyle.current
    if (s == null) Text(text, modifier, style = MaterialTheme.typography.titleMedium) else s.Heading(text, modifier)
}

/** A field that opens something: a choice, a search. */
@Composable
fun Field(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val s = LocalStyle.current ?: return OutlinedCard(onClick, modifier, content = content)
    val touch = remember { MutableInteractionSource() }
    val press by pressOf(s, touch)
    CompositionLocalProvider(LocalContentColor provides s.colors.onSurface) {
        Column(
            modifier.drawBehind { s.run { field(press) } }.clickable(touch, null, onClick = onClick).layout { item, room ->
                val out = s.outdent.roundToPx()
                val placed = item.measure(room.offset(horizontal = out))
                layout(placed.width - out, placed.height) { placed.place(-out, 0) }
            },
            content = content,
        )
    }
}

@Composable
private fun pressOf(s: Style, touch: MutableInteractionSource): State<Float> {
    val down by touch.collectIsPressedAsState()
    return animateFloatAsState(if (down) 1f else 0f, if (s.snap || down) tween(if (s.snap) 0 else 80) else s.slide(), label = "druk")
}

@Composable
private fun StyleButton(s: Style, kind: Press, onClick: () -> Unit, modifier: Modifier, enabled: Boolean, padding: PaddingValues, content: @Composable RowScope.() -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val press by pressOf(s, touch)
    CompositionLocalProvider(LocalContentColor provides s.buttonInk(kind, enabled)) {
        ProvideTextStyle(MaterialTheme.typography.labelLarge) {
            Box(Modifier.clickable(touch, null, enabled, role = Role.Button, onClick = onClick).minimumInteractiveComponentSize().then(modifier), Alignment.Center, propagateMinConstraints = true) {
                Row(
                    Modifier.graphicsLayer { s.run { pressed(press) } }.drawBehind { s.run { button(kind, press, enabled) } }
                        .defaultMinSize(minHeight = if (kind == Press.QUIET) 36.dp else 42.dp).padding(padding),
                    Arrangement.Center, Alignment.CenterVertically, content,
                )
            }
        }
    }
}

/** The full button: "Klaar", "Bijwerken". */
@Composable
fun SolidButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val s = LocalStyle.current
    if (s == null) Button(onClick, modifier, enabled, content = content) else StyleButton(s, Press.SOLID, onClick, modifier, enabled, PaddingValues(horizontal = 22.dp), content)
}

@Composable
fun TonalButton(onClick: () -> Unit, modifier: Modifier = Modifier, padding: PaddingValues? = null, content: @Composable RowScope.() -> Unit) {
    val s = LocalStyle.current
    if (s == null) FilledTonalButton(onClick, ButtonDefaults.shapes(), modifier, contentPadding = padding ?: ButtonDefaults.ContentPadding, content = content)
    else StyleButton(s, Press.TONAL, onClick, modifier, true, padding ?: PaddingValues(horizontal = 22.dp), content)
}

@Composable
fun EdgeButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val tight = PaddingValues(horizontal = 12.dp)
    val s = LocalStyle.current
    if (s == null) OutlinedButton(onClick, modifier, enabled, contentPadding = tight, content = content) else StyleButton(s, Press.EDGE, onClick, modifier, enabled, tight, content)
}

/** A button of only text. */
@Composable
fun QuietButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val s = LocalStyle.current
    if (s == null) TextButton(onClick, modifier, enabled, content = content) else StyleButton(s, Press.QUIET, onClick, modifier, enabled, PaddingValues(horizontal = 12.dp), content)
}

/** An icon you tap; [plate] = next to the title of the page. */
@Composable
fun IconTap(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, plate: Boolean = false, content: @Composable () -> Unit) {
    val s = LocalStyle.current ?: return IconButton(onClick, modifier, enabled, content = content)
    val touch = remember { MutableInteractionSource() }
    val press by pressOf(s, touch)
    val ink = LocalContentColor.current
    CompositionLocalProvider(LocalContentColor provides if (enabled) ink else ink.copy(alpha = 0.3f)) {
        Box(Modifier.minimumInteractiveComponentSize().then(modifier).defaultMinSize(28.dp, 28.dp).then(if (plate) Modifier.size(44.dp) else Modifier).clickable(touch, null, enabled, role = Role.Button, onClick = onClick), Alignment.Center) {
            Box(Modifier.graphicsLayer { s.run { pressed(press * 2) } }.drawBehind { s.run { if (plate) plate(press) else spot(press) } }.size(if (plate) 44.dp else 36.dp), Alignment.Center) { content() }
        }
    }
}

private const val SCENE = 1100L // ms

/**
 * The button for the main thing to do. Standaard: a pill that gets squarer while you press it, a spinner when [busy]. The other
 * looks play their own little scene in it while [busy].
 */
@Composable
fun MainButton(onClick: () -> Unit, icon: ImageVector, text: String, modifier: Modifier = Modifier, enabled: Boolean = true, busy: Boolean = false) {
    val s = LocalStyle.current
    if (s == null) {
        Button(onClick, ButtonDefaults.shapes(), modifier.height(48.dp), enabled) {
            AnimatedContent(busy, transitionSpec = { swap() }, label = "bezig") {
                if (it) CircularProgressIndicator(Modifier.size(18.dp), LocalContentColor.current, strokeWidth = 2.dp)
                else Icon(icon, null, Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            RollText(text)
        }
        return
    }
    val touch = remember { MutableInteractionSource() }
    val press by pressOf(s, touch)
    val stage = LocalStage.current
    // An answer is often there at once. The list does not wait for the scene; the scene plays on for a moment, while the page goes up to the list.
    var playing by remember { mutableStateOf(false) }
    val scene = busy || playing
    val doing = remember(scene) { text } // what it said when it began
    LaunchedEffect(busy) {
        if (busy) playing = true
        else if (playing) {
            delay(SCENE)
            playing = false
        }
    }
    CompositionLocalProvider(LocalContentColor provides s.buttonInk(Press.MAIN, enabled)) {
        Box(
            modifier.height(s.mainHeight).clickable(touch, null, enabled, role = Role.Button, onClick = onClick)
                .graphicsLayer { s.run { pressed(press) } }.drawBehind { s.run { main(stage, press, enabled) } },
            Alignment.Center,
        ) {
            // Both as large as the button: only their colours change, nothing grows.
            AnimatedContent(text.takeUnless { scene }, Modifier.fillMaxWidth().fillMaxHeight(), { fadeIn(tween(140)) togetherWith fadeOut(tween(160)) }, Alignment.Center, "bezig") {
                if (it == null) Box(Modifier.fillMaxWidth().fillMaxHeight().clearAndSetSemantics { contentDescription = text }, Alignment.Center) { s.Busy(doing, stage) }
                else Row(Modifier.fillMaxWidth().fillMaxHeight(), Arrangement.Center, Alignment.CenterVertically) { s.run { MainLabel(icon, it) } }
            }
        }
    }
}

/** A chip you choose; its colour fades in and out. */
@Composable
fun PickChip(selected: Boolean, onClick: () -> Unit, text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val on by animateFloatAsState(if (selected) 1f else 0f, LocalStyle.current?.fade() ?: tween(180), label = "gekozen")
    val s = LocalStyle.current
    if (s != null) return StyleChip(s, { on }, onClick, text, modifier, icon, null, selected)
    val c = MaterialTheme.colorScheme
    val back = c.secondaryContainer.copy(alpha = on)
    val front = lerp(c.onSurfaceVariant, c.onSecondaryContainer, on)
    val edge = c.outlineVariant.copy(alpha = 1 - on)
    FilterChip(
        selected, onClick, { Text(text) }, modifier,
        leadingIcon = icon?.let { { Icon(it, null, Modifier.size(18.dp)) } },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = back, labelColor = front, iconColor = front,
            selectedContainerColor = back, selectedLabelColor = front, selectedLeadingIconColor = front,
        ),
        border = BorderStroke(1.dp, edge),
    )
}

/** A chip that does something; [about] = what the icon says for who can't see it. */
@Composable
fun ActionChip(onClick: () -> Unit, text: String, icon: ImageVector, modifier: Modifier = Modifier, about: String? = null) {
    val s = LocalStyle.current
    if (s == null) AssistChip(onClick, { Text(text) }, modifier, leadingIcon = { Icon(icon, about, Modifier.size(18.dp)) })
    else StyleChip(s, { 0f }, onClick, text, modifier, icon, about, null)
}

@Composable
private fun StyleChip(s: Style, on: () -> Float, onClick: () -> Unit, text: String, modifier: Modifier, icon: ImageVector?, about: String?, selected: Boolean?) {
    val touch = remember { MutableInteractionSource() }
    val press by pressOf(s, touch)
    val tap = if (selected != null) Modifier.selectable(selected, touch, null, role = Role.Checkbox, onClick = onClick) else Modifier.clickable(touch, null, role = Role.Button, onClick = onClick)
    val ink = lerp(s.chipInk(false), s.chipInk(true), on())
    Box(modifier.then(tap).minimumInteractiveComponentSize(), Alignment.Center) {
        Row(
            Modifier.graphicsLayer { s.run { pressed(press) } }.drawBehind { s.run { if (selected == null) action(press) else chip(on(), press) } }.height(s.chipHeight).padding(horizontal = if (selected == null) s.actionPad else s.chipPad),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null && (s.chipIcons || about != null)) Icon(icon, about, Modifier.padding(end = 6.dp).size(18.dp), tint = ink)
            Text(text, style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1)
        }
    }
}

/** On or off; the row it is in does the tapping. */
@Composable
fun Toggle(on: Boolean, enabled: Boolean = true) {
    val s = LocalStyle.current ?: return Switch(on, null, enabled = enabled)
    val move = updateTransition(on, "knop")
    val from by move.animateFloat({ if (targetState) spring(0.9f, 350f) else spring(0.9f, 1100f) }, "links") { if (it) 1f else 0f }
    val to by move.animateFloat({ if (targetState) spring(0.9f, 1100f) else spring(0.9f, 350f) }, "rechts") { if (it) 1f else 0f }
    val color by animateFloatAsState(if (on) 1f else 0f, s.fade(), label = "kleur")
    Spacer(Modifier.size(s.toggle).alpha(if (enabled) 1f else 0.4f).drawBehind { s.run { toggle(from.coerceIn(0f, 1f), to.coerceIn(0f, 1f), color, enabled) } })
}

@Composable
fun Radio(on: Boolean) {
    val s = LocalStyle.current ?: return RadioButton(on, null)
    val p by animateFloatAsState(if (on) 1f else 0f, s.slide(), label = "keuze")
    Spacer(Modifier.size(22.dp).drawBehind { s.run { radio(p) } })
}

/** How far something is ([progress] 0 … 1), or just that it is busy (null). */
@Composable
fun Bar(modifier: Modifier = Modifier, height: Dp = 4.dp, progress: (() -> Float)? = null) {
    val s = LocalStyle.current
    if (s == null) return if (progress == null) LinearProgressIndicator(modifier) else LinearProgressIndicator(progress, modifier)
    val stage = LocalStage.current
    Spacer(
        modifier.semantics { progressBarRangeInfo = progress?.let { ProgressBarRangeInfo(it(), 0f..1f) } ?: ProgressBarRangeInfo.Indeterminate }
            .height(height).drawBehind { s.run { bar(progress?.invoke(), stage.t) } },
    )
}

/** 0 … [max] with [stops] places to stop in between, which you see unless [dots] is off; [onDone] = you let go. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Dial(value: Float, stops: Int, max: Float, modifier: Modifier = Modifier, onDone: () -> Unit = {}, dots: Boolean = true, onChange: (Float) -> Unit) {
    val s = LocalStyle.current
    val state = rememberSliderState(value, stops, 0f..max)
    LaunchedEffect(value) { if (abs(state.value - value) > max / 150) state.value = value } // changed by something else than your finger
    val move = { v: Float ->
        state.value = v
        onChange(v)
    }
    if (s == null) {
        val c = SliderDefaults.colors()
        return Slider(state, move, modifier, onValueChangeFinished = onDone, colors = if (dots) c else c.copy(activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent))
    }
    val jump by animateFloatAsState(state.value / max, s.slide(), label = "schuif")
    val at = if (stops > 0) jump else state.value / max // without stops it is right under your finger
    Slider(
        state, move, modifier, onValueChangeFinished = onDone,
        thumb = { Spacer(Modifier.size(28.dp)) },
        track = { Spacer(Modifier.fillMaxWidth().height(28.dp).drawBehind { s.run { slider(at.coerceIn(0f, 1f), if (dots) stops else 0) } }) },
    )
}

/**
 * One of [options]: the coloured part slides to your choice. Its front edge is quicker than its back edge, so it stretches on
 * the way, and the label colours fade along.
 */
@Composable
internal fun <T> StyleSwitch(s: Style, options: List<T>, selected: T, onSelect: (T) -> Unit, label: (T) -> String, icon: (T) -> ImageVector, modifier: Modifier) {
    val at = updateTransition(options.indexOf(selected).coerceAtLeast(0), "keuze")
    val left by at.animateFloat({ spring(0.9f, if (targetState > initialState) 350f else 1100f) }, "links") { it.toFloat() }
    val right by at.animateFloat({ spring(0.9f, if (targetState > initialState) 1100f else 350f) }, "rechts") { it + 1f }
    Row(modifier.fillMaxWidth().height(46.dp).selectableGroup().drawBehind { s.run { segments(options.size, left.coerceIn(0f, options.size - 1f), right.coerceIn(1f, options.size.toFloat())) } }) {
        options.forEachIndexed { i, option ->
            val p by at.animateFloat({ tween(180) }, "kleur") { if (it == i) 1f else 0f }
            val color = lerp(s.segmentInk(false), s.segmentInk(true), p)
            Row(
                Modifier.weight(1f).fillMaxHeight().clip(CircleShape).selectable(option == selected, null, null, role = Role.RadioButton) { onSelect(option) },
                Arrangement.Center, Alignment.CenterVertically,
            ) {
                if (s.chipIcons) Icon(icon(option), null, Modifier.padding(end = 8.dp).size(18.dp), tint = color)
                Text(label(option), style = MaterialTheme.typography.labelLarge, color = color, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun Menu(open: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val s = LocalStyle.current ?: return DropdownMenu(open, onDismiss, content = content)
    DropdownMenu(open, onDismiss, s.frame(s.shapes.small), shape = s.shapes.small, containerColor = s.colors.surfaceContainerHigh, content = content)
}

@Composable
fun Popup(
    onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit, dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null, text: @Composable (() -> Unit)? = null,
) = AlertDialog(onDismissRequest, confirmButton, LocalStyle.current?.run { frame(shapes.extraLarge) } ?: Modifier, dismissButton, title = title, text = text)

/** The big title of a page. */
@Composable
internal fun PageTitle(text: String, main: Boolean, modifier: Modifier) {
    val s = LocalStyle.current
    if (s == null) Text(text, modifier, style = MaterialTheme.typography.headlineMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
    else Box(modifier) { s.Title(text, main && text.length < 10, Modifier.semantics { heading() }) } // only the name of the app is that big
}
