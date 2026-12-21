package nl.optijd

import android.app.Application
import nl.optijd.data.Store
import java.io.File

/** App-wide singletons; small enough that no DI framework is needed. */
class OptijdApp : Application() {
    val store by lazy { Store(File(filesDir, "optijd.json")) }
}
