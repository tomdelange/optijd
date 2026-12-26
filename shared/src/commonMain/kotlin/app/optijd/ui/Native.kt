package app.optijd.ui

import androidx.compose.runtime.Composable
import app.optijd.phone.Permit

/** Shows the phone's own question about [what]; [done] hears the answer. Does the phone no longer ask, then that is a no. */
@Composable
expect fun rememberAsk(what: Permit, done: (Boolean) -> Unit): () -> Unit

/** Opens the screen where you allow optijd to install its updates; [done] when you are back. */
@Composable
expect fun rememberInstall(done: () -> Unit): () -> Unit

/** The back button of Android. */
@Composable
expect fun Back(on: Boolean = true, action: () -> Unit)

/** The back gesture of Android, which pulls the screen along: [move] gets 0..1, and [action] or [cancel] ends it. */
@Composable
expect fun BackSwipe(on: Boolean, move: suspend (Float) -> Unit, cancel: () -> Unit, action: () -> Unit)
