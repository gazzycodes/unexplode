package com.uruj.unexplode

import com.uruj.unexplode.sim.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class SimTest {
    private fun play(seed: Long, h: Bot.Habit, blur: Float = 0.06f, delay: Float = 0.18f, limit: Float = 200f): Sim { val s = Sim(seed); val b = Bot(seed, h, blur, delay); while (!s.dead && s.time < limit) { s.press(b.finger(s)); s.step(); s.events.clear() }; return s }
    private fun middle(h: Bot.Habit, blur: Float = 0.06f, delay: Float = 0.18f) = (1L..21L).map { play(it, h, blur, delay).time }.sorted()[10]

    @Test fun carelessAndSafePlayDieEarly() { assertTrue(middle(Bot.Habit.NEVER) < 6f); assertTrue(middle(Bot.Habit.ALWAYS) < 12f); assertTrue(middle(Bot.Habit.SAFE) < 26f); assertTrue(middle(Bot.Habit.PANIC) < 26f) }
    @Test fun readingAheadWins() { val c = middle(Bot.Habit.CHOOSER); assertTrue("$c", c > 3.5f * middle(Bot.Habit.SAFE) && c > 3.5f * middle(Bot.Habit.PANIC)) }
    @Test fun sameSeedSameRun() { val a = play(5, Bot.Habit.CHOOSER); val b = play(5, Bot.Habit.CHOOSER); assertEquals(a.score, b.score); assertEquals(a.z, b.z, 0f) }
    @Test fun rewindingUndoesExactly() { for (k in Kind.values()) { val h = Street(4).build(3, 0f, 60f, k).first(); val was = listOf(h.gap(0f), h.gap(0.7f)); h.t = 2.5f; h.t = 0.7f; assertEquals(was[1], h.gap(h.t), 0f); h.t = 0f; assertEquals(was[0], h.gap(h.t), 0f) } }
    /** The street is laid out round a flight that gets through: at the planned moment there is air, and never so much that it is boring. */
    @Test fun everyStreetHasAWay() { for (seed in 1L..120L) for (d in 0..8) for (h in Street(seed).build(d, 0f, 60f)) { val g = h.gap(h.plan); assertTrue("seed $seed district $d ${h.kind} air $g", g > 0.5f && (h.kind == Kind.CORE || g < 5f)) } }
    @Test fun nothingKillsBeforeItGoesOff() { for (seed in 1L..60L) for (h in Street(seed).build(4, 0f, 60f)) if (h.kind != Kind.BRIDGE) assertTrue("${h.kind}", h.gap(0f) > 2f) }
    @Test fun explosionsComeInOrderAndLeaveRoom() { for (seed in 1L..120L) for (d in 0..8) { val l = Street(seed).build(d, 0f, 60f); for ((a, b) in l.zipWithNext()) assertTrue("seed $seed district $d ${b.z - a.z}", b.z - b.half - a.z - a.half > 4f) } }
    @Test fun fuelRunsOutAndSaysSo() { val s = Sim(3); s.press(true); var dry = false; while (!s.dead) { s.step(); if (s.events.any { it.type == Ev.DRY }) dry = true; s.events.clear() }; assertTrue(dry) }
    @Test fun aCoreFillsTheTankAndOpensTheNextDistrict() { var seen = 0; for (seed in 1L..12L) { val s = Sim(seed); val b = Bot(seed, Bot.Habit.CHOOSER, 0f, 0f); while (!s.dead && s.time < 80f) { s.press(b.finger(s)); s.step(); if (s.events.any { it.type == Ev.BOOM }) { seen++; assertEquals(1f, s.fuel, 0.001f); assertTrue(s.district > 0) }; s.events.clear() } }; assertTrue("$seen", seen >= 10) }
    /** Whoever dies could still have been saved a moment before: no death comes out of nothing. */
    @Test fun deathsAreFair() { var fair = 0; var all = 0
        for (seed in 1L..40L) { val hist = ArrayList<Boolean>(); val s = Sim(seed); val b = Bot(seed, Bot.Habit.DARING, 0.10f, 0.25f); while (!s.dead && s.time < 120f) { val f = b.finger(s); hist += f; s.press(f); s.step(); s.events.clear() }; if (!s.dead || s.dry) continue; all++
            // fly it again up to 1.3 seconds before the end, then let a perfect eye take over
            val cut = hist.size - 156 - 60; val r = Sim(seed); for (i in 0 until cut) { r.press(hist[i]); r.step(); r.events.clear() }; val p = Bot(seed, Bot.Habit.CHOOSER, 0f, 0f); var n = 0; while (!r.dead && n++ < 420) { r.press(p.finger(r)); r.step(); r.events.clear() }; if (!r.dead) fair++ }
        assertTrue("$fair of $all", all > 10 && fair >= all * 0.88f) }
    @Test fun nothingIsEverLost() { for (seed in 1L..10L) { val s = play(seed, Bot.Habit.MASHER, limit = 60f); assertFalse(s.z.isNaN() || s.fuel.isNaN()); assertTrue(s.fuel in 0f..1f) } }
}
