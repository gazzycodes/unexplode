package com.uruj.unexplode.sim

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/** Every number that decides how the game feels. Metres, seconds, radians. */
object Tuning {
    const val DT = 1f / 120f
    /** You: a small craft on a straight line above the middle of the road. */
    const val H = 9f; const val R = 1.0f
    /** The road between the fronts of the houses is twice this wide. */
    const val STREET = 14f
    /** How fast the world runs backwards while you hold, and how quickly it turns round. */
    const val BACK = 1.15f; const val TURN = 0.045f
    /** Fuel per second of rewinding. */
    const val BURN = 0.42f
    /** What a close call gives back: insane, close, near. */
    val REFILL = floatArrayOf(0.44f, 0.27f, 0.11f)
    val PAY = intArrayOf(60, 25, 10)
    /** What a close call adds to the overdrive, how long that lasts, and how fast you are in it. */
    val CHARGE = floatArrayOf(0.22f, 0.13f, 0.03f)
    /** Letting go within this many seconds after it has become safe is a snap; whoever is a blink too early is held for that blink. */
    fun snap(l: Float) = 0.13f - 0.05f * up(l, 1f, 9f)
    fun grace(l: Float) = 0.045f + 0.075f * (1f - up(l, 0f, 1.6f))
    /** How many of the things on a street want you to hold. */
    fun holds(l: Float) = 0.58f + 0.24f * up(l, 0.5f, 2.5f)
    const val SNAP_PAY = 40; const val SNAP_FUEL = 0.10f; const val SNAP_DRIVE = 0.10f
    /** After a snap everything rushes for a moment. */
    const val RUSH = 0.42f; const val RUSH_PACE = 1.55f
    /** A shard is yours when it is this near; what it pays, and what it adds to the overdrive. */
    const val REACH = 2.6f; const val SHARD_PAY = 120; const val SHARD_DRIVE = 0.34f
    /** By how many metres you must have changed how something passes, before it counts as yours. */
    const val MOVED = 0.6f
    const val OVER = 4.0f; const val OVER_PACE = 1.55f; const val SMASH = 45
    const val MOST_NERVE = 20
    /** Falling things fall slowly: they are as big as houses. */
    const val G = 14f
    /** Flying speed at the start, and what each level adds. */
    const val V0 = 46f; const val VUP = 5f
    const val CORE_Y = 36f
    /** A turbine hangs over the road: its hub, how far its blades reach, half their width. */
    const val HUB = 20.5f; const val BLADE = 13.6f; const val WIDE = 0.9f

    // ------------------------------------------------ how hard it is at level L. Nothing here ever stops climbing, it only climbs more slowly
    private fun up(l: Float, from: Float, over: Float) = 1f - exp(-max(0f, l - from) / over)
    fun speed(l: Float) = V0 + VUP * min(8f, l) + 28f * up(l, 8f, 8f)
    /** Seconds between two things: the least and the most. */
    fun gapA(l: Float) = (1.55f - 0.80f * min(1f, l / 4f)) * (1f - 0.55f * up(l, 4f, 10f))
    fun gapB(l: Float) = (2.05f - 1.00f * min(1f, l / 4f)) * (1f - 0.55f * up(l, 4f, 10f))
    /** Metres of air on the way through that every street has. */
    fun air(l: Float) = (2.4f - 0.7f * min(1f, l / 4f)) * (1f - 0.45f * up(l, 4f, 12f))
    /** Seconds you get to see it coming. */
    fun lead(l: Float) = 2.35f - 0.40f * min(1f, l / 4f) - 0.45f * up(l, 4f, 10f)
    fun burn(l: Float) = BURN * (1f + 0.65f * up(l, 0f, 9f))
    /** What it costs to hold a blast that is already as small as it gets, next to a real rewind. At first that is forgiven, later you have to wait for the right moment. */
    fun pinned(l: Float) = 0.35f + 0.65f * up(l, 0f, 9f)
    fun refill(l: Float) = 1.08f - 0.50f * up(l, 0f, 11f)
    /** How much time slows when something is about to touch you: 1 is not at all. */
    fun calm(l: Float) = 0.42f + 0.38f * up(l, 2f, 10f)
    /** What counts as near gets stricter: 0 insane, 1 close, 2 near. */
    fun near(tier: Int, l: Float): Float { val k = up(l, 0f, 5f); return when (tier) { 0 -> 1.7f - 0.5f * k; 1 -> 4.2f - 1.2f * k; else -> 7.6f - 2.0f * k } }
}
