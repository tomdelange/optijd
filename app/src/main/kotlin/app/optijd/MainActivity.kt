package app.optijd

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.optijd.phone.LocalPhone
import app.optijd.phone.LocalRestart
import app.optijd.system.AndroidPhone
import app.optijd.system.Languages
import app.optijd.ui.AppRoot
import app.optijd.ui.look.Looks
import app.optijd.ui.theme.OptijdTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(Languages.wrap(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as OptijdApp
        Looks.load(app.openFolder)
        if (savedInstanceState == null) Looks.opened()
        val phone = AndroidPhone(this)
        setContent {
            CompositionLocalProvider(LocalPhone provides phone, LocalRestart provides ::recreate) {
                OptijdTheme { AppRoot(app.store, app.maker, app.transitous, app.car, app.places, app.updater, app.ringer) }
            }
        }
        app.ringer.schedule() // Android forgets alarms when you force optijd to stop
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { // the alarm rings: that screen first
                app.ringer.ringing.collect { if (it != null) startActivity(Intent(this@MainActivity, RingActivity::class.java)) }
            }
        }
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { app.keeper.watch() } }
    }

    override fun onStart() {
        super.onStart()
        Looks.back()
    }

    override fun onStop() {
        super.onStop()
        Looks.left()
    }
}
