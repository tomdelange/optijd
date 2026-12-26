package app.optijd.time

import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaDayOfWeek
import kotlinx.datetime.toJavaLocalDate

actual fun LocalDate.words(pattern: String, tag: String): String = toJavaLocalDate().format(DateTimeFormatter.ofPattern(pattern, Locale.forLanguageTag(tag)))

actual fun DayOfWeek.short(tag: String): String = toJavaDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.forLanguageTag(tag))
