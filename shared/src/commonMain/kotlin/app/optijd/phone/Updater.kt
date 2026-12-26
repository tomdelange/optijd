package app.optijd.phone

import app.optijd.data.Release
import kotlinx.coroutines.flow.StateFlow

/** What the Updates part of Instellingen shows. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release, val progress: Float) : UpdateState
    data class Installing(val release: Release) : UpdateState
    data class Failed(val message: String, val release: Release?) : UpdateState
}

/** Looks for a newer version on GitHub Releases, and gets it in. */
interface Updater {
    val version: String
    val state: StateFlow<UpdateState>

    /** Look for a newer version. [quiet] = the daily check: no "busy" and no error on screen. */
    fun check(quiet: Boolean = false)

    /** May optijd install apps? (Android: Instellingen → Apps → Installeren van onbekende apps.) */
    val canInstall: Boolean
    fun update(release: Release)
}
