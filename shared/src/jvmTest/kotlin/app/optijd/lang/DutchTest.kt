package app.optijd.lang

import org.junit.Test
import org.junit.Assert.assertEquals

class DutchTest {
    @Test fun `de zin past bij de naam van de plek`() {
        assertEquals("Je bent thuis", Dutch.youAreAt("Thuis"))
        assertEquals("Je bent op school", Dutch.youAreAt("School"))
        assertEquals("Je bent op je werk", Dutch.youAreAt("werk "))
        assertEquals("Je bent in de sportschool", Dutch.youAreAt("Sportschool"))
        assertEquals("Je bent bij oma", Dutch.youAreAt("Oma"))
        assertEquals("Je bent bij oma Riet", Dutch.youAreAt("Oma Riet"))
        assertEquals("Je bent bij mijn ouders", Dutch.youAreAt("Mijn ouders"))
        assertEquals("Je bent op station Alkmaar", Dutch.youAreAt("Station Alkmaar"))
        assertEquals("Je bent bij Sanne", Dutch.youAreAt("Bij Sanne"))
    }

    @Test fun `naar huis, niet naar Thuis`() {
        assertEquals("Lopen naar huis", Dutch.go(Way.WALK, "Thuis"))
        assertEquals("Fietsen naar School", Dutch.go(Way.CYCLE, "School"))
        assertEquals("Rijden naar Thuiszorg", Dutch.go(Way.DRIVE, "Thuiszorg"))
    }

    @Test fun `onbekende naam - een zin die altijd klopt`() {
        assertEquals("Huidige plek: Sanne", Dutch.youAreAt("Sanne"))
        assertEquals("Huidige plek: Dorpsstraat 5", Dutch.youAreAt("Dorpsstraat 5"))
        assertEquals("Huidige plek: Opstalstraat 3", Dutch.youAreAt("Opstalstraat 3"))
        assertEquals("Huidige plek: Schoolstraat", Dutch.youAreAt("Schoolstraat"))
        assertEquals("Huidige plek: Mijn", Dutch.youAreAt("Mijn"))
    }
}
