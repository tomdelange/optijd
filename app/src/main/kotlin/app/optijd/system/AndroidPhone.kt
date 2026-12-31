package app.optijd.system

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import app.optijd.data.Tone
import app.optijd.lang.Language
import app.optijd.lang.tr
import app.optijd.model.Spot
import app.optijd.phone.Fix
import app.optijd.phone.Permit
import app.optijd.phone.Phone
import app.optijd.phone.Reminds
import app.optijd.phone.Sounding
import app.optijd.phone.Trouble
import app.optijd.time.now
import app.optijd.time.nowMillis
import app.optijd.ui.names
import kotlinx.datetime.LocalDateTime

/** What the shared part of the app asks, answered by the other files of this folder. [app] = the screen, or the whole app in the background. */
class AndroidPhone(private val app: Context) : Phone {
    override val reminds = Reminds(shake = true, light = true, voice = true)

    override fun may(what: Permit) = when (what) {
        Permit.ALARM, Permit.NOTIFY -> mayNotify(app)
        Permit.LOCATION -> hasLocation(app)
        Permit.AGENDA -> what.names.all { app.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
    }

    override fun openSettings(what: Permit) = openNotifySettings(app)

    override fun trouble() = when {
        !mayRing(app) -> Trouble(tr.allowExact) { if (Build.VERSION.SDK_INT >= 31) app.open(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM) }
        !mayFillScreen(app) -> Trouble(tr.allowScreen) { if (Build.VERSION.SDK_INT >= 34) app.open(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT) }
        app.getSystemService(AudioManager::class.java).getStreamVolume(AudioManager.STREAM_ALARM) == 0 -> Trouble(tr.volumeZero, null)
        else -> null
    }

    override suspend fun here() = currentLocation(app)?.let { Fix(it.latitude, it.longitude, it.accuracy, nowMillis() - it.ageMinutes * 60_000) }
    override suspend fun appointments() = appointments(app)
    override fun openMaps(from: Spot, to: Spot, bike: Boolean) = openMaps(app, from, to, bike)
    override suspend fun tones(what: Sounding) = Sounds(what).tones(app)
    override fun keep(what: Sounding, tone: Tone?) = Sounds(what).keep(app, tone)
    override fun listen(what: Sounding) = AndroidListen(app, what)
    override fun remind(step: String, about: String, wait: Boolean) = ChimeService.start(app, LocalDateTime.now(), step, about, wait)
    override suspend fun hasVoice() = hasVoice(app)
    override fun installVoice() = installVoice(app)

    override var language: Language?
        get() = Languages.chosen(app)
        set(choice) = Languages.choose(app, choice)
}

private fun Context.open(screen: String) = try {
    startActivity(Intent(screen, Uri.parse("package:$packageName")))
} catch (_: ActivityNotFoundException) {
}
