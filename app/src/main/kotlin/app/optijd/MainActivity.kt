package app.optijd

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.optijd.ui.AppRoot
import app.optijd.ui.theme.OptijdTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as OptijdApp
        setContent { OptijdTheme { AppRoot(app.store, app.maker, app.transitous, app.car, app.places, app.updater) } }
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { app.keeper.watch() } }
    }
}
