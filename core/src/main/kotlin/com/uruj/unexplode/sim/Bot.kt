package com.uruj.unexplode.sim

import java.util.Random

/** Players of straw. Each has one habit, a slow eye and an unsteady finger. */
class Bot(seed: Long, val habit: Habit,  /** Seconds by which its eye misjudges when something arrives. */ val blur: Float = 0.06f, val delay: Float = 0.18f, /** Goes for shards, and for the moment when letting go is just safe. */ val greedy: Boolean = false) {
    enum class Habit { NEVER, ALWAYS, MASHER, PANIC, SAFE, DARING, CHOOSER }
    private val r = Random(seed * 31 + habit.ordinal); private var n = 0; private var on = false; private var flip = 0f
    private val eye = HashMap<Hazard, Float>(); private val line = ArrayDeque<Boolean>()

    /** Called once per step: is the finger down? */
    fun finger(s: Sim): Boolean {
        if (n++ % 4 == 0) on = think(s)
        line.addLast(on); val wait = if (habit == Habit.MASHER) 0 else (delay / 2 * 120).toInt()          // it plans ahead, so only half of its slowness shows
        while (line.size > wait + 1) line.removeFirst(); return line.first()
    }
    private fun think(s: Sim): Boolean {
        if (s.armed != null) return s.charge < 0.25f
        if (s.over > 0f) return false
        when (habit) {
            Habit.NEVER -> return false; Habit.ALWAYS -> return true
            Habit.MASHER -> { flip -= 4 * Tuning.DT; if (flip <= 0f) { flip = 0.08f + r.nextFloat() * 0.4f; return !on }; return on }
            else -> {}
        }
        val all = s.hazards.filter { !it.done && it.live && it.z + it.half > s.z }; val live = all.filter { !it.kind.prize }; val lure = if (greedy) all.firstOrNull { it.kind.prize && it.z > s.z } else null; if (live.isEmpty() && lure == null) return false
        if (habit == Habit.PANIC) return live.any { s.foresee(it, 9f, 9f) + err(it, s) < 1.5f && !it.kind.defiant }          // holds as long as anything looks as if it would hit
        if (greedy && s.back && s.foe != null) { val n = s.need + err(s.foe!!, s) * 0.02f; if (n < 0.5f) return n > 0.06f }
        val aim = if (greedy) 1.2f else if (habit == Habit.SAFE) 8f else if (habit == Habit.DARING) 1.6f else if (s.fuel > 0.7f) 3.2f else 2.4f
        val seen = live.take(4); var best = -1e9f; var act = false
        for (from in STARTS) for (len in LENGTHS) {
            if (len == 0f && from > 0f) continue; if (len * s.burn > s.fuel + 0.03f) continue
            var v = -len * (if (habit == Habit.SAFE) 0.2f else 1.6f) - from * 0.02f
            if (lure != null && s.fuel > 0.45f && s.foresee(lure, from, from + len) + err(lure, s) * 0.5f < -0.5f) v += 3f
            for (h in seen) { val g = s.foresee(h, from, from + len) + err(h, s); v += if (g < 0.35f) -100f + g else if (h.kind == Kind.CORE || h.kind == Kind.VOID) 0f else if (g < aim) -(aim - g) * 0.7f else if (habit == Habit.SAFE) 0f else if (!h.red && kotlin.math.abs(g - h.alone) < Tuning.MOVED) 0f else -minOf(g - aim, 6f) * 0.55f }
            if (v > best) { best = v; act = from == 0f && len > 0f }
        }
        return act
    }
    /** The misjudgement: the same for one thing all the way, in metres near the edge, and it shrinks as it comes closer. */
    private fun err(h: Hazard, s: Sim): Float { val e = eye.getOrPut(h) { r.nextGaussian().toFloat() }; val far = ((h.z - s.z) / s.v).coerceIn(0f, 2f); return e * blur * 24f * (0.45f + 0.55f * far) }
    private companion object { val STARTS = floatArrayOf(0f, 0.12f, 0.3f, 0.5f, 0.8f); val LENGTHS = floatArrayOf(0f, 0.07f, 0.14f, 0.22f, 0.3f, 0.4f, 0.5f, 0.65f, 0.8f, 1.0f, 1.25f) }
}
