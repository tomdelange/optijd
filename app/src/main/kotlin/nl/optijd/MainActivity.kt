package nl.optijd

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import nl.optijd.ui.HomeScreen
import nl.optijd.ui.theme.OptijdTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = (application as OptijdApp).store
        setContent {
            val data by store.data.collectAsState()
            OptijdTheme { HomeScreen(data) }
        }
    }
}
