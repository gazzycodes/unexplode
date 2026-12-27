package com.uruj.unexplode.sim

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt

/**
 * TOWER falls across the road: be early. BRIDGE blocks the road until it has blown open: be late. TRAIN flies across: before or behind it.
 * SLAB drops from the sky: under it, or over it when it has landed. GEYSER throws a piece of road up: pass while it is over you. CORE is the end of a district.
 */
enum class Kind { TOWER, BRIDGE, TRAIN, SLAB, GEYSER, CORE }

/** One explosion. Where all of it is depends on nothing but [t], its own time, so running [t] backwards puts it together again exactly. */
class Hazard(val kind: Kind, val z: Float, val side: Int, val seed: Int) {
    /** Its own time since it blew up. It never goes below 0: then it is whole again. */
    var t = 0f
    /** How far ahead of you it goes off. */
    var trig = 100f
    var live = false; var done = false; var minGap = 99f; var grade = -1
    /** Half its length along the road. */
    var half = 6f
    /** The moment that matters: when a tower reaches you, when a bridge lets you through, when something flying comes to your line. */
    var at = 1.5f
    /** For things that cross: when they have left your line again. For a geyser: when it is above you. */
    var out = 9f
    /** Shape numbers, by kind. */
    var a = 0f; var b = 0f; var c = 0f; var len = 0f; var thick = 0f
    /** What the flight plan of the street expects at the moment you pass. */
    var plan = 0f; var forced = false

    // ------------------------------------------------ where it is
    /** How far a tower has tipped over. */
    fun lean(t: Float): Float { if (t <= 0f) return 0f; val k = 1.6f / at; return min(REST, CRIT * (cosh(k * min(t, at * 2.2f)) - 1f) / (cosh(1.6f) - 1f)) }
    /** The free ring a bridge blows open. */
    fun hole(t: Float): Float = if (t <= a) 0f else b * (1f - exp(-c * (t - a)))
    fun cx(t: Float): Float = when (kind) { Kind.TRAIN -> side * (a - b * t); else -> 0f }
    fun cy(t: Float): Float = when (kind) {
        Kind.TRAIN -> Tuning.H + 0.4f
        Kind.SLAB -> max(thick / 2 + 0.4f, a - 0.5f * Tuning.G * t * t)
        Kind.GEYSER -> max(-thick, -thick + b * t - 0.5f * Tuning.G * t * t)
        else -> 0f
    }
    fun roll(t: Float): Float = when (kind) { Kind.TRAIN -> c * (t - (at + out) / 2); Kind.SLAB, Kind.GEYSER -> c * sin(t * 1.7f); else -> 0f }
    fun ball(t: Float): Float = 4.5f + b * t + a * t * t

    /** Free air between it and you if you were beside it at its time [t]. Below 0 it has you. */
    fun gap(t: Float): Float = when (kind) {
        Kind.TOWER -> { val q = lean(t); Tuning.STREET * cos(q) - Tuning.H * sin(q) - Tuning.R }
        Kind.BRIDGE -> hole(t) - Tuning.R
        Kind.CORE -> Tuning.CORE_Y - Tuning.H - ball(t) - Tuning.R
        else -> {
            val r = roll(t); val dx = -cx(t); val dy = Tuning.H - cy(t); val x = abs(dx * cos(r) + dy * sin(r)) - len / 2; val y = abs(-dx * sin(r) + dy * cos(r)) - thick / 2
            (if (x > 0f && y > 0f) hypot(x, y) else max(x, y)) - Tuning.R
        }
    }

    companion object {
        /** The lean at which a tower touches your line. */
        val CRIT: Float = run { val d = hypot(Tuning.STREET, Tuning.H); acos(Tuning.R / d) - atan2(Tuning.H, Tuning.STREET) }
        const val REST = 1.44f
    }
}
