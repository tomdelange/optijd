package app.optijd

import android.app.Application
import android.content.res.Configuration
import android.os.UserManager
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
import app.optijd.system.AndroidKeeper
import app.optijd.system.AndroidPhone
import app.optijd.system.Languages
import app.optijd.system.AndroidRinger
import app.optijd.system.AndroidUpdater

/** App-wide singletons; small enough that no DI framework is needed. */
class OptijdApp : Application() {
    val store by lazy { Store("$filesDir/optijd.json") }
    val version: String by lazy { packageManager.getPackageInfo(packageName, 0).versionName ?: "dev" }

    /** One client for all servers. Transitous asks every app to say who it is and where to find it. */
    private val http by lazy { Http("optijd/$version (+https://github.com/tomdelange/optijd)") }
    val transitous by lazy { Transitous(http) }
    private val valhalla by lazy { Valhalla(http) }
    private val car by lazy {
        Car(valhalla, Roadworks("$cacheDir/works.txt.gz", { http.load(Roadworks.URL) }), { Files.asset("jams.bin") })
    }
    val maker by lazy { Maker(transitous, car, Cycling(valhalla, OpenMeteo(http))) }

    /** In the part of the storage that is open before you unlock the phone. */
    val openFolder: String by lazy { createDeviceProtectedStorageContext().filesDir.path }
    val ringer by lazy {
        AndroidRinger(this, AlarmStore("$openFolder/wekkers.json")) {
            // The settings can only be read once the phone is unlocked.
            getSystemService(UserManager::class.java).isUserUnlocked && store.data.value.settings.chime.on
        }
    }
    val keeper by lazy { AndroidKeeper(this, store, transitous, maker, ringer, AndroidPhone(this)) }
    val places by lazy { Places(http, transitous) }
    val updater by lazy { AndroidUpdater(this, http, version) }

    override fun onCreate() {
        super.onCreate()
        app.optijd.ui.look.assets = assets
        Files.assets = { name -> assets.open(name).use { it.readBytes() } }
        Languages.refresh(this)
    }

    /** The phone got another language: Android makes the screens again by itself. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Languages.refresh(this)
    }
}
