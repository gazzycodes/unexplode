package com.uruj.unexplode.sim

import java.util.Random
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Lays out the explosions of a district. It first flies the street itself with a rhythm of holds, and then times every explosion so that this flight passes it closely.
 * So there is always a way through, that way is always a daring one, and how far you may stray from it is known.
 * The same seed at the same levels always gives the same street.
 */
class Street(seed: Long) {
    private val r = Random(seed)
    private fun f(a: Float, b: Float) = a + (b - a) * r.nextFloat()
    private var lastEnd: Kind? = null

    /** How a district plays. */
    class Rule(val l: Float, val n: Int, val gapA: Float, val gapB: Float, val air: Float, val lead: Float, val kinds: List<Kind>)
    /** In what order you meet them. Whoever plays well meets them sooner. */
    fun kinds(d: Int, l: Float) = ORDER.take((2 + 1.5f * d + 0.8f * max(0f, l - d)).toInt().coerceIn(2, ORDER.size))
    fun rule(d: Int, l: Float) = Rule(l, 10 + min(d, 6), Tuning.gapA(l), Tuning.gapB(l), Tuning.air(l), Tuning.lead(l), kinds(d, l))

    /** Course time of each hold: from, to. */
    private val holds = ArrayList<FloatArray>()
    fun held(u: Float) = holds.any { u >= it[0] && u < it[1] }
    private fun pace(from: Float) = if (held(from - 0.05f)) -Tuning.BACK else 1f
    /** What the plan makes of an explosion's own time between going off and being passed. */
    private inline fun fly(from: Float, to: Float, t0: Float, step: (Float, Float) -> Float): Float { var w = pace(from); var t = t0; var u = from; val dt = Tuning.DT; while (u < to) { val want = if (held(u)) -Tuning.BACK else 1f; w += (want - w) * min(1f, dt / Tuning.TURN); t = step(t, w); u += dt }; return t }
    private fun plan(from: Float, to: Float) = fly(from, to, 0f) { t, w -> max(0f, t + w * Tuning.DT) }
    private fun plan(h: Hazard, from: Float, to: Float, t0: Float) = fly(from, to, t0) { t, w -> h.tick(t, w, Tuning.DT) }

    /** The explosions of district [d] at level [l], from [z0] on, for someone flying at [v]. */
    fun build(d: Int, z0: Float, v: Float, only: Kind? = null, l: Float = d.toFloat(), /** Kinds that have been met before. */ met: Set<Kind> = emptySet()): List<Hazard> {
        val alone = only != null; val q = if (!alone) rule(d, l) else Rule(l, if (only!!.ends) 0 else 40, Tuning.gapA(l) + 1.0f, Tuning.gapB(l) + 1.0f, Tuning.air(l), Tuning.lead(l), if (only == Kind.TEETH || only == Kind.BRIDGE) listOf(Kind.TOWER, only) else if (only == Kind.SHARD) listOf(Kind.TOWER) else listOf(only) /* what only catches a finger that is down needs something that makes you hold */); holds.clear(); val out = ArrayList<Hazard>(); var u = 2.6f; val at = ArrayList<FloatArray>()
        val fresh = if (alone) emptyList() else q.kinds.filter { it !in met && it != Kind.TOWER }; val tight = min(1f, q.gapA / 0.75f)
        // first the rhythm: when things are passed, and before which of them you hold
        for (i in 0 until q.n) {
            val easy = l < 0.5f && i < 5 && !alone; val new = !alone && i % 2 == 1 && i / 2 < fresh.size
            val hold = if (d == 0 && i == 0 || alone && (i % 2 == 0 || only == Kind.TEETH) || new && fresh[i / 2] == Kind.TEETH) true else r.nextFloat() < Tuning.holds(l)
            val h = if (hold) f(0.26f, if (easy) 0.42f else 0.62f) * tight else 0f; val end = f(0.03f, 0.20f) * tight
            if (hold) { val a = u - end - h; val last = holds.lastOrNull()?.get(1) ?: -9f; if (a > last + 0.16f * tight) holds += floatArrayOf(a, u - end) else holds.last()[1] = u - end }
            at += floatArrayOf(u, if (hold) 1f else 0f); u += f(q.gapA, q.gapB) * (if (easy || new) 1.12f else 1.05f - 0.14f * i / q.n) * (if (r.nextFloat() < 0.22f && !easy && !new) 0.62f else 1f)
        }
        var was: Kind? = null; var side = if (r.nextBoolean()) 1 else -1
        for ((i, e) in at.withIndex()) {
            var made: Hazard? = null; var n = 0; val new = if (!alone && i % 2 == 1) fresh.getOrNull(i / 2) else null
            while (made == null && n++ < 60) {
                val k = if (new != null && n < 40) new else if (alone) q.kinds[i % q.kinds.size] else if (d == 0 && l < 0.5f && i < 3) Kind.TOWER else q.kinds[r.nextInt(q.kinds.size)]
                if (k == was && k != Kind.TOWER && n < 30 && !alone && new == null) continue
                made = make(k, e[0], e[1] > 0.5f && !(alone && n > 30), q, z0, v, if (r.nextFloat() < 0.75f) -side else side)
            }
            if (made == null && !alone) made = make(Kind.TOWER, e[0], false, q, z0, v, side, true)
            if (made != null) { out += made; was = made.kind; side = made.side }
        }
        // shards fly through the gaps: gone by the time the plan gets there, so getting one costs more time than the plan had
        if (d > 0 || l >= 1f || only == Kind.SHARD) for (i in 0 until out.size - 1) { val a = at[i][0]; val b = at[i + 1][0]; if (b - a < 0.72f * tight || r.nextFloat() > (if (only == Kind.SHARD) 1f else SHARDS)) continue
            var s: Hazard? = null; var n = 0; while (s == null && n++ < 24) s = shard(a + (b - a) * f(0.38f, 0.62f), f(1.7f, 2.4f), f(0.16f, 0.36f), z0, v, if (r.nextBoolean()) 1 else -1); if (s != null) out += s }
        out.sortBy { it.z }
        val end = if (alone) (if (only!!.ends) only else Kind.CORE) else if (d < ENDS.size) ENDS[d] else ENDS.filter { it != lastEnd }.let { it[r.nextInt(it.size)] }; lastEnd = end
        val n = out.size; finale(end, u, d, q, z0, v, side, out); for (i in n until out.size) out[i].boss = true; out.last().last = true
        return out
    }

    /**
     * A street that shows itself, for the title and the guide: few things, far apart, each with one long hold that anybody could copy. Its holds are the finger of the show ([held]),
     * so nothing there ever changes its mind. [marks] is how closely things are passed, in turn: 0 insane, 1 close, 2 near, 3 too wide.
     */
    fun calm(kinds: List<Kind>, z0: Float, v: Float, marks: IntArray = CALM_MARKS): List<Hazard> {
        holds.clear(); val out = ArrayList<Hazard>(); var u = 3.3f; var side = 1; val end = kinds.singleOrNull()?.takeIf { it.ends && it != Kind.FAN } ?: Kind.CORE; val body = if (kinds.singleOrNull() == end) emptyList() else kinds
        if (body.isNotEmpty()) for (i in 0 until 40) {
            val k = body[i % body.size]; val mark = marks[i % marks.size]; var h: Hazard? = null; var n = 0; val from = u
            while (h == null && n++ < 600) {
                val want = if (n < 400 || mark == SNAP) mark else 1; val q = Rule(0f, 0, 0f, 0f, when (want) { SNAP -> f(0.5f, 1.3f); 0 -> f(1f, 2f); 1 -> f(2.4f, 4.4f); 2 -> f(5f, 7.5f); else -> f(8.5f, 11f) }, 2.8f, kinds); val hold = f(HELD, 0.9f); val e = when (k) { Kind.BRIDGE -> f(0.75f, 1.0f); Kind.TEETH -> f(0.25f, 0.5f); else -> f(0.06f, 0.30f) }; val lead = max(hold + e + 0.35f, when (k) { Kind.TOWER -> f(2.4f, 3.0f); Kind.BRIDGE -> f(2.3f, 2.9f); Kind.TEETH -> f(2.0f, 2.6f); Kind.FAN -> 2.8f; else -> f(1.8f, 2.9f) })
                holds += floatArrayOf(u - e - max(HELD, hold), u - e); h = if (k == Kind.SHARD) shard(u, max(lead, hold + e + 1.0f), 0f, z0, v, side) else make(k, u, k != Kind.BRIDGE && k != Kind.TEETH && k != Kind.FAN && (k != Kind.SLAB || n < 300), q, z0, v, if (n % 2 == 0) side else -side, false, lead)
                if (h != null) { val g = least(h, u, lead, v); if (k == Kind.SHARD) { if (g > -1.2f) h = null } else if (g < 0.45f || h.kind == Kind.TOWER && h.at < 1.15f || want == SNAP && run { val o = holds.last(); o[1] -= 0.08f; val x = least(h!!, u, lead, v); o[1] += 0.08f; x > -0.1f } || want != SNAP && (0..2).firstOrNull { g < Tuning.near(it, 0f) - 0.15f }.let { it ?: 3 } != want) h = null }; if (h == null) holds.removeAt(holds.size - 1)
            }
            if (h != null) { out += h; side = -h.side }; u = from + CALM_GAP
        }
        val n = out.size; finale(end, u, 0, Rule(0f, 0, 0f, 0f, 2.2f, 2.35f, kinds), z0, v, side, out, true); for (i in n until out.size) out[i].boss = true; out.last().last = true; return out
    }

    /** A shard that has left your line for [extra] seconds of holding when the plan passes it. */
    private fun shard(u: Float, lead: Float, extra: Float, z0: Float, v: Float, side: Int): Hazard? {
        val t = plan(u - lead, u); val h = Hazard(Kind.SHARD, z0 + u * v, side, r.nextInt()); h.trig = lead * v; h.half = 1.5f; h.plan = t; h.at = t - extra * (1f + Tuning.BACK); if (h.at !in 0.5f..1.7f) return null
        h.a = Tuning.STREET + 1f; h.b = h.a / h.at; h.c = f(-4f, 5f); if (extra > 0f && h.gap(t) < 2.5f) return null; return h
    }

    /** The least air the plan leaves while you pass [h]. */
    private fun least(h: Hazard, u: Float, lead: Float, v: Float): Float { var g = 99f; for (i in -4..4) g = min(g, h.gap(plan(h, u - lead, u + i * h.half / v / 4f, 0f))); return g }

    /** The end of a district: its own kind of trouble, and a fuel tank to win. */
    private fun finale(k: Kind, u: Float, d: Int, q: Rule, z0: Float, v: Float, side: Int, out: ArrayList<Hazard>, calm: Boolean = false) {
        val l = q.l
        when (k) {
            Kind.FAN -> { var c = u + 2.0f; val n = 3 + (if (l > 7f) 1 else 0); val step = max(0.62f, 1.15f - 0.05f * l)
                for (i in 0 until n) { if (i % 2 == 0) { val h = f(0.22f, 0.40f); val e = f(0.04f, 0.18f); holds += floatArrayOf(c - e - h, c - e) }; c += step }
                c = u + 2.0f; for (i in 0 until n) { val h = make(Kind.FAN, c, false, q, z0, v, if (i % 2 == 0) side else -side)!!; out += h; c += step } }
            Kind.AVENUE -> { val c = u + 2.6f; val lead = 2.75f; val n = 5 + (if (l > 8f) 1 else 0); val step = max(0.42f, 0.62f - 0.02f * l); holds += floatArrayOf(c - 0.14f - 0.78f, c - 0.14f); if (l > 3f) holds += floatArrayOf(c + 2.5f * step - 0.2f, c + 2.5f * step)
                for (i in 0 until n) { val p = c + i * step; var h: Hazard? = null; var t = 0; while (h == null && t++ < (if (calm) 300 else 40)) { h = make(Kind.AVENUE, p, false, if (calm) Rule(0f, 0, 0f, 0f, f(2.4f, 5f), 0f, q.kinds) else q, z0, v, if (i % 2 == 0) side else -side, true, lead + i * step); if (calm && h != null && least(h, p, lead + i * step, v) < 0.45f) h = null }; if (h != null) out += h } }
            Kind.VOID -> { // two things that make you hold, and behind them the one that must not be fed
                var p = u + 2.0f; for (i in 0..1) { val hold = if (calm) f(HELD, 0.65f) else f(0.40f, 0.52f); val e = f(0.05f, 0.16f); holds += floatArrayOf(p - e - hold, p - e); var h: Hazard? = null; var t = 0; while (h == null && t++ < (if (calm) 400 else 60)) { val a = if (calm) f(2.4f, 3.0f) else 0f; h = make(Kind.TOWER, p, true, if (calm) Rule(0f, 0, 0f, 0f, f(2.4f, 5f), 0f, q.kinds) else q, z0, v, if (i == 0) side else -side, false, a); if (calm && h != null && least(h, p, a, v) < 0.45f) h = null }; if (h != null) out += h; p += if (calm) 1.5f else 1.25f }
                val c = p + 0.15f; val lead = 3.9f; val h = Hazard(Kind.VOID, z0 + c * v, 1, r.nextInt()); h.half = 8f; h.trig = lead * v; h.a = 0.20f; h.c = 0.40f + 0.02f * min(10f, l); val m = q.air * 1.2f; val want = (Tuning.CORE_Y - Tuning.H - Tuning.R - 5f - m) / 21f
                var lo = 0.2f; var hi = 1.24f; repeat(24) { val x = (lo + hi) / 2; if (plan(h, c - lead, c, x) < want) lo = x else hi = x }; h.t = lo; h.b = lo; h.plan = plan(h, c - lead, c, lo); h.at = h.plan; out += h }
            else -> { // the core: its hold is the longest
                val c = u + 2.2f; val lead = 3.4f; val long = 1.05f + 0.05f * min(6f, l); holds += floatArrayOf(c - 0.10f - long, if (calm) c + 9f / v + 0.08f else c - 0.10f)
                val h = Hazard(Kind.CORE, z0 + c * v, 1, r.nextInt()); h.half = 9f; h.trig = lead * v; h.plan = plan(c - lead, if (calm) c - 9f / v else c); h.forced = true; h.at = h.plan + 0.12f; h.a = 3.2f; h.b = (Tuning.CORE_Y - Tuning.H - Tuning.R - 4.5f) / h.at - h.a * h.at; out += h }
        }
    }

    private fun make(k: Kind, u: Float, hold: Boolean, q: Rule, z0: Float, v: Float, side: Int, any: Boolean = false, ahead: Float = 0f): Hazard? {
        val lead = if (ahead > 0f) ahead else when (k) { Kind.BRIDGE -> f(1.25f, 1.9f) * min(1f, q.lead / 1.95f); Kind.TOWER -> f(q.lead - 0.35f, q.lead + 0.25f); Kind.TEETH -> f(2.0f, 2.4f); Kind.FAN -> 2.8f; else -> f(1.6f, 2.4f) }
        val t = plan(u - lead, u); val h = Hazard(k, z0 + u * v, side, r.nextInt()); h.trig = lead * v; h.plan = t; val m = q.air * f(0.75f, 1.35f)          // metres of air the plan leaves
        when (k) {
            Kind.TOWER, Kind.AVENUE -> {
                h.half = 6f; h.thick = f(13f, 17f); h.len = if (k == Kind.AVENUE) f(76f, 100f) else f(52f, 84f)
                // find the fall that leaves m metres at time t
                var lo = 0.8f; var hi = if (k == Kind.AVENUE) 6.5f else 3.4f; h.at = lo; if (h.gap(t) > m) return null; h.at = hi; if (h.gap(t) < m) return null
                repeat(24) { val x = (lo + hi) / 2; h.at = x; if (h.gap(t) < m) lo = x else hi = x }
                h.forced = h.gap(lead) < 0f; if (hold && !h.forced && !any) return null
            }
            Kind.BRIDGE -> {
                h.half = 5f; h.a = f(0.16f, 0.30f); h.b = 15f; h.at = 0f; if (t < h.a + 0.22f) return null
                val want = m + Tuning.R; h.c = -ln(1f - want / h.b) / (t - h.a); if (h.c !in 0.12f..2.2f) return null; h.at = h.a - ln(1f - Tuning.R / h.b) / h.c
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
            Kind.TEETH -> {
                // the plan holds until just before, so it slips through while they are still opening
                h.half = 3f; h.a = f(6.6f, 8.0f); h.c = 2.3f; val want = 1f - (m + Tuning.R) / h.a; var lo = 1.3f; var hi = 7f; h.b = lo; if (plan(h, u - lead, u, 0f) < want) return null; h.b = hi; if (plan(h, u - lead, u, 0f) > want) return null
                repeat(20) { val x = (lo + hi) / 2; h.b = x; if (plan(h, u - lead, u, 0f) > want) lo = x else hi = x }; h.plan = plan(h, u - lead, u, 0f); h.at = 1f - Tuning.R / h.a
            }
            Kind.FAN -> {
                h.half = 1.8f; h.b = -side * f(0.92f, 1.28f) * (1f + 0.035f * min(14f, q.l)); val most = 0.68f * (Tuning.HUB - Tuning.H) - Tuning.WIDE - Tuning.R; val off = asin((min(m, most) + Tuning.WIDE + Tuning.R) / (Tuning.HUB - Tuning.H))
                h.a = -PI.toFloat() / 2f + (if (r.nextBoolean()) off else -off) - h.b * t; h.at = 0f
            }
            Kind.CORE, Kind.VOID, Kind.SHARD -> return null
        }
        return h
    }

    companion object {
        /** The shortest hold of a street that shows itself, the time between two things on it, and how closely it passes them. */
        /** How often a gap has a shard in it; and the mark for a hold that ends right on time. */
        const val SHARDS = 0.34f; const val SNAP = 4
        const val HELD = 0.55f; const val CALM_GAP = 3.6f; val CALM_MARKS = intArrayOf(1)
        val TITLE = listOf(Kind.TOWER, Kind.TRAIN, Kind.FAN, Kind.TOWER, Kind.SLAB)
        val ORDER = listOf(Kind.TOWER, Kind.BRIDGE, Kind.TRAIN, Kind.TEETH, Kind.SLAB, Kind.GEYSER, Kind.FAN)
        val ENDS = listOf(Kind.CORE, Kind.FAN, Kind.AVENUE, Kind.VOID)
    }
}
