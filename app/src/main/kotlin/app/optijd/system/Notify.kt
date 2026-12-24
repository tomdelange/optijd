package app.optijd.system

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import app.optijd.MainActivity
import app.optijd.R

private const val CHANNEL = "vertraging"

/** Android 13+ asks you; before that it is always allowed (unless you switched it off). */
val notifyPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null

fun mayNotify(context: Context): Boolean =
    (notifyPermission == null || context.checkSelfPermission(notifyPermission) == PackageManager.PERMISSION_GRANTED) &&
        context.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() == true

/** One notification: new news replaces the old. A tap opens the list. */
fun notify(context: Context, title: String, text: String) {
    if (!mayNotify(context)) return
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
        NotificationChannel(CHANNEL, "Vertraging en uitval", NotificationManager.IMPORTANCE_HIGH).apply { description = "Als je trein te laat is of niet rijdt" },
    )
    val open = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    manager.notify(
        1,
        Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify).setContentTitle(title).setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER).build(),
    )
}

/** Android 14+: may the alarm fill the screen? On unless you or the maker of the phone switched it off. */
fun mayFillScreen(context: Context) =
    Build.VERSION.SDK_INT < 34 || context.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() == true

/** Android's own screen for optijd's notifications: once refused, only you can switch them on there. */
fun openNotifySettings(context: Context) = try {
    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
} catch (_: ActivityNotFoundException) {
}
