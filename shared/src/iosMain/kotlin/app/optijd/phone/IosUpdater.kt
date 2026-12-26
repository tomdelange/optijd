package app.optijd.phone

import app.optijd.data.Fetch
import app.optijd.data.Release
import app.optijd.data.Releases
import app.optijd.data.enc
import app.optijd.data.isNewer
import app.optijd.lang.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Looks for a new version itself, and lets SideStore install it: an iPhone app may not do that. */
class IosUpdater(http: Fetch, override val version: String) : Updater {
    private val releases = Releases(http, ".ipa")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val mutable = MutableStateFlow<UpdateState>(UpdateState.Idle)
    override val state: StateFlow<UpdateState> = mutable.asStateFlow()
    private var job: Job? = null
    override val canInstall = true

    override fun check(quiet: Boolean) {
        if (job?.isActive == true) return
        job = scope.launch {
            val before = state.value
            if (!quiet) mutable.value = UpdateState.Checking
            mutable.value = try {
                val release = releases.latest()
                when {
                    release != null && isNewer(release.version, version) -> UpdateState.Available(release)
                    quiet -> before
                    else -> UpdateState.UpToDate
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (quiet) before else UpdateState.Failed(e.message ?: tr.checkFailed, null)
            }
        }
    }

    override fun update(release: Release) = open("${(store ?: "SideStore").lowercase()}://install?url=${enc(release.file)}") { if (!it) open(tr.guideUrl) }
}
