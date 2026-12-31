package app.optijd

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.window.ComposeUIViewController
import app.optijd.data.AlarmStore
import app.optijd.data.Car
import app.optijd.data.Cycling
import app.optijd.data.Files
import app.optijd.data.Http
import app.optijd.data.OpenMeteo
import app.optijd.data.Places
import app.optijd.data.Roadworks
import app.optijd.data.Store
import app.optijd.data.Transitous
import app.optijd.data.Valhalla
import app.optijd.engine.Maker
import app.optijd.phone.AlarmClock
import app.optijd.phone.IosKeeper
import app.optijd.phone.IosPhone
import app.optijd.phone.IosRinger
import app.optijd.phone.IosUpdater
import app.optijd.phone.LocalPhone
import app.optijd.phone.LocalRestart
import app.optijd.ui.AppRoot
import app.optijd.ui.look.Looks
import app.optijd.ui.theme.OptijdTheme
import app.optijd.ui.theme.onBars
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSBundle
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.UIKit.UIViewController

/** The iPhone app; iosApp/Sources/App.swift makes one and tells it what happens. */
class Optijd(clock: AlarmClock) {
    private val folder = folder(NSApplicationSupportDirectory)
    private val version = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "dev"
    private val store = Store("$folder/optijd.json")
    private val phone = IosPhone(folder, clock)

    /** One client for all servers. Transitous asks every app to say who it is and where to find it. */
    private val http = Http("optijd/$version (+https://github.com/tomdelange/optijd)")
    private val transitous = Transitous(http)
    private val valhalla = Valhalla(http)
    private val car = Car(valhalla, Roadworks("${folder(NSCachesDirectory)}/works.txt.gz", { http.load(Roadworks.URL) }), { Files.asset("jams.bin") })
    private val maker = Maker(transitous, car, Cycling(valhalla, OpenMeteo(http)))
    private val ringer = IosRinger(AlarmStore("$folder/wekkers.json"), clock) { store.data.value.settings.chime }
    private val keeper = IosKeeper(store, transitous, maker, ringer, phone)
    private val updater = IosUpdater(http, version)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watching: Job? = null

    /** Before the app has started; also when iOS starts it for a moment in the background. */
    fun start() {
        phone.speak()
        phone.look()
        keeper.register()
        Looks.load(folder)
        Looks.opened()
    }

    /** [light] hears whether the clock and the battery on top have to be white. */
    fun screen(light: (Boolean) -> Unit): UIViewController {
        onBars = light
        return ComposeUIViewController {
            var there by remember { mutableStateOf(true) } // away for a moment: everything is made again in the other language
            LaunchedEffect(there) {
                if (!there) {
                    withFrameNanos {}
                    there = true
                }
            }
            val kept = rememberSaveableStateHolder() // and you are back where you were
            CompositionLocalProvider(LocalPhone provides phone, LocalRestart provides { there = false }) {
                OptijdTheme { if (there) kept.SaveableStateProvider("app") { AppRoot(store, maker, Places(http, transitous), updater, ringer) } }
            }
        }
    }

    /** The app comes on the screen. */
    fun opened() {
        phone.look()
        Looks.back()
        ringer.schedule()
        watching?.cancel()
        watching = scope.launch { keeper.watch() }
    }

    /** The app goes to the background. */
    fun closed() {
        watching?.cancel()
        Looks.left()
    }

    /** You tapped "Ik ben wakker" on the alarm of [step]. */
    fun awake(step: String, done: () -> Unit) = ringer.awake(step, done)

    private companion object {
        @OptIn(ExperimentalForeignApi::class)
        fun folder(kind: NSSearchPathDirectory): String = (NSSearchPathForDirectoriesInDomains(kind, NSUserDomainMask, true).first() as String)
            .also { NSFileManager.defaultManager.createDirectoryAtPath(it, true, null, null) }
    }
}
