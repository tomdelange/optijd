package app.optijd.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.optijd.data.Store
import app.optijd.engine.PlaceSearch
import app.optijd.engine.TrainSource

private enum class Tab(val label: String, val icon: ImageVector) {
    Plan("Plannen", Ic.Clock),
    Templates("Sjablonen", Ic.List),
    Places("Plekken", Ic.Place),
    Settings("Instellingen", Ic.Settings),
}

/** Bottom bar with four tabs; each tab is one screen. */
@Composable
fun AppRoot(store: Store, trains: TrainSource, search: PlaceSearch, version: String) = CompositionLocalProvider(LocalSearch provides search) {
    val data by store.data.collectAsState()
    var tab by rememberSaveable { mutableStateOf(Tab.Plan) }
    val snack = remember { SnackbarHostState() }
    val tabs = rememberSaveableStateHolder() // each tab keeps its choices while you visit another
    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(tab == t, { tab = t }, { Icon(t.icon, null) }, label = { Text(t.label) })
                }
            }
        },
    ) { inner ->
        Box(Modifier.padding(inner).consumeWindowInsets(inner)) {
            tabs.SaveableStateProvider(tab.name) {
                when (tab) {
                    Tab.Plan -> PlanScreen(data, store::update, trains, snack)
                    Tab.Templates -> TemplatesScreen(data, store::update)
                    Tab.Places -> PlacesScreen(data, store::update)
                    Tab.Settings -> SettingsScreen(data, store::update, version)
                }
            }
        }
    }
}
