package app.optijd.ui.look

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSProcessInfoPowerStateDidChangeNotification
import platform.Foundation.lowPowerModeEnabled
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIAccessibilityReduceMotionStatusDidChangeNotification

@Composable
internal actual fun rememberCalm(): Boolean {
    fun look() = NSProcessInfo.processInfo.lowPowerModeEnabled || UIAccessibilityIsReduceMotionEnabled()
    var calm by remember { mutableStateOf(look()) }
    DisposableEffect(Unit) {
        val center = NSNotificationCenter.defaultCenter
        val watches = listOf(NSProcessInfoPowerStateDidChangeNotification, UIAccessibilityReduceMotionStatusDidChangeNotification)
            .map { center.addObserverForName(it, null, NSOperationQueue.mainQueue) { calm = look() } }
        onDispose { watches.forEach(center::removeObserver) }
    }
    return calm
}
