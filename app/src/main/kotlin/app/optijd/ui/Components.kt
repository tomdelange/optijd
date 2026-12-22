package app.optijd.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.optijd.data.AppData

/** Change the saved data: pass a function from old to new (always applied to the latest state). */
typealias Edit = ((AppData) -> AppData) -> Unit

/** A scrolling screen with a big title, a back arrow when [onBack] is set, and [actions] on the right. */
@Composable
fun Screen(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        onBack?.let { IconButton(it, Modifier.padding(end = 4.dp)) { Icon(Ic.Back, "Terug") } }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        actions()
    }
    content()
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
    val body: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.padding(16.dp)) {
            title?.let { Text(it, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp)) }
            content()
        }
    }
    if (onClick != null) Card(onClick, modifier.fillMaxWidth(), colors = colors, content = body)
    else Card(modifier.fillMaxWidth(), colors = colors, content = body)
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
fun MinuteStepper(value: Int, onChange: (Int) -> Unit, title: String = "Minuten", step: Int = 5) {
    var typing by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        val unit = if (step == 1) "minuut" else "minuten"
        IconButton({ onChange((value - step).coerceAtLeast(0)) }, Modifier.size(40.dp)) { Icon(Ic.Remove, "$step $unit minder") }
        Text(
            "$value min",
            Modifier.clickable { typing = true }.widthIn(min = 56.dp).padding(vertical = 8.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
        )
        IconButton({ onChange(value + step) }, Modifier.size(40.dp)) { Icon(Ic.Add, "$step $unit meer") }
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
        dismissButton = { TextButton(onDismiss) { Text("Annuleren") } },
    )
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
fun ConfirmDialog(text: String, onDismiss: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    text = { Text(text) },
    confirmButton = { TextButton({ onConfirm(); onDismiss() }) { Text("Verwijderen") } },
    dismissButton = { TextButton(onDismiss) { Text("Annuleren") } },
)

/** Fold-out choice field; optional "+ new" entry, and per entry ✏ (edit) and a delete button (with confirmation). */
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
                        selected?.let(name) ?: "Kies…", Modifier.weight(1f),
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
                                onEdit?.let { IconButton({ open = false; it(item) }) { Icon(Ic.Edit, "Aanpassen") } }
                                onDelete?.let { IconButton({ open = false; deleting = item }) { Icon(Ic.Delete, "Verwijderen") } }
                            }
                        }
                    } else null,
                )
            }
            if (addLabel != null) {
                if (items.isNotEmpty()) HorizontalDivider()
                DropdownMenuItem(text = { Text(addLabel) }, leadingIcon = { Icon(Ic.Add, null) }, onClick = { open = false; onAdd() })
            }
        }
    }
    deleting?.let { item -> ConfirmDialog("${name(item)} verwijderen?", { deleting = null }) { onDelete?.invoke(item) } }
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
    val heights = remember { mutableMapOf<Any, Int>() }

    Column {
        items.forEach { item ->
            val k = keyOf(item)
            key(k) {
                val handle = Modifier.pointerInput(k) {
                    var order = emptyList<Any>() // local mirror, so fast drags never act on a stale list
                    detectDragGestures(
                        onDragStart = { order = current.map(keyOf); dragging = k; offset = 0f },
                        onDragEnd = { dragging = null; offset = 0f },
                        onDragCancel = { dragging = null; offset = 0f },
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
                        .graphicsLayer { translationY = if (lifted) offset else 0f },
                    shape = MaterialTheme.shapes.medium,
                    color = if (lifted) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent,
                    shadowElevation = if (lifted) 6.dp else 0.dp,
                ) { row(item, handle) }
            }
        }
    }
}
