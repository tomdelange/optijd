package app.optijd

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

fun LocalDateTime.withHour(h: Int) = LocalDateTime(date, LocalTime(h, minute, second, nanosecond))
fun LocalDateTime.withMinute(m: Int) = LocalDateTime(date, LocalTime(hour, m, second, nanosecond))
