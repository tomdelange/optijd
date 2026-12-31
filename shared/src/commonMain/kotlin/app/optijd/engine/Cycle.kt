package app.optijd.engine

import app.optijd.time.at
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone

/*
 * How long you cycle, counted back from when you must arrive: the route at your own speed, and more where the wind is against you.
 * Pure Kotlin, no internet: tested in CycleTest.
 */

/** The wind in the open, 10 metres up: [speed] in metres per second, coming [from] so many degrees (0 = north, 90 = east). */
class Blow(val speed: Double, val from: Double)

/** The wind by the hour; [hours] = when an hour starts, in seconds since 1970. */
class Wind(private val hours: Map<Long, Blow>) {
    /** What blows at this moment: that of the nearest whole hour. Null = not known. */
    fun at(second: Long) = hours[(second + 1800).floorDiv(3600L) * 3600]
}

/** A ride in minutes: [road] without wind (with what the turns cost), and [wind] on top. [known]: there was a forecast for all of it. [ferry]: part of it is on one. */
class Cycle(val road: Int, val wind: Int, val metres: Int, val known: Boolean, val ferry: Boolean) {
    val minutes get() = road + wind
}

/** Counts back along [route] (at [speed] km/h) from arriving at [arrive]: for each piece it knows when you are there, and which way you are going. */
fun cycle(route: Route, arrive: LocalDateTime, speed: Int, wind: Wind?, zone: TimeZone): Cycle {
    val end = arrive.at(zone).epochSeconds
    var road = route.turns * TURN
    var extra = 0.0
    var known = true
    for (i in route.size - 1 downTo 0) {
        val seconds = route.seconds[i + 1] - route.seconds[i]
        road += seconds
        if (route.ferry.any { i in it }) continue
        val blow = wind?.at(end - (road + extra).toLong())
        if (blow == null) known = false else extra += seconds * (longer(speed, blow, route.heading(i)) - 1)
    }
    val quiet = up(road)
    return Cycle(quiet, up(road + extra) - quiet, (0 until route.size).sumOf(route::length).roundToInt(), known, route.ferry.isNotEmpty())
}

/**
 * How many times as long you take over a piece in this [heading], when you go [speed] km/h without wind. Against the wind you work harder, but not
 * hard enough to keep that up: measured on real bikes, you lose about ¼ of the wind that hits you (Belikhov et al. 2025,
 * doi 10.1016/j.jcmr.2025.100083); this comes to a little more. Never less than 1: a wind that pushes is a bonus, or you would be late when it drops.
 */
internal fun longer(speed: Int, blow: Blow, heading: Double): Double {
    val still = speed / 3.6
    val angle = radians(blow.from - heading)
    val head = blow.speed * LOW * cos(angle)
    val side = blow.speed * LOW * sin(angle)

    /** Watts to go this fast (m/s): the tyres, and the air that comes at you. */
    fun power(v: Double) = (TYRES + AIR * hypot(v + head, side) * (v + head)) * v
    val most = (TYRES + AIR * still * still) * still * (1 + maxOf(head, 0.0) / 10)
    if (power(still) <= most) return 1.0
    var slow = minOf(WALK, still)
    var fast = still
    repeat(16) { ((slow + fast) / 2).let { if (power(it) > most) fast = it else slow = it } }
    return still / slow
}

/**
 * Seconds you lose at a turn: slowing down, waiting for others or a light, and getting up to speed. The route planner counts hardly any, so in town
 * it often came out a minute before Google Maps; with this it never did, on 17 rides from 1 to 12 km (December 2026).
 */
private const val TURN = 6.0

/** Of the wind at 10 metres, this much is left where you ride: between houses less, in open fields more. */
private const val LOW = 0.5

/** What the tyres cost, in newton. */
private const val TYRES = 7.0

/** Half the density of air × what an upright cyclist catches of it: 0.5 × 1.2 × 0.6. */
private const val AIR = 0.36

/** You can always walk: 5 km/h. */
private const val WALK = 1.4
