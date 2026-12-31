package app.optijd.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.LocalSystemTheme
import androidx.compose.ui.SystemTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.InternalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.toSize
import app.optijd.data.AlarmStore
import app.optijd.data.Release
import app.optijd.data.Store
import app.optijd.data.Tone
import app.optijd.engine.Appointment
import app.optijd.engine.BikeSource
import app.optijd.engine.Maker
import app.optijd.engine.PlaceSearch
import app.optijd.engine.TrainSource
import app.optijd.lang.Language
import app.optijd.model.Bike
import app.optijd.model.BikeInfo
import app.optijd.model.By
import app.optijd.model.Hit
import app.optijd.model.Ride
import app.optijd.model.Rules
import app.optijd.model.Spot
import app.optijd.model.Trip
import app.optijd.phone.Fix
import app.optijd.phone.IPhone
import app.optijd.phone.Listen
import app.optijd.phone.LocalPhone
import app.optijd.phone.Permit
import app.optijd.phone.Phone
import app.optijd.phone.Reminds
import app.optijd.phone.Ringer
import app.optijd.phone.Sounding
import app.optijd.phone.Trouble
import app.optijd.phone.UpdateState
import app.optijd.phone.Updater
import app.optijd.phone.mapsUrl
import app.optijd.time.plusMinutes
import app.optijd.ui.look.Behind
import app.optijd.ui.look.Biome
import app.optijd.ui.look.Look
import app.optijd.ui.look.LookChoice
import app.optijd.ui.look.Looks
import app.optijd.ui.look.Sky
import app.optijd.ui.look.chosen
import app.optijd.ui.theme.OptijdTheme
import java.io.File
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDateTime
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * The whole app as an iPhone draws it, but on this computer: seconds instead of an hour with a Mac on GitHub. Goes through it like
 * iosApp/Tests/Screens.swift does, and keeps the pictures in shared/build/screens. Only what iOS itself does (alarms, its photos) is not real here.
 */
@OptIn(ExperimentalTestApi::class, InternalTestApi::class, InternalComposeUiApi::class, ExperimentalCoroutinesApi::class)
abstract class WalkTest {
    /** [top] and [bottom]: what the clock and the line at the bottom take, in dp. (An iPhone 17 has 3 dots per dp; with 2 this takes half as long.) */
    protected enum class Model(val width: Int, val height: Int, val density: Float, val top: Int, val bottom: Int) {
        IPHONE_17(402, 874, 2f, 62, 34), IPHONE_SE(375, 667, 2f, 20, 0)
    }

    protected class Walk(val ui: SkikoComposeUiTest, private val model: Model, val phone: FakePhone) {
        /** Time goes on by [ms]; what other threads made in the meantime gets on the screen. */
        fun pass(ms: Long) = repeat((ms / STEP).toInt()) {
            ui.mainClock.advanceTimeBy(STEP)
            Thread.sleep(1)
        }

        fun until(what: String, ok: () -> Boolean) {
            val end = System.nanoTime() + 6_000_000_000
            while (!ok()) {
                if (System.nanoTime() > end) {
                    picture("weg-$what")
                    fail("$what komt niet")
                }
                pass(STEP)
                Thread.sleep(5)
            }
        }

        /** A dialog lies on top of the app. */
        val front get() = ui.onAllNodes(isRoot()).onLast()

        private fun all(start: String) = ui.onAllNodes(SemanticsMatcher("begint met $start") { node ->
            val said = node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            node.positionInRoot.x in 0f..<model.width * model.density && said.any { it.startsWith(start) } // the other page is there too, beside the screen
        })
        fun there(start: String) = all(start).fetchSemanticsNodes().isNotEmpty()
        fun find(start: String): SemanticsNodeInteraction {
            until(start) { there(start) }
            return all(start).onFirst()
        }

        /** The one that says just this. */
        fun exactly(text: String) = ui.onAllNodes(SemanticsMatcher("is $text") { node -> node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text } }).onFirst()

        /** Scrolls until all of it is on the screen. */
        fun scroll(to: () -> SemanticsNodeInteraction): SemanticsNodeInteraction {
            repeat(30) {
                val at = to().fetchSemanticsNode().run { Rect(positionInRoot, size.toSize()) } // also what is still under the edge
                val low = at.bottom > (model.height - model.bottom) * model.density
                if (!low && at.top >= model.top * model.density) return to()
                drag(if (low) 0.7f else 0.4f, if (low) 0.45f else 0.65f)
            }
            picture("weg-onder-de-rand")
            fail("er valt niet heen te schuiven: ${to().fetchSemanticsNode().run { Rect(positionInRoot, size.toSize()) }}")
            return to()
        }

        /** A finger from [from] to [to] of the height, that waits before it lets go: a page that rolls on, a tap only stops. */
        private fun drag(from: Float, to: Float) {
            front.performTouchInput {
                down(Offset(centerX, height * from))
                for (n in 1..6) moveTo(Offset(centerX, height * (from + (to - from) * n / 6)))
                advanceEventTime(200)
                move()
                up()
            }
            pass(100)
        }

        /** Up to where the page starts. */
        fun top() {
            fun down() = ui.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNodes()
                .filter { it.boundsInRoot.run { width > 0 && left in 0f..<model.width * model.density / 2 } }.any { it.config[SemanticsProperties.VerticalScrollAxisRange].value() > 0 }
            repeat(20) { if (down()) drag(0.25f, 0.9f) else return }
        }

        /** With a finger, in the middle of it. */
        fun tap(start: String) = tap { find(start) }
        fun tap(it: () -> SemanticsNodeInteraction) {
            val at = scroll(it).fetchSemanticsNode().boundsInRoot.center
            front.performTouchInput { click(at) }
            pass(700) // a page that still slides, you hold: then a tap is not a tap
        }

        fun picture(name: String) {
            val file = File("build/screens/${model.name.lowercase()}/$name.png").apply { parentFile.mkdirs() }
            file.writeBytes(Image.makeFromBitmap(ui.captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        }
    }

    private class Insets(model: Model) : PlatformWindowInsets {
        private val d = model.density
        override val statusBars = PlatformInsets(0, (model.top * d).toInt(), 0, 0)
        override val navigationBars = PlatformInsets(0, 0, 0, (model.bottom * d).toInt())
        override val systemBars = PlatformInsets(0, (model.top * d).toInt(), 0, (model.bottom * d).toInt())
    }

    protected fun walk(model: Model, dark: Boolean, first: Boolean = false, steps: Walk.() -> Unit) {
        val folder = File.createTempFile("optijd", "").apply { delete(); mkdirs(); deleteOnExit() }
        val file = File(folder, "optijd.json")
        file.writeText(File("../iosApp/Tests/example.json").readText())
        val store = Store(file.path)
        if (!first) store.update { it.copy(settings = it.settings.copy(knowsIPhone = true)) }
        Looks.load(looks.path) // only the first time
        Looks.choose(LookChoice())
        Looks.see(null)
        chosen = File("../iosApp/Tests/example.jpg").readBytes()
        val phone = FakePhone()
        val ringer = object : Ringer(AlarmStore(File(folder, "wekkers.json").path)) {
            override fun schedule() {}
        }
        val none = object : PlaceSearch {
            override suspend fun places(query: String) = emptyList<Hit>()
            override suspend fun addressAt(lat: Double, lon: Double): Hit? = null
        }
        val updater = object : Updater {
            override val version = "1.0"
            override val state = MutableStateFlow<UpdateState>(UpdateState.UpToDate)
            override fun check(quiet: Boolean) {}
            override val canInstall = false
            override fun update(release: Release) {}
        }
        Dispatchers.setMain(StandardTestDispatcher()) // this thread, as soon as time goes on
        val test = SkikoComposeUiTest(
            (model.width * model.density).toInt(), (model.height * model.density).toInt(), EmptyCoroutineContext, EmptyCoroutineContext, 5.minutes, Density(model.density),
            semanticsOwnerListener = null, windowInsets = Insets(model), useStandardTestDispatcherForComposition = true,
        )
        test.runTest {
            mainClock.autoAdvance = false // the looks never stand still
            setContent {
                CompositionLocalProvider(LocalPhone provides phone, LocalInputModeManager provides Fingers, LocalSystemTheme provides if (dark) SystemTheme.Dark else SystemTheme.Light) {
                    OptijdTheme { AppRoot(store, Maker(Trains, { _, _, _ -> null }, Bikes), none, updater, ringer) }
                }
            }
            Walk(this, model, phone).run {
                pass(1000)
                steps()
            }
        }
        folder.deleteRecursively()
    }

    protected fun Walk.plan() {
        tap("Maak planning")
        find("Opstaan")
        pass(1500)
        top()
    }

    /** A finger over the slider, from [from] to [to] of the width of the screen. */
    private fun Walk.slide(name: String, from: Float, to: Float, during: () -> Unit = {}) {
        val bar = scroll { ui.onAllNodes(hasContentDescription(name)).onFirst() }.fetchSemanticsNode().boundsInRoot
        fun at(x: Float) = Offset(bar.left + bar.width * x, bar.center.y)
        front.performTouchInput { down(at(from)) }
        for (n in 1..8) {
            front.performTouchInput { moveTo(at(from + (to - from) * n / 8)) }
            pass(STEP)
            during()
        }
        front.performTouchInput { up() }
        pass(500)
    }

    protected fun walkAll(model: Model, dark: Boolean) = walk(model, dark, first = true) {
        find("optijd op je iPhone")
        picture("1-melding")
        tap("Begrepen")
        plan()
        picture("4-planning")
        tap { ui.onAllNodes(isToggleable()).onFirst() }
        picture("6-wekkers-aan")
        top()
        tap("Instellingen")
        tap("optijd op je iPhone")
        picture("7-stappen")
        tap("optijd op je iPhone")
        tap("Taal van je telefoon")
        picture("8-talen")
        tap("English")
        assertEquals(Language.EN, phone.language)
        top()
        tap("Uiterlijk")
        tap("Natuur")
        assertEquals(Look.NATURE, Looks.now.look)
        picture("12-natuur")

        // your own photo
        assertNull(Looks.now.photo)
        tap("Custom")
        until("Versleep de foto") { there("Versleep de foto") }
        picture("17-foto-plaatsen")
        assertNotNull(framing)
        front.performTouchInput { pinch(center - Offset(60f, 0f), center - Offset(112f, 0f), center + Offset(60f, 0f), center + Offset(112f, 0f)) }
        pass(300)
        picture("17-foto-zoomen")
        tap("Klaar")
        until("de foto") { Looks.now.photo != null && framing == null }
        pass(1500)
        assertEquals(Look.CUSTOM to Behind.PHOTO, Looks.now.run { look to behind })
        picture("18-custom")

        // more transparent, along with your finger
        top()
        val seen = mutableListOf<Int?>()
        slide("Transparantie", 0.35f, 0.86f) { seen += Looks.clear }
        assertTrue("$seen", seen.filterNotNull().run { size > 4 && this == sorted() && last() in 80..92 })
        picture("19-transparant")
        find("Herstellen")
        top()
        tap("Terug")
        picture("20-custom-planning")
    }

    /** By bike: choose which one, make the list, open the way there, and change your speed. */
    protected fun walkBike(model: Model, dark: Boolean) = walk(model, dark) {
        tap { exactly("Fiets") }
        picture("21-fiets")
        plan()
        find(listOf("40 min fietsen", "+5 wind", "12 km").joinToString(" · ") { it.glued() })
        picture("22-fiets-planning")
        tap("Google Maps")
        assertTrue("${phone.maps}", phone.maps!!.endsWith("travelmode=bicycling"))
        tap("E-bike")
        plan()
        find("30 min fietsen".glued())
        picture("23-e-bike-planning")

        // another speed counts for this list too
        tap("Instellingen")
        slide("E-bike", 0.67f, 0.99f)
        picture("24-snelheid")
        find("30 km/u")
        top()
        tap("Terug")
        until("de nieuwe tijd") { there("24 min fietsen".glued()) }
        picture("25-sneller")
        tap { exactly("Trein") }
        plan()
        find("Trein")
    }

    private companion object {
        const val STEP = 32L
        val looks: File by lazy { File.createTempFile("uiterlijk", "").apply { delete(); mkdirs(); deleteOnExit() } }
    }
}

/** Your plan in every look: only to see, and that nothing breaks. */
abstract class LooksTest(private val dark: Boolean) : WalkTest() {
    @Test fun `je planning in elk uiterlijk`() = walk(Model.IPHONE_17, dark) {
        plan()
        val all = Look.entries.filter { it != Look.NATURE && it != Look.GALAXY && it != Look.CUSTOM }.map { LookChoice(it) } +
            Biome.entries.map { LookChoice(Look.NATURE, it) } + Sky.entries.map { LookChoice(Look.GALAXY, sky = it) }
        for (choice in all) {
            Looks.choose(choice)
            pass(300)
            find("Opstaan")
            picture("${if (dark) "donker" else "licht"}-${choice.encode().replace(' ', '-')}")
        }
    }
}

// Each its own class: they go at the same time.
class LooksLightTest : LooksTest(dark = false)

class LooksDarkTest : LooksTest(dark = true)

class WalkIPhone17Test : WalkTest() {
    @Test fun `van de eerste keer tot een eigen foto`() = walkAll(Model.IPHONE_17, dark = false)
}

class WalkIPhoneSETest : WalkTest() {
    @Test fun `van de eerste keer tot een eigen foto`() = walkAll(Model.IPHONE_SE, dark = true)
}

class WalkBikeTest : WalkTest() {
    @Test fun `de hele weg met de fiets`() = walkBike(Model.IPHONE_SE, dark = false)
}

/** No keyboard, or what you tapped last stays lit. */
private object Fingers : InputModeManager {
    override val inputMode = InputMode.Touch
    override fun requestInputMode(inputMode: InputMode) = inputMode == InputMode.Touch
}

/** Trains from Utrecht to Amsterdam, one each quarter of an hour. */
private object Trains : TrainSource {
    override suspend fun trips(from: Spot, to: Spot, arriveBy: LocalDateTime, by: By, rules: Rules, early: suspend (List<Trip>) -> Unit): List<Trip> {
        delay(300)
        return listOf(35L, 20, 5, -10, -25).map { ride(arriveBy, it) }
    }

    private fun ride(arriveBy: LocalDateTime, before: Long): Trip {
        val there = arriveBy.minusMinutes(before + 6)
        val gone = there.minusMinutes(27)
        val ride = Ride("RAIL", "IC", "Alkmaar", "Utrecht Centraal", "Amsterdam Centraal", gone, there, "7", "5", live = true, tripId = "$gone")
        return Trip(gone, there.plusMinutes(4), rides = listOf(ride), access = 9, egress = 4)
    }
    private fun LocalDateTime.minusMinutes(n: Long) = plusMinutes(-n)
}

/** From Utrecht to Zeist, with the wind against you. */
private val Bikes = BikeSource { from, _, arriveBy, bike ->
    delay(300)
    val road = 720 / bike.speed
    Trip(arriveBy.plusMinutes(-road - 5L), arriveBy, bike = BikeInfo(road, 5, 11_592, bike.electric, bike.speed, from.lat, from.lon))
}

class FakePhone : Phone {
    override val iphone = IPhone("26.2", true, "SideStore")
    override val reminds = Reminds(shake = false, light = false, voice = false)
    override fun may(what: Permit) = true
    override fun openSettings(what: Permit) {}
    override fun trouble(): Trouble? = null
    override suspend fun here(): Fix? = null
    override suspend fun appointments() = emptyList<Appointment>()
    var maps: String? = null
    override fun openMaps(from: Spot, to: Spot, bike: Boolean) = true.also { maps = mapsUrl(from, to, bike) }
    override suspend fun tones(what: Sounding) = emptyList<Tone>()
    override fun keep(what: Sounding, tone: Tone?) {}
    override fun listen(what: Sounding) = object : Listen {
        override fun play(tone: Tone?) {}
        override fun stop() {}
    }
    override fun remind(step: String, about: String, wait: Boolean) {}
    override suspend fun hasVoice() = true
    override fun installVoice() {}
    override var language: Language? = null
}
