package app.optijd.ui.look

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

@Composable
internal actual fun rememberCalm() = false

@Composable
internal actual fun rememberGallery(done: (ImageBitmap?) -> Unit): () -> Unit = {}
