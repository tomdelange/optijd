package app.optijd.data

import app.optijd.model.Hit
import app.optijd.model.HitKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Address search (PDOK) and finding updates (GitHub), with saved answers. */
class PlacesTest {
    private fun read(name: String) = javaClass.getResource("/pdok/$name")!!.readText()
    private fun hit(name: String, kind: HitKind) = Hit("", name, "", 52.0, 5.0, kind)

    @Test fun `adres zoeken bij pdok`() {
        val hit = parsePdok(read("suggest.json")).single()
        assertEquals("Padualaan 99, 3584CH Utrecht", hit.label)
        assertEquals(HitKind.ADDRESS, hit.kind)
        assertEquals(52.0845, hit.lat, 0.0001)
        assertEquals(5.1692, hit.lon, 0.0001)
    }

    @Test fun `adres bij je locatie`() {
        assertEquals("Stationsplein 1A, 3818LE Amersfoort", parsePdok(read("reverse.json")).single().label)
    }

    @Test fun `met een cijfer komen adressen eerst, anders plekken`() {
        val pdok = Result.success(listOf(hit("Padualaan 99, Utrecht", HitKind.ADDRESS)))
        val osm = Result.success(listOf(hit("Universiteit Utrecht", HitKind.PLACE), hit("padualaan 99, utrecht", HitKind.ADDRESS)))
        assertEquals(listOf("Padualaan 99, Utrecht", "Universiteit Utrecht"), merge("padualaan 99", pdok, osm).map { it.name })
        assertEquals(listOf("Universiteit Utrecht", "padualaan 99, utrecht"), merge("universiteit", pdok, osm).map { it.name })
    }

    @Test fun `een bron kapot - de ander werkt nog`() {
        val down = Result.failure<List<Hit>>(IOException("Geen verbinding met PDOK"))
        assertEquals(1, merge("school", down, Result.success(listOf(hit("School", HitKind.PLACE)))).size)
        val error = runCatching { merge("school", down, down) }.exceptionOrNull()
        assertEquals("Geen verbinding met PDOK", error?.message)
    }

    @Test fun `nieuwste versie op github`() {
        val body = """{"tag_name":"v0.7.0","body":"…","assets":[{"name":"notes.txt","browser_download_url":"https://x/notes.txt"},
            {"name":"optijd-v0.7.0.apk","browser_download_url":"https://github.com/tomdelange/optijd/releases/download/v0.7.0/optijd-v0.7.0.apk","size":1842420}]}"""
        val release = parseRelease(body)!!
        assertEquals("0.7.0", release.version)
        assertTrue(release.apk.endsWith("optijd-v0.7.0.apk"))
        assertEquals(1842420L, release.size)
        assertNull(parseRelease("""{"tag_name":"v0.7.0","assets":[]}"""))
    }

    @Test fun `welke versie is nieuwer`() {
        assertTrue(isNewer("0.7.0", "0.6.0"))
        assertTrue(isNewer("0.10.0", "0.9.2")) // by number, not by text
        assertTrue(isNewer("1.0", "0.9.9"))
        assertTrue(isNewer("0.6.0", "dev")) // a build from your own computer
        assertTrue(isNewer("0.6.0", "dev-12"))
        assertFalse(isNewer("0.6.0", "0.6.0"))
        assertFalse(isNewer("0.6.1", "0.7.0"))
        assertFalse(isNewer("0.7", "0.7.0"))
    }
}
