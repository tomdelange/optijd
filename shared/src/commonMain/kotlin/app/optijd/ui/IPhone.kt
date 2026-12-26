package app.optijd.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.optijd.lang.tr
import app.optijd.phone.IPhone
import app.optijd.phone.LocalPhone
import app.optijd.phone.Permit
import app.optijd.ui.theme.warning

/** The first time on an iPhone: without the guide optijd can't set your alarms. Comes back until you tap "Begrepen". */
@Composable
fun IPhoneDialog(iphone: IPhone, onLater: () -> Unit, onKnown: () -> Unit) {
    val uri = LocalUriHandler.current
    Popup(
        onDismissRequest = onLater,
        title = { Text(tr.iphone) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { IPhoneSteps(iphone) } },
        confirmButton = { QuietButton(onKnown) { Text(tr.understood) } },
        dismissButton = { QuietButton({ uri.openUri(tr.guideUrl) }) { Text(tr.guide) } },
    )
}

/** What it takes for optijd to set your alarms by itself, how far you are, and what to do otherwise. */
@Composable
fun IPhoneSteps(iphone: IPhone) {
    val phone = LocalPhone.current
    val looks = rememberLooks()
    val may = remember(looks.intValue) { phone.may(Permit.ALARM) }
    val ask = rememberAsk(Permit.ALARM) { if (it) looks.intValue++ else phone.openSettings(Permit.ALARM) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(tr.iphoneSteps, style = MaterialTheme.typography.bodyMedium)
        (iphone.store ?: "SideStore").let { Check(iphone.store != null, tr.viaStore(it), tr.renews(it)) }
        Check(iphone.recent, tr.newerIos, if (iphone.recent) tr.hasIos(iphone.system) else tr.oldIos(iphone.system))
        if (iphone.recent) Check(may, tr.alarmsAllowed, tr.alarmsAllowedInfo) { QuietButton(ask) { Text(tr.allow) } }
        Text(tr.iphoneElse, style = MaterialTheme.typography.bodyMedium)
    }
}

/** ✓ or ✕, with what to do about it: [fix]. */
@Composable
private fun Check(ok: Boolean, title: String, info: String, fix: @Composable () -> Unit = {}) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    val c = MaterialTheme.colorScheme
    Icon(if (ok) Ic.Check else Ic.Close, null, Modifier.padding(end = 12.dp).size(24.dp), tint = if (ok) c.primary else c.warning)
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
        Text(info, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
    }
    if (!ok) fix()
}

/** Goes up each time you come back to the app: something may have changed in the settings of the phone. */
@Composable
internal fun rememberLooks() = remember { mutableIntStateOf(0) }.also {
    LifecycleResumeEffect(Unit) {
        it.intValue++
        onPauseOrDispose {}
    }
}
