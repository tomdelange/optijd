package app.optijd.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.optijd.data.AppData
import app.optijd.lang.tr
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Change the saved data: pass a function from old to new (always applied to the latest state). */
typealias Edit = ((AppData) -> AppData) -> Unit

/** A scrolling screen with a big title, a back arrow when [onBack] is set, and [actions] on the right. */
@Composable
fun Screen(
    title: String,
    onBack: (() -> Unit)? = null,
    scroll: ScrollState = rememberScrollState(),
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val fluid = remember(scroll) { Fluid(scroll) }
    LaunchedEffect(fluid) { fluid.follow() }
    CompositionLocalProvider(LocalFluid provides fluid) {
        Column(
            Modifier.fillMaxSize().touches(fluid).verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fluidBlock(), verticalAlignment = Alignment.CenterVertically) {
                onBack?.let { IconButton(it, Modifier.padding(end = 4.dp)) { Icon(Ic.Back, tr.back) } }
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                actions()
            }
            content()
        }
    }
}

/** A rounded block with optional title, used for every section; tappable when [onClick] is set. */
@Composable
fun Section(
    modifier: Modifier = Modifier,
    title: String? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    val area = remember { Area() }
    val body: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.padding(16.dp)) {
            title?.let { Text(it, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp)) }
            CompositionLocalProvider(LocalArea provides area) { content() }
        }
    }
    val m = Modifier.fluidBlock(area).then(modifier).fillMaxWidth()
    if (onClick != null) Card(onClick, m, colors = colors, content = body)
    else Card(m, colors = colors, content = body)
}

/**
 * A [Section] of which you only see the title, until you tap it: the arrow turns down and [content] unfolds. The bar has no
 * ripple. What unfolds below the edge of the screen comes into view, as far as the title can stay in sight.
 */
@Composable
fun FoldSection(title: String, scroll: ScrollState, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 90f else 0f, spring(Spring.DampingRatioNoBouncy, 700f), label = "pijl")
    val scope = rememberCoroutineScope()
    val area = remember { Area() }
    var bottom by remember { mutableFloatStateOf(0f) }
    val edge = with(LocalDensity.current) { 12.dp.toPx() }
    fun tap() {
        open = !open
        if (open) scope.launch {
            withTimeoutOrNull(700) {
                snapshotFlow { bottom }.collect { scroll.scrollTo(minOf(it + edge - scroll.viewportSize, area.top - edge).roundToInt().coerceAtLeast(scroll.value)) }
            }
        }
    }
    Card(
        Modifier.fluidBlock(area).onPlaced { bottom = area.top + it.size.height }.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(null, indication = null, role = Role.Button, onClick = ::tap)
                .semantics { stateDescription = if (open) tr.expanded else tr.collapsed }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Icon(Ic.Right, null, Modifier.graphicsLayer { rotationZ = turn }, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Unfold(Unit.takeIf { open }) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                CompositionLocalProvider(LocalArea provides area) { content() }
            }
        }
    }
}

/** The button for the main thing to do: a pill that gets squarer while you press it; a spinner when [busy]. */
@Composable
fun MainButton(onClick: () -> Unit, icon: ImageVector, text: String, modifier: Modifier = Modifier, enabled: Boolean = true, busy: Boolean = false) =
    Button(onClick, ButtonDefaults.shapes(), modifier, enabled) {
        AnimatedContent(busy, transitionSpec = { swap() }, label = "bezig") {
            if (it) CircularProgressIndicator(Modifier.size(18.dp), LocalContentColor.current, strokeWidth = 2.dp)
            else Icon(icon, null, Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        RollText(text)
    }

/** A chip you choose; its colour fades in and out. */
@Composable
fun PickChip(selected: Boolean, onClick: () -> Unit, text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val c = MaterialTheme.colorScheme
    val on by animateFloatAsState(if (selected) 1f else 0f, tween(180), label = "gekozen")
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

/** Label on the left, − n min + on the right. */
@Composable
fun StepperRow(label: String, value: Int, step: Int = 5, onChange: (Int) -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        MinuteStepper(value, onChange, title = label, step = step)
    }

/** − 25 min +  : each tap 5 min; tap the number to type it. */
@Composable
fun MinuteStepper(value: Int, onChange: (Int) -> Unit, title: String = tr.minutes, step: Int = 5) {
    var typing by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton({ onChange((value - step).coerceAtLeast(0)) }, Modifier.size(40.dp)) { Icon(Ic.Remove, tr.less(step)) }
        Text(
            "$value min",
            Modifier.clickable { typing = true }.widthIn(min = 56.dp).padding(vertical = 8.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
        )
        IconButton({ onChange(value + step) }, Modifier.size(40.dp)) { Icon(Ic.Add, tr.more(step)) }
    }
    if (typing) NumberDialog(title, value, { typing = false }) { onChange(it); typing = false }
}

@Composable
fun NumberDialog(title: String, initial: Int, onDismiss: () -> Unit, onDone: (Int) -> Unit) =
    InputDialog(title, initial.toString(), onDismiss, number = true) { it.toIntOrNull()?.let(onDone) }

@Composable
fun TextDialog(title: String, initial: String, onDismiss: () -> Unit, onDone: (String) -> Unit) =
    InputDialog(title, initial, onDismiss) { it.trim().takeIf(String::isNotEmpty)?.let(onDone) }

@Composable
private fun InputDialog(title: String, initial: String, onDismiss: () -> Unit, number: Boolean = false, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                text,
                { text = if (number) it.filter(Char::isDigit).take(3) else it },
                Modifier.focusRequester(focus),
                singleLine = true,
                suffix = if (number) ({ Text("min") }) else null,
                keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text),
            )
        },
        confirmButton = { TextButton({ onDone(text) }) { Text("OK") } },
        dismissButton = { TextButton(onDismiss) { Text(tr.cancel) } },
    )
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
fun ConfirmDialog(text: String, onDismiss: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    text = { Text(text) },
    confirmButton = { TextButton({ onConfirm(); onDismiss() }) { Text(tr.delete) } },
    dismissButton = { TextButton(onDismiss) { Text(tr.cancel) } },
)

/** Fold-out choice field; optional search entry ([onSearch]) and "+ new" entry, and per entry ✏ (edit) and a delete button (with confirmation). */
@Composable
fun <T> Picker(
    label: String,
    items: List<T>,
    selected: T?,
    name: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    addLabel: String? = null,
    onAdd: () -> Unit = {},
    onDelete: ((T) -> Unit)? = null,
    canDelete: (T) -> Boolean = { true },
    icon: (T) -> ImageVector? = { null },
    onEdit: ((T) -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
) {
    var open by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<T?>(null) }
    Box(modifier) {
        OutlinedCard({ open = true }, Modifier.fillMaxWidth()) {
            Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    selected?.let(icon)?.let { Icon(it, null, Modifier.padding(end = 6.dp).size(18.dp), tint = MaterialTheme.colorScheme.primary) }
                    Text(
                        selected?.let(name) ?: tr.choose, Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Ic.DropDown, null)
                }
            }
        }
        DropdownMenu(open, { open = false }) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(name(item)) },
                    onClick = { onSelect(item); open = false },
                    leadingIcon = icon(item)?.let { { Icon(it, null) } },
                    trailingIcon = if (canDelete(item) && (onEdit != null || onDelete != null)) {
                        {
                            Row {
                                onEdit?.let { IconButton({ open = false; it(item) }) { Icon(Ic.Edit, tr.adjust) } }
                                onDelete?.let { IconButton({ open = false; deleting = item }) { Icon(Ic.Delete, tr.delete) } }
                            }
                        }
                    } else null,
                )
            }
            if ((addLabel != null || onSearch != null) && items.isNotEmpty()) HorizontalDivider()
            onSearch?.let { DropdownMenuItem(text = { Text(tr.searchAddress) }, leadingIcon = { Icon(Ic.Search, null) }, onClick = { open = false; it() }) }
            if (addLabel != null) {
                DropdownMenuItem(text = { Text(addLabel) }, leadingIcon = { Icon(Ic.Add, null) }, onClick = { open = false; onAdd() })
            }
        }
    }
    deleting?.let { item -> ConfirmDialog(tr.deleteAsk(name(item)), { deleting = null }) { onDelete?.invoke(item) } }
}

/**
 * Column whose rows can be dragged by a handle. [row] gets the item and the Modifier to put on its
 * drag handle. Short lists only (templates), so no lazy list needed.
 */
@Composable
fun <T> ReorderColumn(
    items: List<T>,
    keyOf: (T) -> Any,
    onMove: (from: Int, to: Int) -> Unit,
    row: @Composable (item: T, handle: Modifier) -> Unit,
) {
    val current by rememberUpdatedState(items)
    val move by rememberUpdatedState(onMove)
    var dragging by remember { mutableStateOf<Any?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val heights = remember { mutableMapOf<Any, Int>() }

    Column {
        items.forEach { item ->
            val k = keyOf(item)
            key(k) {
                val slide = remember { Slide() }
                val drop = {
                    slide.from(offset, scope) // lands softly from where you let go
                    dragging = null
                    offset = 0f
                }
                val handle = Modifier.pointerInput(k) {
                    var order = emptyList<Any>() // local mirror, so fast drags never act on a stale list
                    detectDragGestures(
                        onDragStart = { order = current.map(keyOf); dragging = k; offset = 0f },
                        onDragEnd = drop,
                        onDragCancel = drop,
                    ) { change, amount ->
                        change.consume()
                        offset += amount.y
                        val i = order.indexOf(k)
                        val below = order.getOrNull(i + 1)?.let(heights::get)
                        val above = order.getOrNull(i - 1)?.let(heights::get)
                        val to = when {
                            below != null && offset > below / 2f -> { offset -= below; i + 1 }
                            above != null && offset < -above / 2f -> { offset += above; i - 1 }
                            else -> return@detectDragGestures
                        }
                        order = order.toMutableList().apply { add(to, removeAt(i)) }
                        move(i, to)
                    }
                }
                val lifted = dragging == k
                Surface(
                    Modifier
                        .onSizeChanged { heights[k] = it.height }
                        .zIndex(if (lifted) 1f else 0f)
                        .onPlaced { slide.placed(it.positionInParent().y, scope, jump = dragging == k) }
                        .graphicsLayer { translationY = if (dragging == k) offset else slide.shift },
                    shape = MaterialTheme.shapes.medium,
                    color = if (lifted) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent,
                    shadowElevation = if (lifted) 6.dp else 0.dp,
                ) { row(item, handle) }
            }
        }
    }
}

/** Lets a row slide to its new place in the list instead of jumping there. */
private class Slide {
    private val at = Animatable(0f)
    private var place by mutableFloatStateOf(Float.NaN)

    val shift get() = if (place.isNaN()) 0f else at.value - place

    fun placed(y: Float, scope: CoroutineScope, jump: Boolean) {
        if (y == place) return
        val first = place.isNaN()
        place = y
        scope.launch(start = CoroutineStart.UNDISPATCHED) { if (first || jump) at.snapTo(y) else at.animateTo(y, spring(0.85f, 600f)) }
    }

    fun from(offset: Float, scope: CoroutineScope) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            at.snapTo(place + offset)
            at.animateTo(place, spring(0.85f, 600f))
        }
    }
}
