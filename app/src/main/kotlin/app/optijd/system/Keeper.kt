package app.optijd.system

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.optijd.OptijdApp
import app.optijd.data.Store
import app.optijd.engine.Maker
import app.optijd.engine.TrainSource
import app.optijd.phone.Keeper
import app.optijd.phone.Phone
import app.optijd.phone.Ringer
import app.optijd.time.at
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime

/** Looks with an alarm that does not wake a sleeping phone more than Android allows. */
class AndroidKeeper(private val app: Application, store: Store, trains: TrainSource, maker: Maker, ringer: Ringer, phone: Phone) :
    Keeper(store, trains, maker, ringer, phone) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun wakeAt(time: LocalDateTime?) {
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        val intent = PendingIntent.getBroadcast(app, 0, Intent(app, CheckReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (time == null) manager.cancel(intent) else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time.at().toEpochMilliseconds(), intent)
    }

    override fun notify(title: String, text: String) = notify(app, title, text)

    /** From [CheckReceiver]: look, and set the next alarm. */
    internal fun wake(done: () -> Unit) = scope.launch {
        try {
            wake()
        } finally {
            done()
        }
    }
}

/** The alarm of [AndroidKeeper] rings; also after a restart of the phone or an update, when Android has forgotten it. */
class CheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val keeper = (context.applicationContext as OptijdApp).keeper
        if (intent.action != null) return keeper.schedule()
        val pending = goAsync()
        keeper.wake(pending::finish)
    }
}
