package app.optijd.engine

import org.junit.Test
import org.junit.Assert.assertEquals

class WordsTest {
    @Test fun `de zin past bij de naam van de plek`() {
        assertEquals("Je bent thuis", youAreAt("Thuis"))
        assertEquals("Je bent op school", youAreAt("School"))
        assertEquals("Je bent op je werk", youAreAt("werk "))
        assertEquals("Je bent in de sportschool", youAreAt("Sportschool"))
        assertEquals("Je bent bij oma", youAreAt("Oma"))
        assertEquals("Je bent bij oma Riet", youAreAt("Oma Riet"))
        assertEquals("Je bent bij mijn ouders", youAreAt("Mijn ouders"))
        assertEquals("Je bent op station Alkmaar", youAreAt("Station Alkmaar"))
        assertEquals("Je bent bij Sanne", youAreAt("Bij Sanne"))
    }

    @Test fun `naar huis, niet naar Thuis`() {
        assertEquals("huis", homeward("Thuis"))
        assertEquals("School", homeward("School"))
        assertEquals("Thuiszorg", homeward("Thuiszorg"))
    }

    @Test fun `onbekende naam - een zin die altijd klopt`() {
        assertEquals("Huidige plek: Sanne", youAreAt("Sanne"))
        assertEquals("Huidige plek: Dorpsstraat 5", youAreAt("Dorpsstraat 5"))
        assertEquals("Huidige plek: Opstalstraat 3", youAreAt("Opstalstraat 3"))
        assertEquals("Huidige plek: Schoolstraat", youAreAt("Schoolstraat"))
        assertEquals("Huidige plek: Mijn", youAreAt("Mijn"))
    }
}
