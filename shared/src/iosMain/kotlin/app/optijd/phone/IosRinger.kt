package app.optijd.phone

import app.optijd.data.AlarmStore
import app.optijd.data.Chime
import app.optijd.data.nameId
import app.optijd.engine.awake
import app.optijd.engine.chimed
import app.optijd.engine.clean
import app.optijd.engine.ownChimes
import app.optijd.engine.rang
import app.optijd.lang.tr
import app.optijd.time.at
import app.optijd.time.clock
import app.optijd.time.now
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZoneContext
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitHour
import platform.Foundation.NSCalendarUnitMinute
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitSecond
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSDate
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter

/** One alarm as iOS gets it: rings [at] (seconds since 1970) with [title]; [stop] and [awake] = the texts on the buttons; the second one ends [step]. */
class IosAlarm(val id: String, val at: Double, val title: String, val step: String, val stop: String, val awake: String?)

/** The alarm clock of iOS 26 (AlarmKit). Only Swift can reach it, so the inside is in iosApp/Sources/Alarms.swift. */
interface AlarmClock {
    /** False before iOS 26: then no app can set an alarm. */
    val there: Boolean
    val allowed: Boolean
    val refused: Boolean
    fun ask(done: (Boolean) -> Unit)

    /** From now on exactly [alarms] are set, apart from one that is ringing. */
    fun set(alarms: List<IosAlarm>, done: () -> Unit)
}

/**
 * Hands the alarms to iOS. That makes them ring with its own alarm screen, also when optijd is closed, the phone is on silent or a
 * Focus is on. Reminders between them are notifications.
 */
class IosRinger(store: AlarmStore, private val clock: AlarmClock, private val chime: () -> Chime) : Ringer(store) {
    private val center get() = UNUserNotificationCenter.currentNotificationCenter()

    override fun schedule() = schedule {}

    private fun schedule(done: () -> Unit) {
        val time = LocalDateTime.now()
        store.update { it.rang(time).chimed(time).clean(time) } // iOS does not tell what went off
        clock.set(wanted(), done)
        remind()
    }

    private fun wanted(): List<IosAlarm> = alarms.value.flatMap { s -> s.rings.map { s to it } }.sortedBy { it.second.at }.distinctBy { it.second.at }.take(MOST).map { (s, r) ->
        val step = "${s.destId} ${s.arriveBy} ${r.step}"
        val title = if (s.destId == TEST) s.dest else "${r.label} · ${s.dest} ${s.arriveBy.clock()}"
        val more = s.rings.any { it.step == r.step && it.at > r.at }
        IosAlarm(uuid("$step ${r.at} $title $more"), r.at.at().toEpochMilliseconds() / 1000.0, title, step, tr.stop, tr.awake.takeIf { more })
    }

    /** The same alarm always has the same id: then iOS keeps it as it is. */
    private fun uuid(text: String): String {
        val hex = listOf(text, "$text 2").joinToString("") { nameId(it).toULong().toString(16).padStart(16, '0') }
        return listOf(0..7, 8..11, 12..15, 16..19, 20..31).joinToString("-") { hex.substring(it) }.uppercase()
    }

    /** You are awake: the other alarms of this [step] don't ring any more. */
    fun awake(step: String, done: () -> Unit) {
        val (dest, arrive, id) = step.split(' ')
        val set = alarms.value.find { it.destId == dest.toLong() && it.arriveBy.toString() == arrive } ?: return done()
        store.update { it.awake(set, id.toLong()) }
        schedule(done)
    }

    private fun remind() {
        center.removePendingNotificationRequestsWithIdentifiers(List(MOST) { "$REMINDER$it" })
        val how = chime()
        if (!how.on) return
        alarms.value.flatMap { s -> s.ownChimes().map { s to it } }.sortedBy { it.second.at }.distinctBy { it.second.at }.take(MOST).forEachIndexed { i, (s, r) ->
            post("$REMINDER$i", "${r.at.clock()} · ${r.label}", "${s.dest} · ${s.arriveBy.clock()}", how.sound, r.at)
        }
    }

    companion object {
        /** iOS keeps at most 64 notifications ready. */
        private const val MOST = 40
        private const val REMINDER = "herinnering"
    }
}

/** A notification [at] that time; null = now. */
internal fun post(id: String, title: String, text: String, sound: Boolean, at: LocalDateTime? = null) {
    val content = UNMutableNotificationContent().apply {
        setTitle(title)
        setBody(text)
        setSound(if (sound) UNNotificationSound.soundNamed("seintje.caf") else null)
    }
    val trigger: UNNotificationTrigger? = at?.let {
        val parts = NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay or NSCalendarUnitHour or NSCalendarUnitMinute or NSCalendarUnitSecond
        val date = NSDate.dateWithTimeIntervalSince1970(it.at(TimeZoneContext.System.currentTimeZone()).toEpochMilliseconds() / 1000.0)
        UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(NSCalendar.currentCalendar.components(parts, date), repeats = false)
    }
    UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(UNNotificationRequest.requestWithIdentifier(id, content, trigger), null)
}
