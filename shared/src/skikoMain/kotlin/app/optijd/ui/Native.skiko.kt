package app.optijd.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import app.optijd.phone.LocalPhone
import app.optijd.phone.Permit
import kotlinx.coroutines.launch

/** A phone that asks you itself, without the screen having to help. */
interface AskingPhone {
    suspend fun ask(what: Permit): Boolean
}

@Composable
actual fun rememberAsk(what: Permit, done: (Boolean) -> Unit): () -> Unit {
    val phone = LocalPhone.current as? AskingPhone
    val scope = rememberCoroutineScope()
    return { scope.launch { done(phone?.ask(what) == true) } }
}

/** SideStore installs, so there is nothing to allow. */
@Composable
actual fun rememberInstall(done: () -> Unit): () -> Unit = done

// An iPhone has no back button; you swipe back.
@Composable
actual fun Back(on: Boolean, action: () -> Unit) = Unit

@Composable
actual fun BackSwipe(on: Boolean, move: suspend (Float) -> Unit, cancel: () -> Unit, action: () -> Unit) = Unit
