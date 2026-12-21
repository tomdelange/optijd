package app.optijd

import android.app.Application
import app.optijd.data.Store
import app.optijd.engine.ExampleTrains
import app.optijd.engine.TrainSource
import java.io.File

/** App-wide singletons; small enough that no DI framework is needed. */
class OptijdApp : Application() {
    val store by lazy { Store(File(filesDir, "optijd.json")) }
    val trains: TrainSource = ExampleTrains // fase 3: NS
}
