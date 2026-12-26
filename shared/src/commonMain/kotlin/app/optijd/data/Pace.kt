package app.optijd.data

import app.optijd.time.nowMillis
import kotlinx.coroutines.delay

/** Answers of the last [ttl] ms by url: making the same list again asks nothing. */
class Answers(private val ttl: Long, private val now: () -> Long = ::nowMillis) {
    private val lock = Lock()
    private val kept = LinkedHashMap<String, Pair<Long, String>>()

    fun find(url: String): String? = lock.own { kept[url]?.takeIf { now() - it.first < ttl }?.second }

    fun keep(url: String, body: String) = lock.own {
        kept.remove(url)
        kept[url] = now() to body
        if (kept.size > 20) kept.remove(kept.keys.first())
    }
}

/**
 * Keeps count of what a server allows. Transitous (measured Dec 2026): about 11 questions at once, then it makes you
 * wait 3 seconds for each next one. Questions that can wait leave [take]'s reserve for your next list.
 */
class Budget(private val size: Int = 11, private val refill: Long = 3000, private val now: () -> Long = ::nowMillis) {
    private val lock = Lock()
    private var left = size.toDouble()
    private var at = now()

    /** Counts one question; first waits until there are more than [reserve] left. 0 = never wait. */
    suspend fun take(reserve: Int = 0) {
        while (true) delay(tryTake(reserve) ?: return)
    }

    /** Null = go ahead, otherwise how long to wait. */
    fun tryTake(reserve: Int): Long? = lock.own {
        val t = now()
        left = minOf(size.toDouble(), left + (t - at).coerceAtLeast(0) / refill.toDouble())
        at = t
        if (reserve > 0 && left < reserve + 1) ((reserve + 1 - left) * refill).toLong() + 1
        else {
            left = maxOf(0.0, left - 1)
            null
        }
    }
}
