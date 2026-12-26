package app.optijd.engine

import app.optijd.model.Destination
import app.optijd.model.Hit
import kotlinx.datetime.LocalDateTime

/** Something in your calendar: you want to be at [place] (as you typed it, can be empty) by [at]. */
data class Appointment(val title: String, val at: LocalDateTime, val place: String)

private val junk = Regex("https?://\\S+|\\b(microsoft )?teams\\b.*|\\bzoom\\b.*|\\bonline\\b.*", RegexOption.IGNORE_CASE)

/** Words for a room, not a place: "Lokaal 3.12" is not the street Lokaal in Tilburg. */
private val rooms = setOf(
    "lokaal", "zaal", "kamer", "ruimte", "room", "gebouw", "verdieping", "etage", "collegezaal", "vergaderzaal", "vergaderruimte", "vergaderkamer",
    "classroom", "building", "floor", "raum", "hörsaal", "gebäude", "stock", "salle", "bâtiment", "étage", "sala", "aula", "edificio", "planta", "pokój", "budynek", "piętro",
)

private val longWord = Regex("\\p{L}{4,}")

/** "Lokaal 3.12", "zaal C1.112": only where in the building. */
private fun onlyRoom(part: String) = longWord.findAll(part.lowercase()).map { it.value }.toList().let { w -> w.isNotEmpty() && w.all(rooms::contains) }

/** The place to search for: one line, without links to a video call, rooms and "Nederland". Empty = nothing to search for. */
fun Appointment.query(): String = place.replace(junk, "").split('\n', ',').map(String::trim)
    .filter { it.isNotEmpty() && !it.equals("Nederland", true) && !it.equals("Netherlands", true) && !onlyRoom(it) }.joinToString(", ")

/** One of your saved destinations: its name is the place or is in the title, e.g. "College op School" → School. */
fun Appointment.saved(destinations: List<Destination>): Destination? {
    fun String.has(name: String) = Regex("(?<!\\p{L})${Regex.escape(name)}(?!\\p{L})", RegexOption.IGNORE_CASE).containsMatchIn(this)
    val known = destinations.filter { it.spot != null && it.name.isNotBlank() }
    return known.find { query().equals(it.name, ignoreCase = true) } ?: known.find { query().isEmpty() && title.has(it.name) }
}

/**
 * Is [hit] really the place in the calendar? A search always finds something ("Lokaal 3.12" → a street far away): at least
 * one word of 4+ letters (not only "lokaal") has to be the same, and the house number when there is one.
 */
fun Appointment.fits(hit: Hit): Boolean {
    fun words(s: String) = Regex("[\\p{L}\\d]+(\\.\\d+)*").findAll(s.lowercase()).map { it.value }.toSet()
    val asked = words(query())
    val found = words(hit.label)
    val number = asked.filter { it.length <= 4 && it.all { c -> c.isDigit() || c == '.' } }
    return asked.any { it.length >= 4 && it.any(Char::isLetter) && it !in rooms && it in found } && (number.isEmpty() || number.any { it in found })
}
