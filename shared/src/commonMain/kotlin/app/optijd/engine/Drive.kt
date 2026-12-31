package app.optijd.engine

import app.optijd.model.Spot
import app.optijd.time.at
import app.optijd.time.minusSeconds
import app.optijd.time.number
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone

/*
 * How long you drive, counted back from when you must arrive:
 *   quiet road (route planner) + usual jams at that weekday and time (Rijkswaterstaat) + roadworks (NDW).
 * Pure Kotlin, no Android and no internet: tested in DriveTest.
 */

internal fun radians(degrees: Double) = degrees / 180 * PI

/** A route: [points] along the road, and the time without traffic or wind from the start up to each point. [ferry]: the pieces on a ferry; [turns]: how often you turn off. */
class Route(val points: List<Spot>, val seconds: DoubleArray, val ferry: List<IntRange> = emptyList(), val turns: Int = 0) {
    private val scale = cos(radians(points.first().lat)) * METRES
    private val x = DoubleArray(points.size) { points[it].lon * scale }
    private val y = DoubleArray(points.size) { points[it].lat * METRES }
    private val grid = HashMap<Long, MutableList<Int>>()

    init {
        for (i in 0 until points.size - 1) {
            val parts = (length(i) / CELL).toInt() + 1
            for (p in 0..parts) {
                val k = p.toDouble() / parts
                val cell = cell(x[i] + k * (x[i + 1] - x[i]), y[i] + k * (y[i + 1] - y[i]))
                grid.getOrPut(cell) { mutableListOf() }.let { if (it.lastOrNull() != i) it += i }
            }
        }
    }

    val size get() = points.size - 1

    /** Metres of piece [i], from point i to i+1. */
    fun length(i: Int) = hypot(x[i + 1] - x[i], y[i + 1] - y[i])
    fun heading(i: Int) = degrees(x[i + 1] - x[i], y[i + 1] - y[i])

    /** The piece of the route nearest to a point, if it is within [metres] (≤ 400) and goes the same way (within [turn]°). */
    fun near(lat: Double, lon: Double, heading: Double, metres: Double, turn: Double): Int? {
        val px = lon * scale
        val py = lat * METRES
        var best: Int? = null
        var least = metres
        for (dx in -1..1) for (dy in -1..1) grid[cell(px + dx * CELL, py + dy * CELL)]?.forEach { i ->
            val vx = x[i + 1] - x[i]
            val vy = y[i + 1] - y[i]
            val sq = vx * vx + vy * vy
            if (sq == 0.0) return@forEach
            val k = (((px - x[i]) * vx + (py - y[i]) * vy) / sq).coerceIn(0.0, 1.0)
            val d = hypot(px - x[i] - k * vx, py - y[i] - k * vy)
            if (d <= least && apart(heading, degrees(vx, vy)) <= turn) { least = d; best = i }
        }
        return best
    }

    /** Heading and length in metres from one point to another, on this route's flat map. */
    fun vector(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Pair<Double, Double> {
        val dx = (lon2 - lon1) * scale
        val dy = (lat2 - lat1) * METRES
        return degrees(dx, dy) to hypot(dx, dy)
    }

    private fun cell(x: Double, y: Double) = floor(x / CELL).toLong() * 1_000_003 + floor(y / CELL).toLong()

    private companion object {
        const val METRES = 111_320.0 // per degree
        const val CELL = 400.0
        fun degrees(dx: Double, dy: Double) = (atan2(dx, dy) / PI * 180 + 360) % 360
        fun apart(a: Double, b: Double) = abs((a - b + 540) % 360 - 180)
    }
}

/** Usual jams per 2 km of motorway, weekday and half hour (assets/jams.bin, made by tools/jams.py). */
class Jams(private val blocks: List<Block>) {
    class Block(val lat: Double, val lon: Double, val heading: Double, val guessed: Boolean, val road: String, val week: ByteArray) {
        /** Jam length in km that is enough on 4 of 5 days. */
        fun km(at: LocalDateTime) = (week[(at.dayOfWeek.number - 1) * 48 + at.hour * 2 + at.minute / 30].toInt() and 0xFF) / 100.0
    }

    /** Blocks the route drives through, by piece of the route. */
    fun on(route: Route): Map<Int, List<Block>> = blocks.mapNotNull { b ->
        route.near(b.lat, b.lon, b.heading, if (b.guessed) 400.0 else 80.0, 50.0)?.let { it to b }
    }.groupBy({ it.first }, { it.second })

    companion object {
        /** [file] is jams.bin, unpacked. */
        fun read(file: ByteArray): Jams {
            var at = 0
            fun bytes(n: Int) = file.copyOfRange(at, at + n).also { at += n }
            fun byte() = file[at++].toInt() and 0xFF
            fun int() = (byte() shl 24) or (byte() shl 16) or (byte() shl 8) or byte()
            require(bytes(4).decodeToString() == "OJF1") { "geen jams.bin" }
            class Head(val lat: Int, val lon: Int, val heading: Int, val guessed: Boolean, val road: String)
            val heads = List(int()) { Head(int(), int(), byte() * 2, byte() in 1..127, bytes(byte()).decodeToString()) }
            return Jams(heads.map { Block(it.lat / 1e5, it.lon / 1e5, it.heading.toDouble(), it.guessed, it.road, bytes(7 * 48)) })
        }
    }
}

/** One closure ([CLOSED]), lane restriction ([LANES]) or lower limit ([LIMIT]) that lies on the route, at piece [at]. */
class Work(val kind: Char, val situation: String, val value: Int, val periods: LongArray, val at: Int, val metres: Double, val spot: Spot) {
    /** Is it on at this moment (minutes since 1970)? */
    fun active(minute: Long) = periods.indices.any { it % 2 == 0 && minute >= periods[it] && minute < periods[it + 1] }

    companion object {
        const val CLOSED = 'C'
        const val LANES = 'L'
        const val LIMIT = 'S'
    }
}

/** All roadworks by square of about 10 km, so a route only has to look at the ones nearby. */
class WorkIndex(private val lines: List<String>) {
    private val squares = HashMap<Int, MutableList<Int>>()

    init {
        lines.forEachIndexed { n, line ->
            // Reads the numbers itself: this passes 4.6 MB of text, and split() would make a million small strings.
            var i = line.lastIndexOf('|') + 1
            if (i == 0) return@forEachIndexed
            var lat = 0
            var isLat = true
            var last = -1
            while (i < line.length) {
                var v = 0
                while (i < line.length && line[i] != ',') v = v * 10 + (line[i++] - '0')
                i++
                if (isLat) lat = v else square(lat / 1e5, v / 1e5).let { if (it != last) { squares.getOrPut(it) { mutableListOf() } += n; last = it } }
                isLat = !isLat
            }
        }
    }

    fun near(route: Route): Sequence<String> {
        val around = HashSet<Int>()
        route.points.mapTo(HashSet()) { square(it.lat, it.lon) }.forEach { s -> for (a in -1..1) for (b in -1..1) around += s + a * 10_000 + b }
        return around.flatMapTo(HashSet()) { squares[it].orEmpty() }.sorted().asSequence().map(lines::get)
    }

    private fun square(lat: Double, lon: Double) = (lat * 10).toInt() * 10_000 + (lon * 7).toInt()
}

/**
 * The roadworks (lines of works.txt, see tools/works.py) that lie on [route], in your driving direction. A side street
 * or the other carriageway doesn't count: at least 60% of it, or 150 m, has to lie within 10 m of the route.
 */
fun worksOn(route: Route, lines: Sequence<String>): List<Work> = lines.mapNotNull { line ->
    val f = line.split('|')
    if (f.size != 5) return@mapNotNull null
    val n = f[4].split(',').map { it.toInt() / 1e5 }
    var total = 0.0
    var on = 0.0
    val hits = mutableListOf<Pair<Int, Spot>>()
    for (i in 0 until n.size - 3 step 2) {
        val (heading, length) = route.vector(n[i], n[i + 1], n[i + 2], n[i + 3])
        total += length
        val parts = (length / 25).toInt() + 1
        for (p in 0 until parts) {
            val k = (p + .5) / parts
            val spot = Spot(n[i] + k * (n[i + 2] - n[i]), n[i + 1] + k * (n[i + 3] - n[i + 1]))
            route.near(spot.lat, spot.lon, heading, 10.0, 40.0)?.let { hits += it to spot; on += length / parts }
        }
    }
    if (hits.isEmpty() || on < minOf(150.0, total * .6)) return@mapNotNull null
    val (at, spot) = hits[hits.size / 2]
    Work(f[0].single(), f[1], f[2].toInt(), f[3].split(',').map(String::toLong).toLongArray(), at, on, spot)
}.toList()

/** The driving time in minutes: [road] without traffic, [jam] and [works] on top. [closed] = closed when you get there. */
class Drive(val road: Int, val jam: Int, val works: Int, val jamRoad: String?, val closed: List<Work>) {
    val minutes get() = road + jam + works
}

/** Counts back along [route] from arriving at [arrive]: for each piece it knows when you are there. */
fun drive(route: Route, arrive: LocalDateTime, jams: Jams, works: List<Work>, zone: TimeZone): Drive {
    val blocks = jams.on(route)
    val workAt = works.groupBy(Work::at)
    val counted = HashMap<String, Double>() // per situation once: a closed lane and its lower limit are the same roadworks
    val byRoad = HashMap<String, Double>()
    val closed = mutableListOf<Work>()
    var road = 0.0
    var jam = 0.0
    var extra = 0.0
    fun now() = arrive.minusSeconds((road + jam + extra).toLong())
    for (i in route.size - 1 downTo 0) {
        val seconds = route.seconds[i + 1] - route.seconds[i]
        val metres = route.length(i)
        val busy = if (metres > 0 && metres / maxOf(seconds, .1) * 3.6 > FAST) seconds * rush(now()) else 0.0
        road += seconds
        jam += busy
        blocks[i]?.forEach { b ->
            val s = b.km(now()) * JAM_SECONDS
            jam += s
            if (s > 0) byRoad[b.road] = (byRoad[b.road] ?: 0.0) + s
        }
        workAt[i]?.filter { it.active(now().at(zone).epochSeconds / 60) }?.forEach { w ->
            if (w.kind == Work.CLOSED) closed += w
            val speed = if (seconds > 0) metres / seconds else 0.0
            val s = when {
                w.kind != Work.LIMIT -> w.value * 60.0
                speed > 0 && w.value > 0 -> maxOf(0.0, w.metres / (w.value / 3.6) - w.metres / speed)
                else -> 0.0
            }
            val before = counted[w.situation] ?: 0.0
            if (s > before) { counted[w.situation] = s; extra += s - before }
        }
    }
    val total = up(road + jam + extra)
    val quiet = up(road)
    val work = minOf(up(extra), total - quiet)
    return Drive(quiet, total - quiet - work, work, byRoad.maxByOrNull { it.value }?.takeIf { it.value >= 60 }?.key, closed)
}

/** Faster than this (km/h) = motorway. City streets already get about 35% extra from the route planner itself. */
private const val FAST = 85.0

/** Extra per km of jam: 35 instead of 95 km/h. */
private const val JAM_SECONDS = 3600 / 35.0 - 3600 / 95.0

/** In the rush hour a motorway without a jam is also 5% slower (NDW measurements). */
private fun rush(at: LocalDateTime): Double {
    val t = at.hour + at.minute / 60.0
    return if (at.dayOfWeek < DayOfWeek.SATURDAY && (t in 6.5..9.5 || t in 15.5..18.5)) .05 else 0.0
}

/** Seconds → minutes, rounded up: rather a minute too early. */
internal fun up(seconds: Double) = ceil(seconds / 60 - 1e-9).toInt()
