package app.optijd

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.optijd.ui.AppRoot
import app.optijd.ui.theme.OptijdTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as OptijdApp
        setContent { OptijdTheme { AppRoot(app.store, app.transitous, app.car, app.places, app.updater) } }
    }
}
