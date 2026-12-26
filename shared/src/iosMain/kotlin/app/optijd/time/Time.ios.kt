package app.optijd.time

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toNSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.NSTimeZone
import platform.Foundation.timeZoneForSecondsFromGMT

private val formats = HashMap<String, NSDateFormatter>()

actual fun LocalDate.words(pattern: String, tag: String): String = formats.getOrPut("$tag $pattern") {
    NSDateFormatter().apply {
        locale = NSLocale(tag)
        timeZone = NSTimeZone.timeZoneForSecondsFromGMT(0)
        dateFormat = pattern
    }
}.stringFromDate(LocalDateTime(this, LocalTime(12, 0)).at(TimeZone.UTC).toNSDate())

actual fun DayOfWeek.short(tag: String): String = LocalDate(2024, 1, number).words("EEE", tag) // 1 January 2024 was a Monday
