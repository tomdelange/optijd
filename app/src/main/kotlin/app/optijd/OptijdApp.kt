package app.optijd

import android.app.Application
import app.optijd.data.Store
import app.optijd.data.Transitous
import java.io.File

/** App-wide singletons; small enough that no DI framework is needed. */
class OptijdApp : Application() {
    val store by lazy { Store(File(filesDir, "optijd.json")) }
    val version: String by lazy { packageManager.getPackageInfo(packageName, 0).versionName ?: "dev" }

    /** Trips + station search. Transitous asks every app to say who it is and where to find it. */
    val transitous by lazy { Transitous("optijd/$version (+https://github.com/tomdelange/optijd)") }
}
