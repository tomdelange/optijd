package app.optijd.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.optijd.data.AppData
import app.optijd.data.Store
import app.optijd.data.moved
import app.optijd.model.Step
import app.optijd.model.Template

/** All routines; tap one to edit it. */
@Composable
fun TemplatesScreen(data: AppData, edit: Edit) {
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var naming by remember { mutableStateOf(false) }
    val open = data.templates.find { it.id == openId }
    if (open != null) return TemplateEditor(open, edit) { openId = null }

    Screen("Sjablonen") {
        data.templates.forEach { t ->
            Section(onClick = { openId = t.id }) {
                Text(t.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${t.steps.size} stappen · ${t.steps.sumOf { it.minutes }} min · ${t.steps.joinToString(" → ") { it.name }}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        AddButton("Nieuw sjabloon") { naming = true }
    }
    if (naming) TextDialog("Naam van het sjabloon", "", { naming = false }) { name ->
        val t = Template(Store.newId(), name, listOf(Step(Store.newId(), "Opstaan", 20)))
        edit { it.withTemplate(t) }
        naming = false
        openId = t.id
    }
}

/** Drag ≡ to reorder, − / + for minutes, tap a name to rename it. */
@Composable
private fun TemplateEditor(t: Template, edit: Edit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var dialog by remember { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf<Step?>(null) }
    // Always edit the latest stored version, so quick drags never work on an outdated list.
    fun editSteps(change: (List<Step>) -> List<Step>) = edit { d ->
        d.templates.find { it.id == t.id }?.let { cur -> d.withTemplate(cur.copy(steps = change(cur.steps))) } ?: d
    }

    Screen(t.name, onBack) {
        Text(
            "Totaal ${t.steps.sumOf { it.minutes }} min. De minuten zijn de tijd tot de volgende stap; na de laatste stap vertrek je.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Section {
            ReorderColumn(t.steps, Step::id, { from, to -> editSteps { it.moved(from, to) } }) { step, handle ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Ic.Drag, "Slepen", handle.padding(end = 4.dp).size(40.dp).padding(8.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(step.name, Modifier.weight(1f).clickable { renaming = step }.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyLarge)
                    MinuteStepper(step.minutes, { m -> editSteps { s -> s.map { if (it.id == step.id) it.copy(minutes = m) else it } } }, title = step.name)
                    IconButton({ editSteps { s -> s.filterNot { it.id == step.id } } }, Modifier.size(40.dp)) {
                        Icon(Ic.Delete, "Stap verwijderen", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            AddButton("Stap toevoegen") { dialog = "add" }
        }
        Row {
            TextButton({ dialog = "rename" }) { Text("Naam wijzigen") }
            TextButtonDanger("Sjabloon verwijderen") { dialog = "delete" }
        }
    }

    val close = { dialog = null }
    when (dialog) {
        "add" -> TextDialog("Nieuwe stap", "", close) { name -> editSteps { it + Step(Store.newId(), name, 10) }; close() }
        "rename" -> TextDialog("Naam van het sjabloon", t.name, close) { name -> edit { it.withTemplate(t.copy(name = name)) }; close() }
        "delete" -> ConfirmDialog("${t.name} verwijderen?", close) { edit { it.withoutTemplate(t.id) }; onBack() }
    }
    renaming?.let { s ->
        TextDialog("Naam van de stap", s.name, { renaming = null }) { name ->
            editSteps { steps -> steps.map { if (it.id == s.id) it.copy(name = name) else it } }
            renaming = null
        }
    }
}

@Composable
private fun TextButtonDanger(label: String, onClick: () -> Unit) =
    TextButton(onClick) { Text(label, color = MaterialTheme.colorScheme.error) }
