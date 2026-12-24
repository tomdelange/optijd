package app.optijd.system

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Instances
import app.optijd.engine.Appointment
import app.optijd.lang.tr
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val AGENDA_PERMISSION = Manifest.permission.READ_CALENDAR

fun mayReadAgenda(context: Context) = context.checkSelfPermission(AGENDA_PERMISSION) == PackageManager.PERMISSION_GRANTED

/** Your first [max] appointments of the coming week: with a time, not cancelled or declined. Only read, never sent anywhere. */
suspend fun appointments(context: Context, max: Int = 6): List<Appointment> = withContext(Dispatchers.IO) {
    if (!mayReadAgenda(context)) return@withContext emptyList()
    val now = Instant.now()
    val uri = Instances.CONTENT_URI.buildUpon().appendPath("${now.toEpochMilli()}").appendPath("${now.plus(7, ChronoUnit.DAYS).toEpochMilli()}").build()
    val list = mutableListOf<Appointment>()
    try {
        context.contentResolver.query(
            uri, arrayOf(Instances.TITLE, Instances.BEGIN, Instances.EVENT_LOCATION),
            "${Instances.ALL_DAY} = 0 AND ${Instances.VISIBLE} = 1 AND ${Instances.BEGIN} > ${now.toEpochMilli()} AND " +
                "(${Instances.STATUS} IS NULL OR ${Instances.STATUS} != ${Events.STATUS_CANCELED}) AND " +
                "(${Instances.SELF_ATTENDEE_STATUS} IS NULL OR ${Instances.SELF_ATTENDEE_STATUS} != ${Attendees.ATTENDEE_STATUS_DECLINED})",
            null, "${Instances.BEGIN} ASC",
        )?.use { c ->
            while (c.moveToNext() && list.size < max) {
                val at = Instant.ofEpochMilli(c.getLong(1)).atZone(ZoneId.systemDefault()).toLocalDateTime()
                list += Appointment(c.getString(0)?.trim().orEmpty().ifEmpty { tr.appointment }, at, c.getString(2).orEmpty())
            }
        }
    } catch (_: RuntimeException) {
        // a phone without a (working) calendar: then there are none
    }
    list.distinct()
}
