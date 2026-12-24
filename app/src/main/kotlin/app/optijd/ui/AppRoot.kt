package app.optijd.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.optijd.data.LoadProblem
import app.optijd.data.Store
import app.optijd.engine.CarSource
import app.optijd.engine.Maker
import app.optijd.engine.PlaceSearch
import app.optijd.engine.TrainSource
import app.optijd.lang.tr
import app.optijd.system.Ringer
import app.optijd.system.UpdateState
import app.optijd.system.Updater
import app.optijd.ui.look.LocalStyle
import java.time.LocalDate

private enum class Page { WELCOME, PLAN, SETTINGS }

/**
 * One main screen (list + plan form); ⚙ opens the settings, ← goes back. On first start the welcome screen
 * asks where home is. Once a day it looks for a new version.
 */
@Composable
fun AppRoot(store: Store, maker: Maker, trains: TrainSource, car: CarSource, search: PlaceSearch, updater: Updater, ringer: Ringer) {
    val data by store.data.collectAsState()
    val update by updater.state.collectAsState()
    var settings by rememberSaveable { mutableStateOf(false) }
    var later by rememberSaveable { mutableStateOf(false) } // tr.later on the welcome screen: until the app opens again
    var told by rememberSaveable { mutableStateOf(false) }
    var toldProblem by rememberSaveable { mutableStateOf(false) }
    val snack = remember { SnackbarHostState() }
    val planning = rememberCoroutineScope() // here, so a search goes on while you look at the settings
    val screens = rememberSaveableStateHolder() // the plan form keeps its choices while you are in the settings
    val searcher = remember(search, data.recentHits) { Searcher(search, data.recentHits) { hit -> store.update { it.withRecent(hit) } } }

    // Every change you make here can move your alarms.
    val edit: Edit = remember(store, ringer) {
        { change ->
            val before = store.data.value
            store.update(change)
            val after = store.data.value
            ringer.listChanged(before.last, after.last)
            if (before.settings.chime != after.settings.chime) ringer.schedule()
        }
    }

    LaunchedEffect(Unit) {
        val today = LocalDate.now().toEpochDay()
        if (store.data.value.settings.lastUpdateCheck != today) {
            store.update { it.copy(settings = it.settings.copy(lastUpdateCheck = today)) }
            updater.check(quiet = true)
        }
    }
    LaunchedEffect(Unit) {
        val problem = store.problem
        if (problem == null || toldProblem) return@LaunchedEffect
        toldProblem = true
        snack.showSnackbar(
            when (problem) {
                LoadProblem.RESTORED -> tr.dataRestored
                LoadProblem.LOST -> tr.dataLost
            },
            withDismissAction = true, duration = SnackbarDuration.Indefinite,
        )
    }
    LaunchedEffect(update) {
        val u = update as? UpdateState.Available ?: return@LaunchedEffect
        if (told || settings) return@LaunchedEffect
        told = true
        val answer = snack.showSnackbar(tr.versionOut(u.release.version), tr.show, duration = SnackbarDuration.Long)
        if (answer == SnackbarResult.ActionPerformed) settings = true
    }

    CompositionLocalProvider(LocalSearch provides searcher) {
        val style = LocalStyle.current
        val colors = MaterialTheme.colorScheme
        // A look has its own background, which is behind this.
        Scaffold(snackbarHost = { SnackbarHost(snack) }, containerColor = if (style == null) colors.background else Color.Transparent, contentColor = colors.onBackground) { inner ->
            Box(Modifier.padding(inner).consumeWindowInsets(inner)) {
                val page = if (settings) Page.SETTINGS else if (data.needsHome && !later) Page.WELCOME else Page.PLAN
                BackHandler(settings) { settings = false }
                // Going deeper slides a little to the left, going back to the right.
                AnimatedContent(page, label = "scherm", transitionSpec = {
                    val way = if (targetState > initialState) 1 else -1
                    style?.page(way) ?: (slideInHorizontally(tween(250)) { way * it / 10 } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(tween(250)) { -way * it / 10 } + fadeOut(tween(100)))
                }) { p ->
                    screens.SaveableStateProvider(p.name) {
                        when (p) {
                            Page.WELCOME -> WelcomeScreen(edit) { later = true }
                            Page.PLAN -> PlanScreen(data, edit, ringer, maker, trains, car, planning, snack, update is UpdateState.Available) { settings = true }
                            Page.SETTINGS -> SettingsScreen(data, edit, updater, ringer) { settings = false }
                        }
                    }
                }
            }
        }
    }
}
