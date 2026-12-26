package app.optijd

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import app.optijd.system.Languages
import app.optijd.ui.RingScreen
import app.optijd.ui.look.Looks
import app.optijd.ui.theme.OptijdTheme
import kotlinx.coroutines.launch

/** The alarm screen: comes over the lock screen and switches the screen on. Closes when nothing rings (any more). */
class RingActivity : ComponentActivity() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(Languages.wrap(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION") // for Android 8.0
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        val app = application as OptijdApp
        Looks.load(app.openFolder)
        val ringer = app.ringer
        setContent { OptijdTheme { RingScreen(ringer) } }
        lifecycleScope.launch { ringer.ringing.collect { if (it == null) finish() } }
    }
}
