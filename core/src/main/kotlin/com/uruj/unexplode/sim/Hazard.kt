package com.uruj.unexplode.sim

import kotlin.math.PI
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
 * SLAB drops from the sky: under it, or over it when it has landed. GEYSER throws a piece of road up: pass while it is over you.
 * TEETH don't obey you: they close while you hold and open when you let go. FAN turns over the road: pass between two blades.
 * A SHARD is no danger: a piece of time that crosses your line and is gone before you get there. Pull it back into your way and it is yours.
 * A district ends with a CORE, with FANs, with an AVENUE where all the houses fall at once, or with a VOID, a core that feeds on your rewinding.
 */
enum class Kind { TOWER, BRIDGE, TRAIN, SLAB, GEYSER, CORE, TEETH, FAN, AVENUE, VOID, SHARD;
    /** Something to win, not something that hits. */
    val prize get() = this == SHARD
    val falls get() = this == TOWER || this == AVENUE
    /** It lives against the clock of the city. */
    val defiant get() = this == TEETH || this == VOID
    /** Its own rule, that needs more than one time to sink in. */
    val asks get() = this == CORE || this == TEETH || this == FAN || this == AVENUE || this == VOID
    val ends get() = this == CORE || this == FAN || this == AVENUE || this == VOID }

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
    /** The last thing of a district: when it is behind you, everything goes off. */
    var last = false; var boss = false
    /** Seconds since you flew right through it, or below 0. */
    var smash = -1f
    /** For how long you held while it was the next thing to come. */
    var held = 0f
    /** It would have hit you if you had done nothing: whatever happens now is your doing. */
    var red = false
    /** The air it would have left all by itself, from the moment it went off. */
    var alone = 99f
    /** For how long letting go has been safe while you still held; and whether you let go right then. */
    var safeFor = 0f; var snap = false
    /** Its next own time, when the city's clock runs at [w] for [dt]. */
    fun tick(t: Float, w: Float, dt: Float): Float = when (kind) {
        Kind.TEETH -> (t - w * (if (w < 0f) c else b) * dt).coerceIn(0f, 1f)
        Kind.VOID -> (t - w * (if (w < 0f) c else a) * dt).coerceIn(0f, 1.25f)
        else -> max(0f, t + w * dt)
    }
    /** Teeth: how far their points are from your line. */
    fun open(t: Float) = a * (1f - t)
    fun turn(t: Float) = a + b * t

    // ------------------------------------------------ where it is
    /** How far a tower has tipped over. */
    fun lean(t: Float): Float { if (t <= 0f) return 0f; val k = 1.6f / at; return min(REST, CRIT * (cosh(k * min(t, at * 2.2f)) - 1f) / (cosh(1.6f) - 1f)) }
    /** The free ring a bridge blows open. */
    fun hole(t: Float): Float = if (t <= a) 0f else b * (1f - exp(-c * (t - a)))
    fun cx(t: Float): Float = when (kind) { Kind.TRAIN, Kind.SHARD -> side * (a - b * t); else -> 0f }
    fun cy(t: Float): Float = when (kind) {
        Kind.TRAIN -> Tuning.H + 0.4f
        Kind.SHARD -> Tuning.H + c * (t - at)
        Kind.SLAB -> max(thick / 2 + 0.4f, a - 0.5f * Tuning.G * t * t)
        Kind.GEYSER -> max(-thick, -thick + b * t - 0.5f * Tuning.G * t * t)
        else -> 0f
    }
    fun roll(t: Float): Float = when (kind) { Kind.TRAIN -> c * (t - (at + out) / 2); Kind.SLAB, Kind.GEYSER -> c * sin(t * 1.7f); else -> 0f }
    fun ball(t: Float): Float = if (kind == Kind.VOID) 5f + 21f * t else 4.5f + b * t + a * t * t

    /** Free air between it and you if you were beside it at its time [t]. Below 0 it has you. */
    fun gap(t: Float): Float = when (kind) {
        Kind.TOWER, Kind.AVENUE -> { val q = lean(t); Tuning.STREET * cos(q) - Tuning.H * sin(q) - Tuning.R }
        Kind.BRIDGE -> hole(t) - Tuning.R
        Kind.TEETH -> open(t) - Tuning.R
        Kind.FAN -> { val s = PI.toFloat() / 2f; var q = (turn(t) + PI.toFloat() / 2f) % s; if (q < 0f) q += s; val near = min(q, s - q); (Tuning.HUB - Tuning.H) * sin(near) - Tuning.WIDE - Tuning.R }
        Kind.CORE, Kind.VOID -> Tuning.CORE_Y - Tuning.H - ball(t) - Tuning.R
        Kind.SHARD -> hypot(cx(t), cy(t) - Tuning.H) - Tuning.REACH
        else -> {
            val r = roll(t); val dx = -cx(t); val dy = Tuning.H - cy(t); val x = abs(dx * cos(r) + dy * sin(r)) - len / 2; val y = abs(-dx * sin(r) + dy * cos(r)) - thick / 2
            (if (x > 0f && y > 0f) hypot(x, y) else max(x, y)) - Tuning.R
        }
    }

    /** The point of it that comes closest to you, across the street: that is where the spark jumps over. */
    fun spot(t: Float, o: FloatArray) { val h = Tuning.H
        when (kind) {
            Kind.TOWER, Kind.AVENUE -> { val q = lean(t); val d = Tuning.STREET * sin(q) + h * cos(q); o[0] = side * (Tuning.STREET - d * sin(q)); o[1] = d * cos(q) }
            Kind.BRIDGE -> { o[0] = side * hole(t) * 0.8f; o[1] = h + hole(t) * 0.6f }
            Kind.TEETH -> { o[0] = side * open(t); o[1] = h }
            Kind.FAN -> { val s = PI.toFloat() / 2f; var q = (turn(t) + s) % s; if (q < 0f) q += s; val off = if (q < s - q) q else q - s; val d = (Tuning.HUB - h) * cos(off); o[0] = d * sin(off); o[1] = Tuning.HUB - d * cos(off) }
            Kind.CORE, Kind.VOID -> { o[0] = 0f; o[1] = Tuning.CORE_Y - ball(t) }
            Kind.SHARD -> { o[0] = cx(t); o[1] = cy(t) }
            else -> { val r = roll(t); val dx = -cx(t); val dy = h - cy(t); val x = (dx * cos(r) + dy * sin(r)).coerceIn(-len / 2, len / 2); val y = (-dx * sin(r) + dy * cos(r)).coerceIn(-thick / 2, thick / 2); o[0] = cx(t) + x * cos(r) - y * sin(r); o[1] = cy(t) + x * sin(r) + y * cos(r) }
        } }

    companion object {
        /** The lean at which a tower touches your line. */
        val CRIT: Float = run { val d = hypot(Tuning.STREET, Tuning.H); acos(Tuning.R / d) - atan2(Tuning.H, Tuning.STREET) }
        const val REST = 1.44f
    }
}
