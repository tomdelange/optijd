package app.optijd.ui.look

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

@Composable
internal actual fun rememberCalm() = false

/** The photo a test chooses. */
internal var chosen: ByteArray? = null

@Composable
internal actual fun rememberGallery(done: (ImageBitmap?) -> Unit): () -> Unit = { chosen?.let { done(decode(it)) } }
