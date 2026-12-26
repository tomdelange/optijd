package app.optijd.phone

import app.optijd.data.Store
import app.optijd.engine.Maker
import app.optijd.engine.TrainSource
import app.optijd.time.at
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime
import platform.BackgroundTasks.BGAppRefreshTaskRequest
import platform.BackgroundTasks.BGTaskScheduler
import platform.Foundation.NSBundle
import platform.Foundation.NSDate
import platform.Foundation.dateWithTimeIntervalSince1970

/** Looks when iOS lets it: not before the time asked, but often later, and only if you use the app now and then. */
class IosKeeper(store: Store, trains: TrainSource, maker: Maker, ringer: Ringer, phone: Phone) : Keeper(store, trains, maker, ringer, phone) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** SideStore gives the app another id, and changes this name in Info.plist along with it. With the old name nothing would ever happen. */
    private val name = (NSBundle.mainBundle.objectForInfoDictionaryKey("BGTaskSchedulerPermittedIdentifiers") as? List<*>)?.firstOrNull() as? String

    /** Before the app has started, or iOS does not accept it. */
    fun register() {
        BGTaskScheduler.sharedScheduler.registerForTaskWithIdentifier(name ?: return, null) { task ->
            val job = scope.launch {
                wake()
                task?.setTaskCompletedWithSuccess(true)
            }
            task?.expirationHandler = {
                job.cancel()
                task.setTaskCompletedWithSuccess(false)
            }
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    override fun wakeAt(time: LocalDateTime?) {
        val scheduler = BGTaskScheduler.sharedScheduler
        if (time == null) return scheduler.cancelAllTaskRequests()
        val request = BGAppRefreshTaskRequest(name ?: return)
        request.earliestBeginDate = NSDate.dateWithTimeIntervalSince1970(time.at().toEpochMilliseconds() / 1000.0)
        scheduler.submitTaskRequest(request, null)
    }

    override fun notify(title: String, text: String) = post("nieuws", title, text, sound = true)
}
