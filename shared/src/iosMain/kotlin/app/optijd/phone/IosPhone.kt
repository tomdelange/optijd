@file:OptIn(ExperimentalForeignApi::class)

package app.optijd.phone

import app.optijd.data.Files
import app.optijd.data.IOException
import app.optijd.data.Tone
import app.optijd.data.readText
import app.optijd.data.write
import app.optijd.engine.Appointment
import app.optijd.lang.Language
import app.optijd.lang.tr
import app.optijd.model.Spot
import app.optijd.time.nowMillis
import app.optijd.ui.AskingPhone
import kotlin.coroutines.resume
import kotlin.time.Instant
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.cValue
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import platform.CoreLocation.CLAuthorizationStatus
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLLocationAccuracyNearestTenMeters
import platform.EventKit.EKAuthorizationStatusAuthorized
import platform.EventKit.EKEntityType
import platform.EventKit.EKEvent
import platform.EventKit.EKEventStatusCanceled
import platform.EventKit.EKEventStore
import platform.EventKit.EKParticipant
import platform.EventKit.EKParticipantStatus
import platform.Foundation.NSBundle
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.Foundation.NSLocale
import platform.Foundation.NSOperatingSystemVersion
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSURL
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.preferredLanguages
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIDevice
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.NSObject

/** SideStore and AltStore give every app they install an address of its own, to find it again: "sidestore-app.optijd.…". */
internal val store: String? by lazy {
    val names = (NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleURLTypes") as? List<*>).orEmpty()
        .flatMap { (it as? Map<*, *>)?.get("CFBundleURLSchemes") as? List<*> ?: emptyList<Any>() }.map { it.toString() }
    listOf("SideStore", "AltStore").find { s -> names.any { it.startsWith(s.lowercase() + "-") } }
}

internal fun open(url: String, done: (Boolean) -> Unit = {}) {
    val address = NSURL.URLWithString(url) ?: return done(false)
    UIApplication.sharedApplication.openURL(address, emptyMap<Any?, Any>(), done)
}

/** What the shared part of the app asks, answered by iOS. [folder] = where the files of the app are. */
class IosPhone(private val folder: String, private val clock: AlarmClock) : Phone, AskingPhone {
    override val iphone = IPhone(UIDevice.currentDevice.systemVersion, clock.there, store)
    override val alarms get() = clock.there && !clock.refused
    override val reminds = Reminds(shake = false, light = false, voice = false)

    private val center get() = UNUserNotificationCenter.currentNotificationCenter()
    private var notifies = UNAuthorizationStatusNotDetermined
    private val locator by lazy { Locator() }
    private val events by lazy { EKEventStore() }

    /** Notifications can be switched off in Instellingen, and iOS only tells when you ask: each time the app opens. */
    fun look() = center.getNotificationSettingsWithCompletionHandler { notifies = it?.authorizationStatus ?: notifies }

    override fun may(what: Permit) = when (what) {
        Permit.ALARM -> clock.allowed
        Permit.NOTIFY -> notifies == UNAuthorizationStatusAuthorized
        Permit.LOCATION -> locator.allowed
        Permit.AGENDA -> EKEventStore.authorizationStatusForEntityType(EKEntityType.EKEntityTypeEvent) == EKAuthorizationStatusAuthorized
    }

    override suspend fun ask(what: Permit): Boolean = when (what) {
        Permit.ALARM -> {
            asked = !clock.refused
            val yes = suspendCancellableCoroutine { next -> clock.ask { next.resume(it) } }
            if (yes) askNotify() // for the reminders between the alarms
            yes
        }
        Permit.NOTIFY -> {
            asked = notifies == UNAuthorizationStatusNotDetermined
            askNotify()
        }
        Permit.LOCATION -> locator.ask()
        Permit.AGENDA -> suspendCancellableCoroutine { next ->
            val done = { yes: Boolean, _: NSError? -> next.resume(yes) }
            if (since(17)) events.requestFullAccessToEventsWithCompletion(done) else events.requestAccessToEntityType(EKEntityType.EKEntityTypeEvent, done)
        }
    }

    private suspend fun askNotify() = suspendCancellableCoroutine { next ->
        center.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { yes, _ ->
            notifies = if (yes) UNAuthorizationStatusAuthorized else UNAuthorizationStatusDenied
            next.resume(yes)
        }
    }

    private fun since(version: Long) = NSProcessInfo.processInfo.isOperatingSystemAtLeastVersion(cValue<NSOperatingSystemVersion> { majorVersion = version })

    /** iOS asks only once. Did you say no just now, then you don't want to see Instellingen as well. */
    private var asked = false
    override fun openSettings(what: Permit) {
        if (!asked) open(UIApplicationOpenSettingsURLString)
        asked = false
    }

    override fun trouble(): Trouble? = null // iOS makes sure that an alarm is loud enough and fills the screen
    override suspend fun here(): Fix? = locator.fix()

    override suspend fun appointments(): List<Appointment> = withContext(Dispatchers.Default) {
        if (!may(Permit.AGENDA)) return@withContext emptyList()
        val week = events.predicateForEventsWithStartDate(NSDate(), NSDate.dateWithTimeIntervalSinceNow(7 * 86_400.0), null)
        val zone = TimeZoneContext.System.currentTimeZone()
        events.eventsMatchingPredicate(week).filterIsInstance<EKEvent>().filter { e ->
            !e.allDay && e.status != EKEventStatusCanceled && e.start > nowMillis() &&
                e.attendees.orEmpty().filterIsInstance<EKParticipant>().none { it.isCurrentUser() && it.participantStatus == EKParticipantStatus.EKParticipantStatusDeclined }
        }.sortedBy { it.start }.take(6).map { e ->
            Appointment(e.title?.trim().orEmpty().ifEmpty { tr.appointment }, Instant.fromEpochMilliseconds(e.start).toLocalDateTime(zone), e.location.orEmpty())
        }.distinct()
    }

    private val EKEvent.start get() = ((startDate?.timeIntervalSince1970 ?: 0.0) * 1000).toLong()

    override fun openMaps(from: Spot, to: Spot, bike: Boolean): Boolean {
        open(mapsUrl(from, to, bike))
        return true
    }

    // An app can't choose from the sounds of an iPhone: the alarm has that of iOS, a reminder that of optijd.
    override suspend fun tones(what: Sounding) = emptyList<Tone>()
    override fun keep(what: Sounding, tone: Tone?) = Unit
    override fun listen(what: Sounding) = object : Listen {
        override fun play(tone: Tone?) = Unit
        override fun stop() = Unit
    }

    override fun remind(step: String, about: String, wait: Boolean) = post("test", step, about, sound = true)
    override suspend fun hasVoice() = true
    override fun installVoice() = Unit

    private val file = "$folder/taal"
    override var language: Language?
        get() = if (Files.exists(file)) Language.of(Files.readText(file)) else null
        set(choice) {
            try {
                if (choice == null) Files.delete(file) else Files.write(file, choice.code)
            } catch (_: IOException) { // disk full: then only for now
            }
            speak(choice)
        }

    /** The texts in your language, or else that of the phone. */
    fun speak(choice: Language? = language) {
        tr = Language.pick(choice?.code, NSLocale.preferredLanguages.map { it.toString().take(2) }).texts
    }
}

/** One place at a time: iOS answers through this object. On the main thread, where it is made. */
private class Locator : NSObject(), CLLocationManagerDelegateProtocol {
    private val manager = CLLocationManager().also {
        it.delegate = this
        it.desiredAccuracy = kCLLocationAccuracyNearestTenMeters
    }
    private var asked: ((Boolean) -> Unit)? = null
    private var found: ((CLLocation) -> Unit)? = null

    val allowed get() = manager.authorizationStatus.yes
    private val CLAuthorizationStatus.yes get() = this == kCLAuthorizationStatusAuthorizedWhenInUse || this == kCLAuthorizationStatusAuthorizedAlways

    suspend fun ask(): Boolean = withContext(Dispatchers.Main) {
        if (manager.authorizationStatus != kCLAuthorizationStatusNotDetermined) return@withContext allowed
        suspendCancellableCoroutine { next ->
            asked = { if (next.isActive) next.resume(it) }
            manager.requestWhenInUseAuthorization()
        }
    }

    /** An accurate fix from the last minute if there is one, otherwise the best within 10 seconds. */
    suspend fun fix(): Fix? = withContext(Dispatchers.Main) {
        if (!allowed) return@withContext null
        manager.location?.let(::fix)?.takeIf { it.ageMinutes < 1 && it.accuracy <= 100f }?.let { return@withContext it }
        var best: CLLocation? = null
        try {
            withTimeoutOrNull(10_000) {
                suspendCancellableCoroutine { next ->
                    found = { new ->
                        if (best.let { it == null || new.horizontalAccuracy < it.horizontalAccuracy }) best = new
                        if (new.horizontalAccuracy <= 50 && next.isActive) next.resume(Unit)
                    }
                    manager.startUpdatingLocation()
                }
            }
        } finally {
            manager.stopUpdatingLocation()
            found = null
        }
        best?.let(::fix)
    }

    private fun fix(l: CLLocation) = l.coordinate.useContents { Fix(latitude, longitude, l.horizontalAccuracy.toFloat(), (l.timestamp.timeIntervalSince1970 * 1000).toLong()) }

    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
        if (manager.authorizationStatus == kCLAuthorizationStatusNotDetermined) return
        asked?.invoke(allowed)
        asked = null
    }

    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) =
        didUpdateLocations.filterIsInstance<CLLocation>().filter { it.horizontalAccuracy >= 0 }.forEach { found?.invoke(it) }

    override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) = Unit // it goes on trying until the time is up
}
