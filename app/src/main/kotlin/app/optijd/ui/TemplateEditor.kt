package app.optijd.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.optijd.data.AppData
import app.optijd.data.Store
import app.optijd.data.moved
import app.optijd.model.Step
import app.optijd.model.Template

/**
 * The ✏ mode of the list block. Chips switch routines, "Nieuw" makes a copy; tap the name to rename it.
 * Steps: drag ≡, 🔔 for an alarm when the step starts, − / + per minute, tap a name to rename, ✕ to remove. Extra alarms
 * hang under their step and move along with it; they take no time. Every change is saved in the
 * routine, and the current list follows straight away.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemplateEditor(data: AppData, edit: Edit) {
    val t = data.template
    var dialog by remember { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf<Step?>(null) }
    val faint = MaterialTheme.colorScheme.onSurfaceVariant
    // editTemplate starts from the latest stored version, so quick drags never work on an outdated list.
    fun change(f: (Template) -> Template) = t?.let { cur -> edit { it.editTemplate(cur.id, f) } }
    fun editSteps(f: (List<Step>) -> List<Step>) = change { it.copy(steps = f(it.steps)) }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        data.templates.forEach { x -> PickChip(x.id == t?.id, { edit { it.useTemplate(x.id) } }, x.name) }
        AssistChip({ dialog = "new" }, { Text("Nieuw") }, leadingIcon = { Icon(Ic.Add, null, Modifier.size(18.dp)) })
    }
    if (t != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clickable { dialog = "rename" }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Icon(Ic.Edit, "Naam wijzigen", Modifier.padding(start = 8.dp).size(16.dp), tint = faint)
            }
            if (data.templates.size > 1) IconButton({ dialog = "delete" }) { Icon(Ic.Delete, "Sjabloon verwijderen", tint = faint) }
        }
        ReorderColumn(t.steps, Step::id, { from, to -> editSteps { it.moved(from, to) } }) { step, handle -> Column {
            fun set(f: (Step) -> Step) = editSteps { s -> s.map { if (it.id == step.id) f(it) else it } }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.Drag, "Slepen", handle.size(28.dp, 40.dp).padding(horizontal = 2.dp), tint = faint)
                BellButton(step.bell, step.name) { on -> set { it.copy(bell = on) } }
                Text(step.name, Modifier.weight(1f).clickable { renaming = step }.padding(start = 4.dp, top = 12.dp, bottom = 12.dp), style = MaterialTheme.typography.bodyLarge)
                MinuteStepper(step.minutes, { m -> set { it.copy(minutes = m) } }, title = step.name, step = 1)
                if (t.steps.size > 1) IconButton({ editSteps { s -> s.filterNot { it.id == step.id } } }, Modifier.size(32.dp)) {
                    Icon(Ic.Close, "Stap verwijderen", Modifier.size(20.dp), tint = faint)
                } else Spacer(Modifier.size(32.dp))
            }
            step.extra.forEachIndexed { i, after ->
                Row(Modifier.fillMaxWidth().padding(start = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Ic.Bell, null, Modifier.size(36.dp).padding(9.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("wekker na", Modifier.weight(1f).padding(start = 4.dp), style = MaterialTheme.typography.bodyMedium, color = faint)
                    MinuteStepper(after, { m -> set { it.copy(extra = it.extra.mapIndexed { n, x -> if (n == i) maxOf(m, 1) else x }) } }, title = "Wekker na ${step.name}", step = 1)
                    IconButton({ set { it.copy(extra = it.extra.filterIndexed { n, _ -> n != i }) } }, Modifier.size(32.dp)) {
                        Icon(Ic.Close, "Extra wekker verwijderen", Modifier.size(20.dp), tint = faint)
                    }
                }
            }
        } }
        FlowRow {
            AddButton("Stap toevoegen") { dialog = "add" }
            AddButton("Wekker toevoegen", Ic.Bell) { dialog = "alarm" }
        }
        Text(
            "Totaal ${t.steps.sumOf { it.minutes }} min. De minuten zijn de tijd tot de volgende stap; na de laatste stap vertrek je. Wekkers tellen niet mee.",
            style = MaterialTheme.typography.bodySmall, color = faint,
        )
    }

    val close = { dialog = null }
    when (dialog) {
        "new" -> TextDialog("Naam van het nieuwe sjabloon", data.copyName(t?.name ?: "Ochtend"), close) { name -> edit { it.copyTemplate(name) }; close() }
        "rename" -> if (t != null) TextDialog("Naam van het sjabloon", t.name, close) { name -> change { it.copy(name = name) }; close() }
        "delete" -> if (t != null) ConfirmDialog("${t.name} verwijderen?", close) { edit { it.withoutTemplate(t.id) } }
        "alarm" -> if (t != null) AlarmDialog(t.steps, close) { id, after ->
            editSteps { s -> s.map { if (it.id != id) it else if (after == 0) it.copy(bell = true) else it.copy(extra = (it.extra + after).distinct().sorted()) } }
        }
        "add" -> TextDialog("Nieuwe stap", "", close) { name -> editSteps { it + Step(Store.newId(), name, 10) }; close() }
    }
    renaming?.let { s ->
        TextDialog("Naam van de stap", s.name, { renaming = null }) { name ->
            editSteps { steps -> steps.map { if (it.id == s.id) it.copy(name = name) else it } }
            renaming = null
        }
    }
}

/** 🔔 on = an alarm when this step starts: it lights up in the colour of your theme. */
@Composable
private fun BellButton(on: Boolean, step: String, onChange: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    val back by animateColorAsState(if (on) c.primaryContainer else c.primaryContainer.copy(alpha = 0f), label = "bel")
    val front by animateColorAsState(if (on) c.primary else c.onSurfaceVariant, label = "bel")
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(back).toggleable(on, role = Role.Switch, onValueChange = onChange),
        contentAlignment = Alignment.Center,
    ) { Icon(if (on) Ic.Bell else Ic.BellOff, "Wekker bij $step", Modifier.size(20.dp), tint = front) }
}

/** An alarm without a step of its own: so many minutes after the start of a step you choose. Starts 10 minutes after the last one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlarmDialog(steps: List<Step>, onDismiss: () -> Unit, onAdd: (step: Long, after: Int) -> Unit) {
    fun next(s: Step?) = (s?.extra?.maxOrNull() ?: 0) + 10
    var step by remember { mutableStateOf(steps.lastOrNull { it.extra.isNotEmpty() } ?: steps.find { it.bell } ?: steps.firstOrNull()) }
    var after by remember { mutableIntStateOf(next(step)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Wekker toevoegen") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    steps.forEach { s -> PickChip(s.id == step?.id, { step = s; after = next(s) }, s.name) }
                }
                StepperRow("Na het begin", after) { after = it }
                Text(
                    "Gaat af $after min nadat ${step?.name ?: "de stap"} begint. Je lijstje wordt er niet langer van.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton({ step?.let { onAdd(it.id, after) }; onDismiss() }, enabled = step != null) { Text("Toevoegen") } },
        dismissButton = { TextButton(onDismiss) { Text("Annuleren") } },
    )
}
