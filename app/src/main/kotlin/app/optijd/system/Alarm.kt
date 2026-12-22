package app.optijd.system

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import java.time.LocalDateTime

/** Sets an alarm in the phone's own clock app. The clock app picks the next occurrence of that time. */
fun setAlarm(context: Context, at: LocalDateTime, message: String): Boolean = try {
    context.startActivity(
        Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, at.hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, at.minute)
            .putExtra(AlarmClock.EXTRA_MESSAGE, message)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true),
    )
    true
} catch (_: ActivityNotFoundException) {
    false
}

/** Opens the clock app on its alarms, to switch an old one off (an app can't do that itself). */
fun showAlarms(context: Context): Boolean = try {
    context.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS))
    true
} catch (_: ActivityNotFoundException) {
    false
}
