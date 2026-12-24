package app.optijd.ui

import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.optijd.data.AppData
import app.optijd.data.Chime
import app.optijd.data.Release
import app.optijd.data.Settings
import app.optijd.engine.Planner
import app.optijd.model.Repeat
import app.optijd.system.AGENDA_PERMISSION
import app.optijd.system.UpdateState
import app.optijd.system.ChimeService
import app.optijd.system.Ringer
import app.optijd.system.hasDutchVoice
import app.optijd.system.installVoice
import app.optijd.system.Updater
import app.optijd.system.mayNotify
import app.optijd.system.mayReadAgenda
import app.optijd.system.notifyPermission
import app.optijd.system.openNotifySettings
import java.time.LocalDateTime
import kotlin.math.roundToInt

private const val SOURCES = "https://transitous.org/sources/"
private const val OSM = "https://www.openstreetmap.org/copyright"

/** Train preference, time on the station, updates, and where the travel info comes from. */
@Composable
fun SettingsScreen(data: AppData, edit: Edit, updater: Updater, ringer: Ringer, onBack: () -> Unit) = Screen("Instellingen", onBack) {
    val s = data.settings
    fun set(change: (Settings) -> Settings) = edit { it.withSettings(change(it.settings)) }

    Section(title = "Welke reis?") {
        WeightSlider(s.ownWeight) { w -> set { it.copy(ownWeight = w) } }
        Choice("Zo lang mogelijk slapen", "De reis waarmee je het langst kunt slapen, met fietsen en lopen zoals hierboven", !s.preferDirect) {
            set { it.copy(preferDirect = false) }
        }
        Choice(
            "Liever direct", "Een reis zonder overstap, als die hooguit ${s.preferDirectMinutes} min eerder gaat",
            s.preferDirect,
        ) { set { it.copy(preferDirect = true) } }
        Unfold(s.preferDirectMinutes.takeIf { s.preferDirect }) { StepperRow("Hooguit eerder", it) { m -> set { it.copy(preferDirectMinutes = m) } } }
        Text(
            "Geldt meteen, ook voor je huidige lijstje. Met ‹ › kies je altijd zelf een andere reis.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Section(title = "Op het station") {
        StepperRow("Extra tijd", s.extraMinutes, step = 1) { m -> set { it.copy(extraMinutes = m) } }
        Text(
            "Transitous rekent fietsen of lopen precies tot de vertrektijd. Dit komt erbovenop: fiets stallen en naar het perron of de halte.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Section(title = "Wekker") {
        Text(
            "Met ✏ in je lijstje kies je bij welke stappen een wekker afgaat. Hij klinkt zoals de wekker van je telefoon, ook op Niet storen.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AlarmTest(ringer)
    }
    Section(title = "Seintjes") {
        val chime = s.chime
        val context = LocalContext.current
        fun change(new: Chime) = set { it.copy(chime = new) }
        SwitchRow("Seintje bij elke stap", "Als een stap begint of als je weg moet, zolang de wekkers van je lijstje aan staan.", chime.on) { change(chime.copy(on = it)) }
        Unfold(chime.takeIf { it.on }) { c ->
            Column {
                SwitchRow("Geluidje", "Een kort belletje. Op stil hoor je niets.", c.sound) { change(c.copy(sound = it)) }
                SwitchRow("Trilling", "Twee keer kort, ook op stil.", c.shake) { change(c.copy(shake = it)) }
                SwitchRow("Scherm licht op", "Dan zie je op je vergrendelscherm welke stap het is.", c.light) { change(c.copy(light = it)) }
                SwitchRow("Stem", "Leest de naam van de stap voor. Op stil hoor je niets.", c.voice) { change(c.copy(voice = it)) }
                if (c.voice) VoiceHint()
                val attempt = rememberAlarmSwitch(null)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (c.sound || c.shake || c.light || c.voice) "Zo klinkt het:" else "Alles staat uit: je krijgt alleen een melding.",
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton({ attempt { ChimeService.start(context, LocalDateTime.now(), data.template?.steps?.getOrNull(1)?.name ?: "Aankleden", "Test", wait = c.light) } }) {
                        Text(if (c.light) "Probeer over 5 sec" else "Probeer")
                    }
                }
            }
        }
    }
    Section(title = "Elke week") {
        if (data.repeats.isEmpty()) Text(
            "Nog niets. Tik op ↻ rechtsboven in je lijstje om het elke week te laten terugkomen.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        data.repeats.forEach { r -> RepeatRow(r) { edit { it.withoutRepeat(r.id) } } }
    }
    Section(title = "Meldingen en agenda") {
        NotifyRow(s.notify) { on -> set { it.copy(notify = on, askedNotify = true) } }
        AgendaSwitch(s.agenda == true) { on -> set { it.copy(agenda = on) } }
    }
    Section(title = "Experimenteel") {
        SwitchRow(
            "Meer keuzes bij weinig treinen",
            "Zijn er minder dan ${Planner.FEW_CHOICES} zinnige keuzes voor ‹ ›, dan komen de beste andere treinen erbij — ook als je daarvoor eerder op moet én later aankomt.",
            s.moreChoices,
        ) { on -> set { it.copy(moreChoices = on) } }
    }
    Section(Modifier.animateContentSize(), title = "Updates") { UpdatePanel(updater) }
    Section(title = "Over optijd") {
        Link("Reisinfo: Transitous", "Gratis en open reisinformatie — bekijk de bronnen", SOURCES)
        Link("Transitous steunen", "Doneer aan het project dat de reisinfo levert", "https://transitous.org/donate/")
        Link("Autoroutes: Valhalla", "Open routeplanner op de server van FOSSGIS", "https://github.com/valhalla/valhalla")
        Link("Files en werkzaamheden", "Open data van Rijkswaterstaat en NDW", "https://opendata.ndw.nu/")
        Link("Adressen: PDOK", "Locatieserver van de Nederlandse overheid (Kadaster)", "https://www.pdok.nl/")
        Link("Broncode", "Open source onder GPL-3.0", "https://github.com/tomdelange/optijd")
        Text(
            "Versie ${updater.version} · kaartdata © OpenStreetMap-bijdragers",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The phone has no Dutch voice yet: where to get it. */
@Composable
private fun VoiceHint() {
    val context = LocalContext.current
    var looks by remember { mutableIntStateOf(0) } // back from installing: look again
    var missing by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        looks++
        onPauseOrDispose {}
    }
    LaunchedEffect(looks) { missing = !hasDutchVoice(context) }
    Unfold(missing.takeIf { it }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Notice(Ic.Download, "Je telefoon heeft nog geen Nederlandse stem.") }
            TextButton({ installVoice(context) }) { Text("Installeren") }
        }
    }
}

/** Hear and see it once before you trust it: gives you time to lock the phone. */
@Composable
private fun AlarmTest(ringer: Ringer) {
    val alarms by ringer.alarms.collectAsState()
    val wait = alarms.any { it.destId == Ringer.TEST && it.rings.isNotEmpty() }
    val switchOn = rememberAlarmSwitch(null)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(if (wait) "Gaat zo af. Vergrendel je telefoon maar." else "Probeer hem uit", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        TextButton({ switchOn { ringer.test() } }, enabled = !wait) { Text("Test over 10 sec") }
    }
}

/** A weekly list: "School 09:00 · ma, wo · vanaf Thuis", and a button to stop it. */
@Composable
private fun RepeatRow(r: Repeat, onDelete: () -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    var sure by remember { mutableStateOf(false) }
    Column(Modifier.weight(1f)) {
        Text("${r.dest.name} ${r.time}", style = MaterialTheme.typography.bodyLarge)
        Text(
            "${r.days.sorted().joinToString(", ") { WEEK[it - 1] }} · vanaf ${r.from.name} · ${if (r.car) "auto" else "trein"}",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    IconButton({ sure = true }) { Icon(Ic.Delete, "Niet meer elke week", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    if (sure) ConfirmDialog("${r.dest.name} ${r.time} niet meer elke week klaarzetten?", { sure = false }, onDelete)
}

/** Messages about delays. When Android does not allow them, the switch is off and turning it on asks (or opens Android's screen). */
@Composable
private fun NotifyRow(on: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    var looks by remember { mutableIntStateOf(0) } // back from Android's screen: look again
    LifecycleResumeEffect(Unit) {
        looks++
        onPauseOrDispose {}
    }
    val may = remember(looks) { mayNotify(context) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) looks++ else openNotifySettings(context) }
    SwitchRow("Melding bij vertraging", "Vanaf 3 uur voor vertrek kijkt optijd ongeveer elk kwartier of je trein op tijd rijdt, ook als de app dicht is.", on && may) { want ->
        onChange(want)
        if (want && !may) notifyPermission?.let(ask::launch) ?: openNotifySettings(context)
    }
}

@Composable
private fun AgendaSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onChange(it) }
    SwitchRow(
        "Afspraken uit je agenda", "Je afspraken blijven op je telefoon. Tik je er een aan, dan zoekt optijd alleen het adres op.", on && mayReadAgenda(context),
    ) { want -> if (want && !mayReadAgenda(context)) ask.launch(AGENDA_PERMISSION) else onChange(want) }
}

/** Look for a new version and install it: Bijwerken → download → Android installs it (and closes optijd). */
@Composable
private fun UpdatePanel(updater: Updater) {
    val state by updater.state.collectAsState()
    val context = LocalContext.current
    var waiting by remember { mutableStateOf<Release?>(null) }
    val allow = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        waiting?.takeIf { updater.canInstall }?.let(updater::update)
        waiting = null
    }
    fun start(release: Release) {
        if (updater.canInstall) return updater.update(release)
        waiting = release // first time: Android has to allow optijd to install apps
        allow.launch(Intent(AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri()))
    }
    val c = MaterialTheme.colorScheme
    val small = MaterialTheme.typography.bodySmall

    @Composable
    fun Line(text: String, color: Color = c.onSurface, action: String? = null, onAction: () -> Unit = {}) =
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f), color = color, style = MaterialTheme.typography.bodyLarge)
            if (action != null) TextButton(onAction) { Text(action) }
        }

    when (val s = state) {
        UpdateState.Idle -> Line("Versie ${updater.version}", action = "Zoek naar update") { updater.check() }
        UpdateState.Checking -> {
            Line("Zoeken naar een update…")
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        UpdateState.UpToDate -> Line("Je hebt de nieuwste versie (${updater.version})", action = "Opnieuw") { updater.check() }
        is UpdateState.Available -> {
            Line("Versie ${s.release.version} is uit", c.primary)
            Text("Je hebt nu ${updater.version}. Na het bijwerken sluit optijd even; open hem daarna weer.", style = small, color = c.onSurfaceVariant)
            Button({ start(s.release) }, Modifier.padding(top = 8.dp)) {
                Icon(Ic.Download, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Bijwerken naar ${s.release.version}")
            }
            if (waiting != null) Text(
                "Zet \"Toestaan van deze bron\" aan en ga terug: dan gaat het bijwerken verder.",
                Modifier.padding(top = 4.dp), style = small, color = c.onSurfaceVariant,
            )
        }
        is UpdateState.Downloading -> {
            Line("Downloaden… ${(s.progress * 100).roundToInt()}%")
            LinearProgressIndicator({ s.progress }, Modifier.fillMaxWidth())
        }
        is UpdateState.Installing -> {
            Line("Installeren…")
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        is UpdateState.Failed -> Line(s.message, c.error, "Opnieuw") { s.release?.let(::start) ?: updater.check() }
    }
}

/**
 * How much a minute of cycling or walking counts: 0× … 3× in steps of ½ ([percent] 0…300), with an example
 * that moves along: 2 min to a station beats 17 min if you leave at most 15 × weight min earlier for it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeightSlider(percent: Int, onChange: (Int) -> Unit) {
    val small = MaterialTheme.typography.bodySmall
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Fietsen en lopen weegt mee", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text("${halves(percent / 50)}×", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
    val state = rememberSliderState(percent / 100f, 5, 0f..3f) // 0× … 3×, 5 stops in between
    Slider(state, { v ->
        state.value = v
        (v * 2).roundToInt().times(50).takeIf { it != percent }?.let(onChange)
    })
    Text(
        if (percent == 0) "Fietsen en lopen tellen niet: de reis waarmee je het laatst weg kunt, hoe ver je ook fietst."
        else "1 min fietsen of lopen telt als ${halves(percent / 50)} min eerder weg. Voorbeeld: 2 min fietsen naar het station " +
            "wint van 17 min als je er hooguit ${halves(15 * percent / 50)} min eerder voor weg moet.",
        Modifier.padding(bottom = 8.dp), style = small, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A number of halves as text: 3 → "1½", 1 → "½", 4 → "2". */
private fun halves(n: Int) = when {
    n % 2 == 0 -> "${n / 2}"
    n < 2 -> "½"
    else -> "${n / 2}½"
}

@Composable
private fun SwitchRow(title: String, subtitle: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f).padding(end = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Switch(on, null)
}

@Composable
private fun Choice(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().selectable(selected, onClick = onClick, role = Role.RadioButton).padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    RadioButton(selected, null)
    Column(Modifier.padding(start = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Link(title: String, subtitle: String, url: String) {
    val uri = LocalUriHandler.current
    Row(
        Modifier.fillMaxWidth().clickable { uri.openUri(url) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Ic.OpenInNew, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Credit line under a list with trains; Transitous asks for a visible link to its sources. */
@Composable
fun Credits(modifier: Modifier = Modifier, car: Boolean = false) {
    val link = TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline))
    Text(
        buildAnnotatedString {
            if (car) {
                append("Route: Valhalla/FOSSGIS · Files: Rijkswaterstaat · Werk: NDW")
            } else {
                append("Reisinfo: Transitous · ")
                withLink(LinkAnnotation.Url(SOURCES, link)) { append("bronnen") }
            }
            append(" · © ")
            withLink(LinkAnnotation.Url(OSM, link)) { append("OpenStreetMap") }
            if (car) {
                append(" · ")
                withLink(LinkAnnotation.Url("https://www.openstreetmap.org/fixthemap", link)) { append("kaart verbeteren") }
            }
        },
        modifier,
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
