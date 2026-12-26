package app.optijd.ui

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.optijd.engine.active
import app.optijd.engine.alarmsFor
import app.optijd.engine.belongsTo
import app.optijd.engine.chimes
import app.optijd.engine.follow
import app.optijd.engine.ownChimes
import app.optijd.engine.replacedBy
import app.optijd.engine.rings
import app.optijd.lang.tr
import app.optijd.model.AlarmSet
import app.optijd.model.Plan
import app.optijd.model.PlanInput
import app.optijd.model.Ring
import app.optijd.phone.LocalPhone
import app.optijd.phone.Permit
import app.optijd.phone.Ringer
import app.optijd.phone.clocks
import app.optijd.time.clock
import app.optijd.time.now
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime

/** Under the list: its alarms (and [chimes], when they are switched on) with one switch. Alarms of other lists that are still on are under it, so you can switch them off. */
@Composable
fun AlarmBlock(input: PlanInput, plan: Plan, ringer: Ringer, snack: SnackbarHostState, chimes: Boolean) {
    val phone = LocalPhone.current
    rememberLooks().intValue // you can allow or refuse alarms in the settings of the phone
    val auto = phone.alarms
    fun AlarmSet.able() = if (auto) this else copy(rings = emptyList()) // then you set those yourself, and it is only about the reminders
    val saved by ringer.alarms.collectAsState()
    val all = saved.map { it.able() }
    val now = LocalDateTime.now()
    val mine = all.find { it.belongsTo(input) }?.takeIf { it.active(chimes) }
    val others = all.filter { !it.belongsTo(input) && it.active(chimes) && it.destId != Ringer.TEST }
    val possible = remember(input, plan) { AlarmSet(input.dest.id, input.dest.name, input.arriveBy, plan.rings(), chimes = plan.chimes()) }
    val scope = rememberCoroutineScope()
    val switchOn = rememberAlarmSwitch(snack, if (auto) Permit.ALARM else Permit.NOTIFY)

    Column(Modifier.fluid().arrive(plan.items.size).padding(top = 8.dp)) {
        // A train that changed by itself never makes an alarm later; you can.
        val better = mine?.follow(plan, now)?.takeIf { auto && it.rings.map(Ring::at) != mine.rings.map(Ring::at) && it.rings.isNotEmpty() }
        Unfold(better) { b ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Notice(Ic.Bell, tr.planChanged(b.rings.first().at.clock())) }
                QuietButton({ ringer.follow(input) }) { Text(tr.adjust) }
            }
        }
        val old = others.find { mine == null && it.replacedBy(input) }
        Unfold(old) { o -> Notice(Ic.Bell, tr.alarmsForOther(o.arriveBy.clock())) }

        val coming = remember(possible, now.minute) { alarmsFor(input, plan, now) }
        if (!auto) coming?.rings?.map(Ring::at)?.clocks()?.ifEmpty { null }?.let { Notice(Ic.Bell, tr.setYourself(it)) }
        val shown = mine ?: (coming ?: possible).able()
        if (auto || shown.active(chimes)) AlarmRow(
            shown.title(chimes), shown.about(chimes) ?: tr.noAlarmsHint,
            on = mine != null, enabled = mine != null || coming?.able()?.active(chimes) == true,
        ) { on ->
            if (!on) mine?.let(ringer::switchOff)
            else switchOn {
                val set = alarmsFor(input, plan, LocalDateTime.now())?.able()
                if (set == null) scope.launch { snack.showSnackbar(tr.alarmsPast) } else ringer.switchOn(set)
            }
        }
        others.forEach { o ->
            AlarmRow("${o.dest} · ${o.arriveBy.day()} ${o.arriveBy.clock()}", listOfNotNull(o.title(chimes), o.about(chimes)).joinToString(": "), on = true) { ringer.switchOff(o) }
        }
    }
}

/** "3 wekkers", or "4 herinneringen" when the alarms are over (or there are none). */
private fun AlarmSet.title(chimes: Boolean): String {
    val n = rings.distinctBy { it.at }.size
    return if (n > 0) tr.alarms(n) else if (chimes && this.chimes.isNotEmpty()) tr.reminders(this.chimes.size) else tr.noAlarms
}

/** "07:10, 07:20 en 07:30 · 2 herinneringen" */
private fun AlarmSet.about(chimes: Boolean): String? {
    val own = if (chimes) ownChimes() else emptyList()
    if (rings.isEmpty()) return own.map(Ring::at).clocks().ifEmpty { null }
    return rings.map(Ring::at).clocks() + if (own.isEmpty()) "" else " · ${tr.reminders(own.size)}"
}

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
    Toggle(on, enabled)
}

/**
 * Switches an alarm on when the phone allows what it needs: that is asked first and is a must. The rest is on by itself on nearly
 * every phone; [snack] tells when it is not.
 */
@Composable
fun rememberAlarmSwitch(snack: SnackbarHostState?, what: Permit = Permit.ALARM): (action: () -> Unit) -> Unit {
    val phone = LocalPhone.current
    val scope = rememberCoroutineScope()
    var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun go(action: () -> Unit) {
        action()
        val trouble = phone.trouble() ?: return
        if (snack != null) scope.launch {
            val answer = snack.showSnackbar(trouble.text, trouble.fix?.let { tr.open }, duration = SnackbarDuration.Long)
            if (answer == SnackbarResult.ActionPerformed) trouble.fix?.invoke()
        }
    }
    val ask = rememberAsk(what) { yes ->
        val action = waiting
        waiting = null
        if (yes && action != null) go(action) else phone.openSettings(what)
    }
    return { action ->
        if (phone.may(what)) go(action)
        else {
            waiting = action
            ask()
        }
    }
}
