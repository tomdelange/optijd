package app.optijd.engine

import app.optijd.model.AlarmSet
import app.optijd.model.PlanInput
import java.time.LocalDateTime

/** Can the clock app set an alarm for this moment? */
enum class AlarmCheck { OK, TOO_EARLY, PAST }

/**
 * The clock app only takes a time, not a date, and rings the next time it is that late: at most 24 hours ahead.
 * On Monday, "Wednesday 07:10" would ring on Tuesday.
 */
fun checkAlarm(at: LocalDateTime, now: LocalDateTime): AlarmCheck = when {
    !at.isAfter(now) -> AlarmCheck.PAST
    at.isAfter(now.plusDays(1)) -> AlarmCheck.TOO_EARLY
    else -> AlarmCheck.OK
}

/**
 * The alarm was set for this trip (same destination, same day) but the list now starts at another time, [wakeUp].
 * Not for another destination or day: that alarm is meant for something else. Not once it has rung.
 */
fun AlarmSet.outdated(input: PlanInput, wakeUp: LocalDateTime, now: LocalDateTime): Boolean =
    at.isAfter(now) && at != wakeUp && destId == input.dest.id && arriveBy.toLocalDate() == input.arriveBy.toLocalDate()
