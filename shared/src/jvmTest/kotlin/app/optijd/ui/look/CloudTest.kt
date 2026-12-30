package app.optijd.ui.look

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Draws like an iPhone does: a black square with a white cloud around it, on black. */
class CloudTest {
    /** How white it is from the edge of the square to the right, a dot at a time; 3 dots are 1 dp. */
    private fun edge(much: Float): List<Float> {
        val scene = ImageComposeScene(180, 180, Density(3f)) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                Box(Modifier.cloud(Color.White) { much }.padding(20.dp)) { Box(Modifier.size(20.dp).background(Color.Black)) }
            }
        }
        val dots = scene.render().toComposeImageBitmap().toPixelMap()
        scene.close()
        return (121 until 179).map { dots[it, 90].red }
    }

    @Test fun `de gloed om een woord is zacht`() {
        val white = edge(1f)
        assertTrue("dichtbij goed te zien: ${white.first()}", white.first() > 0.8f)
        assertTrue("nergens een harde rand", white.zipWithNext().all { (a, b) -> abs(a - b) < 0.3f })
        assertEquals("verderop niets meer", 0f, white.drop(30).max(), 0.01f)
    }

    @Test fun `hoe meer je de schuif opendoet, hoe sterker de gloed`() {
        val all = listOf(0f, 0.1f, 0.4f, 1f).map { edge(it).sum() }
        assertEquals(0f, all.first(), 0f)
        assertEquals(all.sorted().distinct(), all)
    }
}
