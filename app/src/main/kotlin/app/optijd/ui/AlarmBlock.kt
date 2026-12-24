package app.optijd.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.optijd.engine.active
import app.optijd.engine.alarmsFor
import app.optijd.engine.belongsTo
import app.optijd.engine.chimes
import app.optijd.engine.follow
import app.optijd.engine.ownChimes
import app.optijd.engine.replacedBy
import app.optijd.engine.rings
import app.optijd.model.AlarmSet
import app.optijd.model.Plan
import app.optijd.model.PlanInput
import app.optijd.model.Ring
import app.optijd.system.Ringer
import app.optijd.system.clocks
import app.optijd.system.mayFillScreen
import app.optijd.system.mayNotify
import app.optijd.system.mayRing
import app.optijd.system.notifyPermission
import app.optijd.system.openNotifySettings
import java.time.LocalDateTime
import kotlinx.coroutines.launch

/** Under the list: its alarms (and [chimes], when they are switched on) with one switch. Alarms of other lists that are still on are under it, so you can switch them off. */
@Composable
fun AlarmBlock(input: PlanInput, plan: Plan, ringer: Ringer, snack: SnackbarHostState, chimes: Boolean) {
    val all by ringer.alarms.collectAsState()
    val now = LocalDateTime.now()
    val mine = all.find { it.belongsTo(input) }?.takeIf { it.active(chimes) }
    val others = all.filter { !it.belongsTo(input) && it.active(chimes) && it.destId != Ringer.TEST }
    val possible = remember(input, plan) { AlarmSet(input.dest.id, input.dest.name, input.arriveBy, plan.rings(), chimes = plan.chimes()) }
    val scope = rememberCoroutineScope()
    val switchOn = rememberAlarmSwitch(snack)

    Column(Modifier.fluid().padding(top = 8.dp)) {
        // A train that changed by itself never makes an alarm later; you can.
        val better = mine?.follow(plan, now)?.takeIf { it.rings.map(Ring::at) != mine.rings.map(Ring::at) && it.rings.isNotEmpty() }
        Unfold(better) { b ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Notice(Ic.Bell, "Je planning is veranderd: de eerste wekker kan om ${b.rings.first().at.format(hhmm)}.") }
                TextButton({ ringer.follow(input) }) { Text("Aanpassen") }
            }
        }
        val old = others.find { mine == null && it.replacedBy(input) }
        Unfold(old) { o -> Notice(Ic.Bell, "Je wekkers staan nog voor ${o.arriveBy.format(hhmm)}. Zet deze aan, dan gaan die uit.") }

        val shown = mine ?: remember(possible, now.minute) { alarmsFor(input, plan, now) } ?: possible
        AlarmRow(
            shown.title(chimes), shown.about(chimes) ?: "Tik op ✏ en zet bij een stap de wekker aan",
            on = mine != null, enabled = mine != null || alarmsFor(input, plan, now)?.active(chimes) == true,
        ) { on ->
            if (!on) mine?.let(ringer::switchOff)
            else switchOn {
                val set = alarmsFor(input, plan, LocalDateTime.now())
                if (set == null) scope.launch { snack.showSnackbar("Deze wekkers zijn al geweest") } else ringer.switchOn(set)
            }
        }
        others.forEach { o ->
            AlarmRow("${o.dest} · ${o.arriveBy.format(dayFmt)} ${o.arriveBy.format(hhmm)}", listOfNotNull(o.title(chimes), o.about(chimes)).joinToString(": "), on = true) { ringer.switchOff(o) }
        }
    }
}

/** "3 wekkers", or "4 herinneringen" when the alarms are over (or there are none). */
private fun AlarmSet.title(chimes: Boolean): String {
    val n = rings.distinctBy { it.at }.size
    return if (n > 0) count(n, "wekker") else if (chimes && this.chimes.isNotEmpty()) count(this.chimes.size, "herinnering") else "Geen wekkers"
}

/** "07:10, 07:20 en 07:30 · 2 herinneringen" */
private fun AlarmSet.about(chimes: Boolean): String? {
    val own = if (chimes) ownChimes() else emptyList()
    if (rings.isEmpty()) return own.map(Ring::at).clocks().ifEmpty { null }
    return rings.map(Ring::at).clocks() + if (own.isEmpty()) "" else " · ${count(own.size, "herinnering")}"
}

private fun count(n: Int, what: String) = if (n == 1) "1 $what" else "$n $what${if (what.endsWith("ing")) "en" else "s"}"

@Composable
private fun AlarmRow(title: String, text: String, on: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, enabled, Role.Switch, onValueChange = onChange).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val c = MaterialTheme.colorScheme
    Icon(if (on) Ic.Bell else Ic.BellOff, null, Modifier.padding(end = 12.dp).size(24.dp), tint = if (on) c.primary else c.onSurfaceVariant)
    Column(Modifier.weight(1f).padding(end = 12.dp)) {
        RollText(title, style = MaterialTheme.typography.titleMedium)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
    }
    Switch(on, null, enabled = enabled)
}

/**
 * Switches an alarm on when Android allows what it needs. Without notifications there is no alarm screen to stop it, so that is
 * asked first and is a must. The rest is on by itself on nearly every phone; [snack] tells when it is not.
 */
@Composable
fun rememberAlarmSwitch(snack: SnackbarHostState?): (action: () -> Unit) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun warn(text: String, action: String? = null, onAction: () -> Unit = {}) {
        if (snack != null) scope.launch { if (snack.showSnackbar(text, action, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) onAction() }
    }
    fun go(action: () -> Unit) {
        action()
        when {
            !mayRing(context) -> warn("Zet \"Wekkers en herinneringen\" aan voor optijd, anders kan hij te laat afgaan.", "Openen") {
                if (Build.VERSION.SDK_INT >= 31) context.open(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            }
            !mayFillScreen(context) -> warn("Je hoort de wekker, maar het wekkerscherm staat uit voor optijd.", "Openen") {
                if (Build.VERSION.SDK_INT >= 34) context.open(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
            }
            context.getSystemService(AudioManager::class.java).getStreamVolume(AudioManager.STREAM_ALARM) == 0 ->
                warn("Let op: het wekkervolume van je telefoon staat op 0.")
        }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { yes ->
        val action = waiting
        waiting = null
        if (yes && action != null) go(action) else openNotifySettings(context)
    }
    return { action ->
        if (mayNotify(context)) go(action)
        else {
            waiting = action
            notifyPermission?.let(ask::launch) ?: openNotifySettings(context)
        }
    }
}

private fun Context.open(screen: String) = try {
    startActivity(Intent(screen, "package:$packageName".toUri()))
} catch (_: ActivityNotFoundException) {
}
