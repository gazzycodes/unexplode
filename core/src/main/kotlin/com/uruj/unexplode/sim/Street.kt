package com.uruj.unexplode.sim

import java.util.Random
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Lays out the explosions of a district. It first flies the street itself with a rhythm of holds, and then times every explosion so that this flight passes it closely.
 * So there is always a way through, that way is always a daring one, and how far you may stray from it is known.
 */
class Street(seed: Long) {
    private val r = Random(seed)
    private fun f(a: Float, b: Float) = a + (b - a) * r.nextFloat()

    /** How a district plays. */
    class Rule(val n: Int, val gapA: Float, val gapB: Float, val near: Float, val kinds: List<Kind>, val lead: Float)
    fun rule(d: Int): Rule {
        val k = min(1f, d / 4f)
        val kinds = when (d) { 0 -> listOf(Kind.TOWER, Kind.TOWER, Kind.BRIDGE); 1 -> listOf(Kind.TOWER, Kind.BRIDGE, Kind.TRAIN); 2 -> listOf(Kind.TOWER, Kind.BRIDGE, Kind.TRAIN, Kind.SLAB); else -> listOf(Kind.TOWER, Kind.BRIDGE, Kind.TRAIN, Kind.SLAB, Kind.GEYSER) }
        return Rule(12 + 3 * min(d, 5), 1.65f - 0.85f * k, 2.15f - 1.05f * k, 2.2f - 0.5f * k, kinds, 2.30f - 0.35f * k)
    }

    /** Course time of each hold: from, to. */
    private val holds = ArrayList<FloatArray>()
    private fun held(u: Float) = holds.any { u >= it[0] && u < it[1] }
    /** What the plan makes of an explosion's own time between going off and being passed. */
    private fun plan(from: Float, to: Float): Float { var w = if (held(from - 0.05f)) -Tuning.BACK else 1f; var t = 0f; var u = from; val dt = Tuning.DT; while (u < to) { val want = if (held(u)) -Tuning.BACK else 1f; w += (want - w) * min(1f, dt / Tuning.TURN); t = max(0f, t + w * dt); u += dt }; return t }

    /** The explosions of district [d], from [z0] on, for someone flying at [v]. */
    fun build(d: Int, z0: Float, v: Float, only: Kind? = null): List<Hazard> {
        val q = if (only == null) rule(d) else Rule(if (only == Kind.CORE) 0 else 60, 2.6f, 3.0f, 2.2f, listOf(only), 2.35f); holds.clear(); val out = ArrayList<Hazard>(); var u = 2.6f; val at = ArrayList<FloatArray>()
        // first the rhythm: when things are passed, and before which of them you hold
        for (i in 0 until q.n) {
            val easy = d == 0 && i < 5 && only == null
            val hold = if (d == 0 && i == 0 || only != null && i % 2 == 0) true else r.nextFloat() < 0.62f
            val h = if (hold) f(0.26f, if (easy) 0.42f else 0.62f) else 0f; val end = f(0.02f, 0.20f)
            if (hold) { val a = u - end - h; val last = holds.lastOrNull()?.get(1) ?: -9f; if (a > last + 0.16f) holds += floatArrayOf(a, u - end) else holds.last()[1] = u - end }
            at += floatArrayOf(u, if (hold) 1f else 0f); u += f(q.gapA, q.gapB) * (if (easy) 1.12f else 1.05f - 0.14f * i / q.n) * (if (r.nextFloat() < 0.22f && !easy) 0.62f else 1f)
        }
        var was: Kind? = null; var side = if (r.nextBoolean()) 1 else -1
        for ((i, e) in at.withIndex()) {
            var made: Hazard? = null; var n = 0
            while (made == null && n++ < 60) {
                val k = if (d == 0 && i < 3 && only == null) Kind.TOWER else q.kinds[r.nextInt(q.kinds.size)]
                if (k == was && k != Kind.TOWER && n < 30 && only == null) continue
                made = make(k, e[0], e[1] > 0.5f, q, z0, v, if (r.nextFloat() < 0.75f) -side else side)
            }
            if (made == null && only == null) made = make(Kind.TOWER, e[0], false, q, z0, v, side, true)
            if (made != null) { out += made; was = made.kind; side = made.side }
        }
        // the core stands at the end, and its hold is the longest
        val c = u + 2.2f; val lead = 3.4f; val long = 1.05f + 0.05f * min(d, 6); holds += floatArrayOf(c - 0.10f - long, c - 0.10f)
        val h = Hazard(Kind.CORE, z0 + c * v, 1, r.nextInt()); h.half = 9f; h.trig = lead * v; h.plan = plan(c - lead, c); h.forced = true; h.at = h.plan + 0.12f; h.a = 3.2f; h.b = (Tuning.CORE_Y - Tuning.H - Tuning.R - 4.5f) / h.at - h.a * h.at; out += h
        return out
    }

    private fun make(k: Kind, u: Float, hold: Boolean, q: Rule, z0: Float, v: Float, side: Int, any: Boolean = false): Hazard? {
        val lead = when (k) { Kind.BRIDGE -> f(1.25f, 1.9f); Kind.TOWER -> f(q.lead - 0.35f, q.lead + 0.25f); else -> f(1.6f, 2.4f) }
        val t = plan(u - lead, u); val h = Hazard(k, z0 + u * v, side, r.nextInt()); h.trig = lead * v; h.plan = t; val m = q.near * f(0.75f, 1.35f)          // metres of air the plan leaves
        when (k) {
            Kind.TOWER -> {
                h.half = 6f; h.thick = f(13f, 17f); h.len = f(52f, 84f)
                // find the fall that leaves m metres at time t
                var lo = 0.8f; var hi = 3.4f; h.at = lo; if (h.gap(t) > m) return null; h.at = hi; if (h.gap(t) < m) return null
                repeat(24) { val x = (lo + hi) / 2; h.at = x; if (h.gap(t) < m) lo = x else hi = x }
                h.forced = h.gap(lead) < 0f; if (hold && !h.forced && !any) return null
            }
            Kind.BRIDGE -> {
                h.half = 5f; h.a = f(0.16f, 0.30f); h.b = 15f; h.at = 0f; if (t < h.a + 0.22f) return null
                val want = m + Tuning.R; h.c = -kotlin.math.ln(1f - want / h.b) / (t - h.a); if (h.c !in 0.12f..2.2f) return null; h.at = h.a - kotlin.math.ln(1f - Tuning.R / h.b) / h.c
            }
            Kind.TRAIN -> {
                // it breaks out of the front in the same moment it goes off, so you see it for as long as it matters
                h.half = 3.5f; h.len = f(22f, 28f); h.thick = 6.6f; h.c = f(-0.14f, 0.14f); val reach = h.len / 2 + Tuning.R; if (t < 0.45f) return null
                val before = hold || r.nextFloat() < 0.35f; h.a = Tuning.STREET + 1f + h.len / 2
                h.b = if (before) (h.a - reach - m) / t else (h.a + reach + m) / t; if (h.b < 7.5f || h.b > 34f) return null
                h.at = (h.a - reach) / h.b; h.out = (h.a + reach) / h.b; h.forced = lead > h.at - 0.02f && lead < h.out + 0.02f; if (hold && !h.forced) return null
            }
            Kind.SLAB -> {
                h.half = 5f; h.len = f(20f, 27f); h.thick = f(4f, 5.5f); h.c = f(-0.10f, 0.10f); val reach = h.thick / 2 + Tuning.R; val fell = 0.5f * Tuning.G * t * t
                h.a = Tuning.H + (if (hold || r.nextFloat() < 0.4f) reach + m + fell else fell - reach - m); if (h.a < 24f || h.a > 62f) return null
                h.at = sqrt(2 * (h.a - Tuning.H - reach) / Tuning.G); h.out = sqrt(2 * (h.a - Tuning.H + reach) / Tuning.G); h.forced = lead > h.at - 0.02f && lead < h.out + 0.02f; if (hold && !h.forced) return null
            }
            Kind.GEYSER -> {
                h.half = 5f; h.len = f(15f, 21f); h.thick = f(4f, 5f); h.c = f(-0.12f, 0.12f); val reach = h.thick / 2 + Tuning.R
                // it comes down again just after the plan has passed under it
                h.b = (Tuning.H + reach + m + h.thick + 0.5f * Tuning.G * t * t) / t; if (h.b !in 21f..31f) return null
                val g = Tuning.G; fun cross(y: Float, up: Boolean): Float { val s = h.b * h.b - 2 * g * (y + h.thick); return if (s < 0f) -1f else (h.b + (if (up) -1 else 1) * sqrt(s)) / g }
                val over = cross(Tuning.H + reach, true); h.at = cross(Tuning.H - reach, true); h.out = cross(Tuning.H + reach, false); if (over < 0f || t < over + 0.25f || h.out - over < 0.7f) return null
                h.forced = h.gap(lead) < 0f; if (hold && !h.forced) return null
            }
            Kind.CORE -> return null
        }
        return h
    }
}
