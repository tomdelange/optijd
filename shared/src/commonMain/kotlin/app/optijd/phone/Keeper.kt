package app.optijd.phone

import app.optijd.data.Store
import app.optijd.engine.Maker
import app.optijd.engine.News
import app.optijd.engine.TrainSource
import app.optijd.engine.active
import app.optijd.engine.belongsTo
import app.optijd.engine.brokenNews
import app.optijd.engine.compute
import app.optijd.engine.delayNews
import app.optijd.engine.dueRepeat
import app.optijd.engine.nextCheck
import app.optijd.engine.rescued
import app.optijd.engine.searchUntil
import app.optijd.engine.trip
import app.optijd.engine.watchable
import app.optijd.engine.withLive
import app.optijd.model.PlanInput
import app.optijd.model.Trip
import app.optijd.time.clock
import app.optijd.time.now
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalDateTime

/**
 * Keeps the list right: gets the weekly list ready and follows your train. Every minute while optijd is on the screen,
 * and otherwise now and then (see [nextCheck]), as often as the phone allows.
 */
abstract class Keeper(private val store: Store, private val trains: TrainSource, private val maker: Maker, private val ringer: Ringer, private val phone: Phone) {
    private val busy = Mutex()
    @Volatile private var visible = false

    /** Runs while the app is on the screen. */
    suspend fun watch() {
        visible = true
        try {
            while (true) {
                check()
                delay(60_000)
            }
        } finally {
            visible = false
            schedule()
        }
    }

    /** One look: weekly list, then live info. Without internet nothing changes. */
    suspend fun check() = busy.withLock {
        attempt { prepare() }
        attempt { follow() }
    }

    private suspend fun prepare() {
        val now = LocalDateTime.now()
        val data = store.data.value
        val (repeat, at) = dueRepeat(data.repeats, data.last, now) ?: return
        val dest = data.destination(repeat.dest.id) ?: repeat.dest
        var from = data.place(repeat.from.id) ?: repeat.from
        if (from.here) {
            val here = phone.here() ?: return // with the app closed the phone does not tell: then as soon as you open it
            from = from.copy(lat = here.lat, lon = here.lon)
        }
        if (from.spot == null || dest.spot == null) return
        val list = maker.search(data.newList(from, dest, at, repeat.by, repeat.templateId) ?: return, repeat.travel, data.settings.bike(repeat.electric))
        if (list.compute() == null) return
        store.update { if (it.last == data.last) it.copy(last = list, activeTemplate = list.templateId) else it } // not over a list you just made
        ringer.trainChanged(store.data.value.last)
    }

    private suspend fun follow() {
        val list = store.data.value.last ?: return
        val old = list.trip()?.takeIf { it.watchable(LocalDateTime.now()) } ?: return
        val new = trains.refresh(old) ?: return
        if (new.broken) return replace(list, old, new)
        val news = list.delayNews(store.data.value.told, old, new)
        var done = false
        store.update { d ->
            done = d.last === list
            if (done) d.copy(last = list.withLive(old, new), told = news?.told ?: d.told?.takeIf { it.trip.isNotEmpty() }) else d
        }
        if (done) tell(news, ringer.trainChanged(store.data.value.last))
    }

    /** Your train does not run, or you miss the change: another trip in the list. */
    private suspend fun replace(list: PlanInput, old: Trip, broken: Trip) {
        val now = LocalDateTime.now()
        val known = list.withLive(old, broken)
        val fresh = attempt { maker.others(known, known.searchUntil(broken, now)) }
        val after = fresh?.rescued(broken, now) ?: known.rescued(broken, now)
        val news = list.brokenNews(broken, after, now, searched = fresh != null)
        var done = false
        store.update { d ->
            done = d.last === list && d.told != news.told
            // No answer: the list stays as it was, so the next look tries again.
            if (done) d.copy(last = after ?: if (fresh == null) list else known, told = news.told) else d
        }
        if (done) tell(news, ringer.trainChanged(store.data.value.last))
    }

    /** A notification, but not when you are looking at the list yourself. [alarm] = what that means for your alarm. */
    private fun tell(news: News?, alarm: String) {
        val list = store.data.value.last ?: return
        if (news != null && !visible && store.data.value.settings.notify) notify("${list.dest.name} · ${list.arriveBy.clock()}", news.text + alarm)
    }

    /** Sets the next look with the app closed. */
    fun schedule() {
        val data = store.data.value
        val alarmOn = ringer.alarms.value.any { a -> data.last?.let(a::belongsTo) == true && a.active(data.settings.chime.on) } // has to follow the train
        val watch = alarmOn || data.settings.notify && phone.may(Permit.NOTIFY)
        wakeAt(nextCheck(data.last, data.repeats, watch, LocalDateTime.now()))
    }

    /** Have the phone call [wake] at that time; null = no need any more. */
    protected abstract fun wakeAt(time: LocalDateTime?)

    /** A notification; new news replaces the old. A tap opens the list. */
    protected abstract fun notify(title: String, text: String)

    /** With the app closed: look, and set the next time. */
    suspend fun wake() {
        try {
            val _ = withTimeoutOrNull(25_000) { check() }
        } finally {
            schedule()
        }
    }

    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null // no internet or a busy server: next time
    }
}
