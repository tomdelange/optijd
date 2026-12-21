package app.optijd.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import app.optijd.system.UpdateState
import app.optijd.system.Updater
import java.time.LocalDate

private enum class Tab(val label: String, val icon: ImageVector) {
    Plan("Plannen", Ic.Clock),
    Templates("Sjablonen", Ic.List),
    Places("Plekken", Ic.Place),
    Settings("Instellingen", Ic.Settings),
}

/** Bottom bar with four tabs; each tab is one screen. Once a day it looks for a new version. */
@Composable
fun AppRoot(store: Store, trains: TrainSource, search: PlaceSearch, updater: Updater) {
    val data by store.data.collectAsState()
    val update by updater.state.collectAsState()
    var tab by rememberSaveable { mutableStateOf(Tab.Plan) }
    var told by rememberSaveable { mutableStateOf(false) }
    val snack = remember { SnackbarHostState() }
    val tabs = rememberSaveableStateHolder() // each tab keeps its choices while you visit another
    val searcher = remember(search, data.recentHits) { Searcher(search, data.recentHits) { hit -> store.update { it.withRecent(hit) } } }

    LaunchedEffect(Unit) {
        val today = LocalDate.now().toEpochDay()
        if (store.data.value.settings.lastUpdateCheck != today) {
            store.update { it.copy(settings = it.settings.copy(lastUpdateCheck = today)) }
            updater.check(quiet = true)
        }
    }
    LaunchedEffect(update) {
        val u = update as? UpdateState.Available ?: return@LaunchedEffect
        if (told || tab == Tab.Settings) return@LaunchedEffect
        told = true
        val answer = snack.showSnackbar("Versie ${u.release.version} is uit", "Bekijk", duration = SnackbarDuration.Long)
        if (answer == SnackbarResult.ActionPerformed) tab = Tab.Settings
    }

    CompositionLocalProvider(LocalSearch provides searcher) {
        Scaffold(
            snackbarHost = { SnackbarHost(snack) },
            bottomBar = {
                NavigationBar {
                    Tab.entries.forEach { t ->
                        val dot = t == Tab.Settings && update is UpdateState.Available
                        NavigationBarItem(
                            tab == t, { tab = t },
                            { BadgedBox({ if (dot) Badge() }) { Icon(t.icon, null) } },
                            label = { Text(t.label) },
                        )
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
                        Tab.Settings -> SettingsScreen(data, store::update, updater)
                    }
                }
            }
        }
    }
}
