package app.optijd.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import app.optijd.data.AppData
import app.optijd.data.Chime
import app.optijd.data.Release
import app.optijd.data.Settings
import app.optijd.engine.Planner
import app.optijd.lang.Language
import app.optijd.lang.tr
import app.optijd.model.Repeat
import app.optijd.model.Travel
import app.optijd.phone.LocalPhone
import app.optijd.phone.LocalRestart
import app.optijd.phone.Permit
import app.optijd.phone.Ringer
import app.optijd.phone.Sounding
import app.optijd.phone.UpdateState
import app.optijd.phone.Updater
import app.optijd.ui.look.LocalStyle
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val SOURCES = "https://transitous.org/sources/"
private const val OSM = "https://www.openstreetmap.org/copyright"
private const val WEATHER = "https://open-meteo.com/"

/** Train preference, time on the station, updates, and where the travel info comes from. */
@Composable
fun SettingsScreen(data: AppData, edit: Edit, updater: Updater, ringer: Ringer, scroll: ScrollState = rememberScrollState(), onBack: () -> Unit) = Screen(tr.settings, onBack, scroll) {
    val s = data.settings
    val phone = LocalPhone.current
    fun set(change: (Settings) -> Settings) = edit { it.withSettings(change(it.settings)) }

    Section(title = tr.updates) { Column(Modifier.animateContentSize()) { UpdatePanel(updater) } }
    phone.iphone?.let { i ->
        FoldSection(tr.iphone, scroll) {
            IPhoneSteps(i)
            Link(tr.guide, "SideStore", tr.guideUrl)
        }
    }
    FoldSection(tr.looks, scroll) { LookPicker() }
    Section(title = tr.whichTrip) {
        WeightSlider(s.ownWeight) { w -> set { it.copy(ownWeight = w) } }
        Choice(tr.sleepLongest, tr.sleepLongestInfo, !s.preferDirect) {
            set { it.copy(preferDirect = false) }
        }
        Choice(
            tr.direct, tr.directInfo(s.preferDirectMinutes),
            s.preferDirect,
        ) { set { it.copy(preferDirect = true) } }
        Unfold(s.preferDirectMinutes.takeIf { s.preferDirect }) { StepperRow(tr.atMostEarlier, it) { m -> set { it.copy(preferDirectMinutes = m) } } }
        Text(
            tr.appliesNow,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Section(title = tr.atStation) {
        StepperRow(tr.extraTime, s.extraMinutes, step = 1) { m -> set { it.copy(extraMinutes = m) } }
        Text(
            tr.extraTimeInfo,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Section(title = tr.byBike) {
        SpeedSlider(tr.plainBike, s.bikeSpeed) { v -> set { it.copy(bikeSpeed = v) } }
        SpeedSlider(tr.electricBike, s.electricSpeed) { v -> set { it.copy(electricSpeed = v) } }
        fun ten(speed: Int) = (10 / (speed * REAL) * 60).roundToInt()
        Text(
            tr.speedInfo(ten(s.bikeSpeed), ten(s.electricSpeed)),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Section(title = tr.alarm) {
        Text(
            tr.alarmInfo,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (phone.iphone == null) SoundPicker(Sounding.ALARM, s.alarmTone, tr.phoneSound, Modifier.padding(top = 10.dp, bottom = 4.dp)) { t -> set { it.copy(alarmTone = t) } }
        rememberLooks().intValue // you can allow or refuse alarms in the settings of the phone
        if (phone.alarms) AlarmTest(ringer) else phone.iphone?.let { Notice(Ic.Bell, if (it.recent) tr.iphoneElse else tr.oldIos(it.system)) }
    }
    FoldSection(tr.reminders, scroll) {
        val chime = s.chime
        val can = phone.reminds
        fun change(new: Chime) = set { it.copy(chime = new) }
        SwitchRow(tr.reminderPerStep, tr.reminderPerStepInfo, chime.on) { change(chime.copy(on = it)) }
        Unfold(chime.takeIf { it.on }) { c ->
            Column {
                SwitchRow(tr.sound, tr.soundInfo, c.sound) { change(c.copy(sound = it)) }
                Unfold(c.takeIf { it.sound && phone.iphone == null }) { v ->
                    SoundPicker(Sounding.REMINDER, v.tone, tr.standard, Modifier.padding(bottom = 8.dp), small = true) { change(v.copy(tone = it)) }
                }
                if (can.shake) SwitchRow(tr.vibrate, tr.vibrateInfo, c.shake) { change(c.copy(shake = it)) }
                if (can.light) SwitchRow(tr.screenOn, tr.screenOnInfo, c.light) { change(c.copy(light = it)) }
                if (can.voice) SwitchRow(tr.readAloud, tr.readAloudInfo, c.voice) { change(c.copy(voice = it)) }
                if (can.voice && c.voice) VoiceHint()
                val attempt = rememberAlarmSwitch(null, Permit.NOTIFY)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (c.sound || can.shake && c.shake || can.light && c.light || can.voice && c.voice) tr.testReminder else tr.allOff,
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    QuietButton({ attempt { phone.remind(data.template?.steps?.getOrNull(1)?.name ?: tr.getDressed, tr.test, wait = can.light && c.light) } }) {
                        Text(if (can.light && c.light) tr.testIn(5) else tr.testNow)
                    }
                }
            }
        }
    }
    Section(title = tr.everyWeek) {
        if (data.repeats.isEmpty()) Text(
            tr.noWeekly,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        data.repeats.forEach { r -> RepeatRow(r) { edit { it.withoutRepeat(r.id) } } }
    }
    Section(title = tr.notifyAndAgenda) {
        NotifyRow(s.notify) { on -> set { it.copy(notify = on, askedNotify = true) } }
        AgendaSwitch(s.agenda == true) { on -> set { it.copy(agenda = on) } }
    }
    Section(title = if (tr.language == "Language") tr.language else "${tr.language} · Language") { LanguagePicker() }
    Section(title = tr.experimental) {
        SwitchRow(
            tr.moreChoices,
            tr.moreChoicesInfo(Planner.FEW_CHOICES),
            s.moreChoices,
        ) { on -> set { it.copy(moreChoices = on) } }
    }
    FoldSection(tr.about, scroll) {
        Link(tr.aboutTrips, tr.aboutTripsInfo, SOURCES)
        Link(tr.donate, tr.donateInfo, "https://transitous.org/donate/")
        Link(tr.aboutCar, tr.aboutCarInfo, "https://github.com/valhalla/valhalla")
        Link(tr.aboutWind, tr.aboutWindInfo, WEATHER)
        Link(tr.aboutJams, tr.aboutJamsInfo, "https://opendata.ndw.nu/")
        Link(tr.aboutAddresses, tr.aboutAddressesInfo, "https://www.pdok.nl/")
        Link(tr.aboutLooks, tr.aboutLooksInfo, "https://github.com/tomdelange/optijd/blob/main/CREDITS.md")
        Link(tr.sourceCode, tr.sourceCodeInfo, "https://github.com/tomdelange/optijd")
        Text(
            tr.credits(updater.version),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The language of the phone, or one you choose; each by its own name, so you can always find yours back. */
@Composable
private fun LanguagePicker() {
    val phone = LocalPhone.current
    val restart = LocalRestart.current
    val choices = listOf(null) + Language.entries
    Picker(tr.language, choices.map { it?.label ?: tr.phoneLanguage }, phone.language?.label ?: tr.phoneLanguage, { it }, { label ->
        phone.language = Language.entries.find { it.label == label }
        restart()
    })
}

/** The phone has no voice in this language yet: where to get it. */
@Composable
private fun VoiceHint() {
    val phone = LocalPhone.current
    val looks by rememberLooks() // back from installing: look again
    var missing by remember { mutableStateOf(false) }
    LaunchedEffect(looks) { missing = !phone.hasVoice() }
    Unfold(missing.takeIf { it }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Notice(Ic.Download, tr.noVoice) }
            QuietButton({ phone.installVoice() }) { Text(tr.install) }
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
        Text(if (wait) tr.ringsSoon else tr.testAlarm, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        QuietButton({ switchOn { ringer.test() } }, enabled = !wait) { Text(tr.testIn(10)) }
    }
}

/** A weekly list: "School 09:00 · ma, wo · vanaf Thuis", and a button to stop it. */
@Composable
private fun RepeatRow(r: Repeat, onDelete: () -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    var sure by remember { mutableStateOf(false) }
    Column(Modifier.weight(1f)) {
        Text("${r.dest.name} ${r.time}", style = MaterialTheme.typography.bodyLarge)
        Text(
            tr.weeklyRow(r.days.sorted().joinToString(", ") { WEEK[it - 1] }, if (r.from.here) tr.here else r.from.name, r.travel),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    IconTap({ sure = true }) { Icon(Ic.Delete, tr.dropWeekly, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    if (sure) ConfirmDialog(tr.dropWeeklyAsk("${r.dest.name} ${r.time}"), { sure = false }, onDelete)
}

/** Messages about delays. When Android does not allow them, the switch is off and turning it on asks (or opens Android's screen). */
@Composable
private fun NotifyRow(on: Boolean, onChange: (Boolean) -> Unit) {
    val phone = LocalPhone.current
    var looks by rememberLooks() // back from Android's screen: look again
    val may = remember(looks) { phone.may(Permit.NOTIFY) }
    val ask = rememberAsk(Permit.NOTIFY) { if (it) looks++ else phone.openSettings(Permit.NOTIFY) }
    SwitchRow(tr.delayNotice, if (phone.iphone == null) tr.delayNoticeInfo else tr.delayNoticeIPhone, on && may) { want ->
        onChange(want)
        if (want && !may) ask()
    }
}

@Composable
private fun AgendaSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    val phone = LocalPhone.current
    val ask = rememberAsk(Permit.AGENDA) { onChange(it) }
    SwitchRow(
        tr.agenda, tr.agendaInfo, on && phone.may(Permit.AGENDA),
    ) { want -> if (want && !phone.may(Permit.AGENDA)) ask() else onChange(want) }
}

/** Look for a new version and install it: Bijwerken → download → Android installs it (and closes optijd). */
@Composable
private fun UpdatePanel(updater: Updater) {
    val state by updater.state.collectAsState()
    var waiting by remember { mutableStateOf<Release?>(null) }
    val allow = rememberInstall {
        waiting?.takeIf { updater.canInstall }?.let(updater::update)
        waiting = null
    }
    fun start(release: Release) {
        if (updater.canInstall) return updater.update(release)
        waiting = release // first time: Android has to allow optijd to install apps
        allow()
    }
    val c = MaterialTheme.colorScheme
    val small = MaterialTheme.typography.bodySmall

    @Composable
    fun Line(text: String, color: Color = c.onSurface, action: String? = null, onAction: () -> Unit = {}) =
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f), color = color, style = MaterialTheme.typography.bodyLarge)
            if (action != null) QuietButton(onAction) { Text(action) }
        }

    when (val s = state) {
        UpdateState.Idle -> Line(tr.version(updater.version), action = tr.checkUpdate) { updater.check() }
        UpdateState.Checking -> {
            Line(tr.checkingUpdate)
            Bar(Modifier.fillMaxWidth())
        }
        UpdateState.UpToDate -> Line(tr.upToDate(updater.version), action = tr.again) { updater.check() }
        is UpdateState.Available -> {
            Line(tr.versionOut(s.release.version), c.primary)
            Text(tr.afterUpdate(updater.version), style = small, color = c.onSurfaceVariant)
            SolidButton({ start(s.release) }, Modifier.padding(top = 8.dp)) {
                Icon(Ic.Download, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr.updateTo(s.release.version))
            }
            if (waiting != null) Text(
                tr.allowInstall,
                Modifier.padding(top = 4.dp), style = small, color = c.onSurfaceVariant,
            )
        }
        is UpdateState.Downloading -> {
            Line(tr.downloading((s.progress * 100).roundToInt()))
            Bar(Modifier.fillMaxWidth()) { s.progress }
        }
        is UpdateState.Installing -> {
            Line(tr.installing)
            Bar(Modifier.fillMaxWidth())
        }
        is UpdateState.Failed -> Line(s.message, c.error, tr.again) { s.release?.let(::start) ?: updater.check() }
    }
}

/**
 * How much a minute of cycling or walking counts: 0× … 3× in steps of ½ ([percent] 0…300), with an example
 * that moves along: 2 min to a station beats 17 min if you leave at most 15 × weight min earlier for it.
 */
@Composable
private fun WeightSlider(percent: Int, onChange: (Int) -> Unit) {
    val small = MaterialTheme.typography.bodySmall
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(tr.weight, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text("${halves(percent / 50)}×", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
    Dial(percent / 100f, 5, 3f) { v -> (v * 2).roundToInt().times(50).takeIf { it != percent }?.let(onChange) } // 0× … 3×, 5 stops in between
    Text(
        if (percent == 0) tr.weightZero
        else tr.weightInfo(halves(percent / 50), halves(15 * percent / 50)),
        Modifier.padding(bottom = 8.dp), style = small, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** How fast you cycle without wind on this bike, [SLOWEST] … [FASTEST] km/h. */
@Composable
private fun SpeedSlider(name: String, speed: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(tr.speed(speed), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
    Dial((speed - SLOWEST).toFloat(), FASTEST - SLOWEST - 1, (FASTEST - SLOWEST).toFloat(), Modifier.semantics { contentDescription = name }, dots = false) { v ->
        (v.roundToInt() + SLOWEST).takeIf { it != speed }?.let(onChange)
    }
}

private const val SLOWEST = 12
private const val FASTEST = 30

/** What is left of your speed over a whole ride, with the corners and crossings in it (measured with Valhalla). */
private const val REAL = 0.95

/** A number of halves as text: 3 → "1½", 1 → "½", 4 → "2". */
private fun halves(n: Int) = when {
    n % 2 == 0 -> "${n / 2}"
    n < 2 -> "½"
    else -> "${n / 2}½"
}

@Composable
internal fun SwitchRow(title: String, subtitle: String, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) = Row(
    modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f).padding(end = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Toggle(on)
}

@Composable
private fun Choice(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().selectable(selected, onClick = onClick, role = Role.RadioButton).padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Radio(selected)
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

/** One small line at the bottom of the main screen: Transitous, OpenStreetMap, FOSSGIS and Open-Meteo ask for a visible link. */
@Composable
fun Credits(modifier: Modifier = Modifier, travel: Travel = Travel.TRAIN) {
    val link = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
    Text(
        buildAnnotatedString {
            if (travel != Travel.TRAIN) append("Valhalla/FOSSGIS") else withLink(LinkAnnotation.Url(SOURCES, link)) { append("Transitous") }
            append(" · © ")
            withLink(LinkAnnotation.Url(OSM, link)) { append("OpenStreetMap") }
            if (travel != Travel.TRAIN) {
                append(" · ")
                withLink(LinkAnnotation.Url("https://www.openstreetmap.org/fixthemap", link)) { append(tr.improveMap) }
            }
            if (travel == Travel.BIKE) {
                append(" · ")
                withLink(LinkAnnotation.Url(WEATHER, link)) { append("Open-Meteo") }
            }
        },
        modifier.then(LocalStyle.current?.loose ?: Modifier), textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
