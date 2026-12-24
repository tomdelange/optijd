package app.optijd

import android.app.Application
import android.content.res.Configuration
import android.os.UserManager
import app.optijd.data.AlarmStore
import app.optijd.data.Car
import app.optijd.data.Http
import app.optijd.data.Places
import app.optijd.data.Releases
import app.optijd.data.Roadworks
import app.optijd.data.Store
import app.optijd.data.Transitous
import app.optijd.engine.Maker
import app.optijd.system.Keeper
import app.optijd.system.Languages
import app.optijd.system.Ringer
import app.optijd.system.Updater
import java.io.File

/** App-wide singletons; small enough that no DI framework is needed. */
class OptijdApp : Application() {
    val store by lazy { Store(File(filesDir, "optijd.json")) }
    val version: String by lazy { packageManager.getPackageInfo(packageName, 0).versionName ?: "dev" }

    /** One client for all servers. Transitous asks every app to say who it is and where to find it. */
    private val http by lazy { Http("optijd/$version (+https://github.com/tomdelange/optijd)") }
    val transitous by lazy { Transitous(http) }
    val car by lazy {
        val works = Roadworks(File(cacheDir, "works.txt.gz"), { http.download(Roadworks.URL, it) {} })
        Car(http, works, { assets.open("jams.bin") })
    }
    val maker by lazy { Maker(transitous, car) }

    /** In the part of the storage that is open before you unlock the phone. */
    val ringer by lazy {
        Ringer(this, AlarmStore(File(createDeviceProtectedStorageContext().filesDir, "wekkers.json"))) {
            // The settings can only be read once the phone is unlocked.
            getSystemService(UserManager::class.java).isUserUnlocked && store.data.value.settings.chime.on
        }
    }
    val keeper by lazy { Keeper(this, store, transitous, maker, ringer) }
    val places by lazy { Places(http, transitous) }
    val updater by lazy { Updater(this, Releases(http), version) }

    override fun onCreate() {
        super.onCreate()
        Languages.refresh(this)
    }

    /** The phone got another language: Android makes the screens again by itself. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Languages.refresh(this)
    }
}
