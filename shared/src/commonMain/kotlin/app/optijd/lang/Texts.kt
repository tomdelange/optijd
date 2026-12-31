package app.optijd.lang

import app.optijd.data.fixed
import app.optijd.model.Travel
import kotlin.concurrent.Volatile
import kotlin.math.roundToInt

/** How you travel yourself. */
enum class Way { DRIVE, CYCLE, WALK }

/** What takes you along. */
enum class Vehicle { TRAIN, BUS, TRAM, METRO, FERRY }

/**
 * Every text of the app. One object per language; a text that is missing somewhere does not compile. Rules: short and
 * matter-of-fact, times are ready-made ("08:13"), and names of places are only used where any name fits.
 */
interface Texts {
    /** "nl-NL" */
    val tag: String
    val dayPattern get() = "EEE d MMM"

    // On buttons and in dialogs
    val save: String
    val delete: String
    val cancel: String
    val add: String
    val adjust: String
    val back: String
    val done: String
    val later: String
    val again: String
    val open: String
    val show: String
    val choose: String
    val chosen: String
    val clear: String
    val install: String
    val expanded: String
    val collapsed: String
    val minutes: String
    fun less(minutes: Int): String
    fun more(minutes: Int): String
    fun deleteAsk(name: String): String
    /** "07:10, 07:20 en 07:30" */
    fun and(times: List<String>): String

    // Travelling
    fun vehicle(v: Vehicle): String
    fun track(v: Vehicle, number: String): String
    /** "Fietsen naar Alkmaar Noord", "Lopen naar huis". */
    fun go(way: Way, place: String): String
    /** "Je bent op school"; for a name we don't know a sentence that always fits: "Huidige plek: Sanne". */
    fun youAreAt(place: String): String
    fun transfers(n: Int): String
    fun change(station: String, minutes: Long): String
    fun toward(headsign: String): String
    fun driving(minutes: Int): String
    fun jam(minutes: Int, road: String?): String
    val noJam: String
    fun works(minutes: Int): String
    val roadClosed: String
    val noWorks: String
    fun cycling(minutes: Int): String
    /** Minutes extra because the wind is against you. */
    fun headwind(minutes: Int): String
    val noHeadwind: String
    /** There is no forecast (yet). */
    val noWind: String
    val byFerry: String
    /** "9,2 km"; from 10 km in whole ones. */
    fun distance(metres: Int): String
    val doesNotRun: String
    val runsOnTime: String
    val noLive: String
    val inTime: String
    val tight: String
    val tooLate: String
    val earlierTrip: String
    val laterTrip: String
    val lessInfo: String
    val moreInfo: String

    // Messages about a trip. [Ride] below: "Trein van 08:13"
    fun ride(v: Vehicle, time: String): String
    fun delayedLate(ride: String, minutes: Int, there: String): String
    fun delayedInTime(ride: String, minutes: Int): String
    fun onTimeAgain(ride: String): String
    fun cancelled(ride: String): String
    fun missedChange(station: String): String
    val tripGone: String
    val noOtherTrip: String
    val searchLater: String
    /** [ride] null = the whole way by yourself, leaving at [leave]. */
    fun newTrip(ride: String?, leave: String, there: String, late: Boolean): String
    fun stepAt(step: String, time: String): String
    fun alarmNow(time: String): String
    fun alarmStays(time: String): String
    val channelDelay: String
    val channelDelayInfo: String

    // When something does not work
    val routePlanner: String
    fun noConnection(service: String): String
    fun busy(service: String): String
    fun serviceError(service: String, code: Int): String
    val downloadFailed: String
    fun downloadCode(code: Int): String
    val downloadBroken: String
    val dataRestored: String
    val dataLost: String

    // Alarms and reminders
    val alarm: String
    val extraAlarm: String
    val channelAlarmInfo: String
    val stop: String
    val awake: String
    fun ringInfo(next: String, all: String, many: Boolean): String
    fun alarms(n: Int): String
    fun reminders(n: Int): String
    val noAlarms: String
    val noAlarmsHint: String
    val alarmsPast: String
    fun planChanged(time: String): String
    fun alarmsForOther(time: String): String
    val allowExact: String
    val allowScreen: String
    val volumeZero: String
    val exampleAlarm: String
    val test: String
    val channelReminderInfo: String

    // Main screen
    val settings: String
    val routine: String
    val noPlan: String
    val startHint: String
    val editRoutine: String
    val searchingMore: String
    val noTripInTime: String
    val mapsFailed: String
    /** You wanted to take the bus to the train, but this trip starts on foot. */
    val noBus: String
    val skipped: String
    val skip: String
    val putBack: String
    val backToRoutine: String
    val everyWeek: String
    val comesBack: String
    val letComeBack: String
    fun weekly(place: String, time: String, from: String): String
    val weeklyInfo: String
    val stopWeekly: String
    val here: String
    val inaccurate: String
    val notAtPlace: String
    fun chooseWhere(name: String): String
    val noLocation: String
    val allowLocation: String
    val tripsFailed: String
    fun noTripTo(name: String): String
    val car: String
    /** Which bike, next to each other: "Gewoon", "E-bike". */
    val plainBike: String
    val electricBike: String
    val train: String
    val whereTo: String
    val newDestinationMenu: String
    val whenThere: String
    val today: String
    val tomorrow: String
    val date: String
    val other: String
    val from: String
    val newPlaceMenu: String
    val locating: String
    val autoChoose: String
    val jamsIncluded: String
    val searching: String
    val makePlan: String
    fun whereIs(title: String): String
    val addressOrPlace: String
    val searchAddress: String
    val onlyOnce: String
    val keep: String
    val showAgenda: String
    val dontUse: String
    val fromAgenda: String
    val appointment: String

    // Places and searching
    val newFrom: String
    val fromPlace: String
    val nameOfPlace: String
    val newDestination: String
    val destination: String
    val nameOfDestination: String
    val toFirstStop: String
    val margin: String
    val bike: String
    val walk: String
    fun nothingFound(query: String): String
    val searchFailed: String
    val iAmHere: String
    val locationNotFound: String
    fun myLocation(metres: Int): String
    val isSet: String
    val location: String
    val tapToSearch: String
    val search: String

    // Routine editor
    val new: String
    val rename: String
    val deleteRoutine: String
    val drag: String
    val removeStep: String
    val alarmAfter: String
    fun alarmAfterStep(step: String): String
    val removeAlarm: String
    val addStep: String
    val addAlarm: String
    fun total(minutes: Int): String
    val newRoutineName: String
    val routineName: String
    val newStep: String
    val stepName: String
    fun alarmAt(step: String): String
    val afterStart: String
    fun goesOff(minutes: Int, step: String?): String

    // Settings: how it looks
    val looks: String
    val glass: String // how much you see through the blocks
    val glassReset: String
    val lookStandard: String
    val lookModern: String
    val lookMinimal: String
    val lookRetro: String
    val lookCyber: String
    val lookNature: String
    val lookGalaxy: String
    val lookCustom: String
    val sky: String // the title above skyPhoto and skyLive
    val skyPhoto: String
    val skyLive: String
    val ofPhone: String // under sky too: the background of your phone
    val ownPhoto: String
    val choosePhoto: String
    val otherPhoto: String
    val framePhoto: String
    val photoFailed: String
    val region: String
    val jungle: String
    val polar: String
    val forest: String
    val ocean: String
    val desert: String
    val shuffle: String
    val shuffleInfo: String
    val colors: String
    val aurora: String
    val sunset: String
    val lagoon: String
    val blossom: String
    val citrus: String
    val graphite: String
    val backdrop: String
    val likePhone: String
    val likePhoneInfo: String

    // Settings
    val language: String
    val phoneLanguage: String
    val whichTrip: String
    val sleepLongest: String
    val sleepLongestInfo: String
    val direct: String
    fun directInfo(minutes: Int): String
    val atMostEarlier: String
    val appliesNow: String
    val atStation: String
    val extraTime: String
    val extraTimeInfo: String
    val weight: String
    val weightZero: String
    fun weightInfo(one: String, fifteen: String): String
    val byBike: String
    fun speed(kmh: Int): String
    /** What 10 km takes at both speeds. */
    fun speedInfo(plain: Int, electric: Int): String
    val alarmInfo: String
    val phoneSound: String
    val testAlarm: String
    val ringsSoon: String
    fun testIn(seconds: Int): String
    val reminders: String
    val reminderPerStep: String
    val reminderPerStepInfo: String
    val sound: String
    val soundInfo: String
    val standard: String
    val vibrate: String
    val vibrateInfo: String
    val screenOn: String
    val screenOnInfo: String
    val readAloud: String
    val readAloudInfo: String
    val noVoice: String
    val testReminder: String
    val testNow: String
    val allOff: String
    val noWeekly: String
    fun weeklyRow(days: String, from: String, travel: Travel): String
    val dropWeekly: String
    fun dropWeeklyAsk(name: String): String
    val notifyAndAgenda: String
    val delayNotice: String
    val delayNoticeInfo: String
    val agenda: String
    val agendaInfo: String
    val experimental: String
    val moreChoices: String
    fun moreChoicesInfo(few: Int): String
    val updates: String
    fun version(v: String): String
    val checkUpdate: String
    val checkingUpdate: String
    fun upToDate(v: String): String
    fun versionOut(v: String): String
    fun afterUpdate(v: String): String
    fun updateTo(v: String): String
    val allowInstall: String
    fun downloading(percent: Int): String
    val installing: String
    val checkFailed: String
    val updateFailed: String
    val updateCancelled: String
    fun installFailed(why: String?): String
    // On an iPhone
    val iphone: String
    val iphoneSteps: String
    /** [store] = SideStore or AltStore. */
    fun viaStore(store: String): String
    fun renews(store: String): String
    val newerIos: String
    fun hasIos(version: String): String
    fun oldIos(version: String): String
    val alarmsAllowed: String
    val alarmsAllowedInfo: String
    /** What happens when you don't follow the guide: set the alarms yourself. */
    val iphoneElse: String
    fun setYourself(times: String): String
    val delayNoticeIPhone: String
    val guide: String
    val guideUrl get() = "https://github.com/tomdelange/optijd/blob/main/docs/iphone.en.md"
    val understood: String
    val allow: String

    val about: String
    val aboutTrips: String
    val aboutTripsInfo: String
    val donate: String
    val donateInfo: String
    val aboutCar: String
    val aboutCarInfo: String
    val aboutWind: String
    val aboutWindInfo: String
    val aboutJams: String
    val aboutJamsInfo: String
    val aboutAddresses: String
    val aboutAddressesInfo: String
    val aboutLooks: String
    val aboutLooksInfo: String
    val sourceCode: String
    val sourceCodeInfo: String
    fun credits(v: String): String
    val improveMap: String

    // Welcome screen, and what a new user starts with
    val welcome: String
    val whereHome: String
    val useMyLocation: String
    val welcomeInfo: String
    val home: String
    val school: String
    val morning: String
    val getUp: String
    val getDressed: String
    val brushTeeth: String
    val goDown: String
}

/** The languages of the app, by their own name. The first one is the language it was written in. */
enum class Language(val label: String, val texts: Texts) {
    NL("Nederlands", Dutch), EN("English", English), DE("Deutsch", German), FR("Français", French), ES("Español", Spanish), PL("Polski", Polish);

    val code = name.lowercase()

    companion object {
        fun of(code: String?) = entries.find { it.code == code }

        /** Your choice, else the first language of the phone that we have, else English. */
        fun pick(choice: String?, phone: List<String>) = of(choice) ?: phone.firstNotNullOfOrNull(::of) ?: EN
    }
}

/** The texts in the language of now. Set by system/Languages before anything is shown. */
@Volatile
var tr: Texts = Dutch

private val HOME = setOf("thuis", "huis", "mijn huis", "home", "my home", "zuhause", "zu hause", "maison", "chez moi", "à la maison", "casa", "mi casa", "dom", "w domu")

/** Home in any language: you may have named it before you changed the language. */
fun isHome(place: String) = place.trim().lowercase() in HOME

/** The button that changes a list, in a sentence. iOS only has ✏ as a coloured picture, so there it is the one next to it: ✎. */
internal expect val PENCIL: String

/** "9,2 km", "14 km" */
internal fun kilometres(metres: Int, point: Char) = (if (metres < 9950) fixed(metres / 1000.0, 1).replace('.', point) else "${(metres / 1000.0).roundToInt()}") + " km"
