package app.optijd.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.optijd.data.AppData
import app.optijd.data.Store
import app.optijd.data.moved
import app.optijd.model.Step
import app.optijd.model.Template

/**
 * The ✏ mode of the list block. Chips switch routines, "Nieuw" makes a copy; tap the name to rename it.
 * Steps: drag ≡, − / + per minute, tap a name to rename, ✕ to remove. Every change is saved in the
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
        data.templates.forEach { x -> FilterChip(x.id == t?.id, { edit { it.useTemplate(x.id) } }, { Text(x.name) }) }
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
        ReorderColumn(t.steps, Step::id, { from, to -> editSteps { it.moved(from, to) } }) { step, handle ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.Drag, "Slepen", handle.size(40.dp).padding(8.dp), tint = faint)
                Text(step.name, Modifier.weight(1f).clickable { renaming = step }.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyLarge)
                MinuteStepper(step.minutes, { m -> editSteps { s -> s.map { if (it.id == step.id) it.copy(minutes = m) else it } } }, title = step.name, step = 1)
                if (t.steps.size > 1) IconButton({ editSteps { s -> s.filterNot { it.id == step.id } } }, Modifier.size(40.dp)) {
                    Icon(Ic.Close, "Stap verwijderen", Modifier.size(20.dp), tint = faint)
                } else Spacer(Modifier.size(40.dp))
            }
        }
        AddButton("Stap toevoegen") { dialog = "add" }
        Text(
            "Totaal ${t.steps.sumOf { it.minutes }} min. De minuten zijn de tijd tot de volgende stap; na de laatste stap vertrek je.",
            style = MaterialTheme.typography.bodySmall, color = faint,
        )
    }

    val close = { dialog = null }
    when (dialog) {
        "new" -> TextDialog("Naam van het nieuwe sjabloon", data.copyName(t?.name ?: "Ochtend"), close) { name -> edit { it.copyTemplate(name) }; close() }
        "rename" -> if (t != null) TextDialog("Naam van het sjabloon", t.name, close) { name -> change { it.copy(name = name) }; close() }
        "delete" -> if (t != null) ConfirmDialog("${t.name} verwijderen?", close) { edit { it.withoutTemplate(t.id) } }
        "add" -> TextDialog("Nieuwe stap", "", close) { name -> editSteps { it + Step(Store.newId(), name, 10) }; close() }
    }
    renaming?.let { s ->
        TextDialog("Naam van de stap", s.name, { renaming = null }) { name ->
            editSteps { steps -> steps.map { if (it.id == s.id) it.copy(name = name) else it } }
            renaming = null
        }
    }
}
