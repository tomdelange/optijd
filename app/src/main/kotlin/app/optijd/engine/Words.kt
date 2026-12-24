package app.optijd.engine

// Dutch that sounds right with the names you gave your places. Tested in WordsTest.

private val PEOPLE = listOf("oma", "opa", "mama", "papa", "mam", "pap", "mijn", "m'n")

private val PLACES = mapOf(
    "op" to listOf("school", "kantoor", "stage", "station", "camping"),
    "op je" to listOf("werk", "kamer", "studentenkamer", "stageplek"),
    "op de" to listOf("zaak", "universiteit", "uni", "hogeschool", "campus", "opvang", "sportclub"),
    "op het" to listOf("strand", "sportpark"),
    "in de" to listOf("sportschool", "gym", "bibliotheek", "bieb", "kerk", "moskee", "winkel", "supermarkt", "stad", "sporthal"),
    "in het" to listOf("ziekenhuis", "zwembad", "centrum", "buurthuis"),
    "bij je" to listOf("ouders", "vriend", "vriendin"),
    "bij de" to listOf("tandarts", "huisarts", "dokter", "sportvereniging", "voetbalclub"),
)

private val PREPOSITIONS = listOf("bij", "op", "in", "aan")

private val HOME = listOf("thuis", "huis", "mijn huis")

/** After "naar": "Lopen naar huis", not "Lopen naar Thuis". Other names stay as you wrote them. */
fun homeward(place: String) = if (place.trim().lowercase() in HOME) "huis" else place

/**
 * "Je bent thuis", "Je bent op school", "Je bent bij oma Riet". A name can be anything, so when we don't know which word
 * belongs before it: "Huidige plek: Sanne". That is always right.
 */
fun youAreAt(place: String): String {
    val name = place.trim()
    val low = name.lowercase()
    val first = low.substringBefore(' ')
    val lowered = name.replaceFirstChar(Char::lowercase) // "Oma Riet" keeps the capital of Riet
    return when {
        low in HOME -> "Je bent thuis"
        first in PREPOSITIONS && first != low -> "Je bent $lowered"
        first in PEOPLE && low != "mijn" && low != "m'n" -> "Je bent bij $lowered"
        low.startsWith("station ") -> "Je bent op $lowered"
        else -> PLACES.entries.find { low in it.value }?.let { "Je bent ${it.key} $low" } ?: "Huidige plek: $name"
    }
}
