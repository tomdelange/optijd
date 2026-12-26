package app.optijd.time

import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.offsetIn
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

// The time of the clock on the wall, for Android and iPhone. Everything in the app counts in local time.

fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()

fun LocalDateTime.Companion.now(): LocalDateTime = Clock.System.now().toLocalDateTime(TimeZoneContext.System.currentTimeZone())
fun LocalDate.Companion.now(): LocalDate = LocalDateTime.now().date
fun LocalTime.Companion.now(): LocalTime = LocalDateTime.now().time

/** The clock moved by [by]; summer time plays no part, as with the clock on the wall. */
private fun LocalDateTime.moved(by: Duration) = (toInstant(TimeZone.UTC) + by).toLocalDateTime(TimeZone.UTC)

fun LocalDateTime.plusSeconds(n: Long) = moved(n.seconds)
fun LocalDateTime.minusSeconds(n: Long) = moved(-n.seconds)
fun LocalDateTime.plusMinutes(n: Long) = moved(n.minutes)
fun LocalDateTime.minusMinutes(n: Long) = moved(-n.minutes)
fun LocalDateTime.plusHours(n: Long) = moved(n.hours)
fun LocalDateTime.minusHours(n: Long) = moved(-n.hours)
fun LocalDateTime.plusDays(n: Long) = moved(n.days)
fun LocalDateTime.minusDays(n: Long) = moved(-n.days)
fun LocalDate.plusDays(n: Long) = plus(n, DateTimeUnit.DAY)
fun LocalDate.minusDays(n: Long) = plusDays(-n)
fun LocalTime.minusHours(n: Long) = LocalTime.fromNanosecondOfDay((toNanosecondOfDay() - n * HOUR).mod(24 * HOUR))
private const val HOUR = 3_600_000_000_000L

fun LocalDateTime.isAfter(o: LocalDateTime) = this > o
fun LocalDateTime.isBefore(o: LocalDateTime) = this < o
fun LocalDate.isAfter(o: LocalDate) = this > o
fun LocalTime.isBefore(o: LocalTime) = this < o

/** "07:20:35" → "07:20:00" */
fun LocalTime.wholeMinute() = LocalTime(hour, minute)
fun LocalDateTime.wholeMinute() = LocalDateTime(date, time.wholeMinute())

/** From [a] to [b] in whole minutes; less than one is 0, before [a] is negative. */
fun minutesBetween(a: LocalDateTime, b: LocalDateTime): Long = between(a, b).inWholeSeconds / 60
fun between(a: LocalDateTime, b: LocalDateTime): Duration = b.toInstant(TimeZone.UTC) - a.toInstant(TimeZone.UTC)

/** The moment this clock time is in [zone]. A time that the start of summer time skips is that much later. */
fun LocalDateTime.at(zone: TimeZone = TimeZoneContext.System.currentTimeZone()): Instant = toInstant(zone, TransitionHandler.USE_OFFSET_BEFORE)

/** "2026-12-26T09:00+01:00" */
fun LocalDateTime.withOffset(zone: TimeZone): String = LocalDateTime(date, LocalTime(hour, minute, second)).let { "$it${it.at(zone).offsetIn(zone)}" }

/** "07:05" */
fun LocalTime.clock() = "${two(hour)}:${two(minute)}"
fun LocalDateTime.clock() = time.clock()
private fun two(n: Int) = n.toString().padStart(2, '0')

/** Monday = 1 … Sunday = 7. */
val DayOfWeek.number get() = ordinal + 1

/** The day as [pattern] says ("EEE d MMM"), in the language [tag] ("nl-NL"): "za 26 dec". */
expect fun LocalDate.words(pattern: String, tag: String): String

/** "ma" */
expect fun DayOfWeek.short(tag: String): String
