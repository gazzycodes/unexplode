package com.uruj.unexplode

import com.uruj.unexplode.sim.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.min

class SimTest {
    private fun play(seed: Long, h: Bot.Habit, blur: Float = 0.06f, delay: Float = 0.18f, limit: Float = 200f): Sim { val s = Sim(seed); val b = Bot(seed, h, blur, delay); while (!s.dead && s.time < limit) { s.press(b.finger(s)); s.step(); s.events.clear() }; return s }
    private fun middle(h: Bot.Habit, blur: Float = 0.06f, delay: Float = 0.18f) = (1L..21L).map { play(it, h, blur, delay).time }.sorted()[10]

    @Test fun carelessAndSafePlayDieEarly() { assertTrue(middle(Bot.Habit.NEVER) < 6f); assertTrue(middle(Bot.Habit.ALWAYS) < 12f); assertTrue(middle(Bot.Habit.SAFE) < 26f); assertTrue(middle(Bot.Habit.PANIC) < 26f) }
    @Test fun readingAheadWins() { val c = middle(Bot.Habit.CHOOSER); assertTrue("$c", c > 3.5f * middle(Bot.Habit.SAFE) && c > 3.5f * middle(Bot.Habit.PANIC)) }
    @Test fun sameSeedSameRun() { val a = play(5, Bot.Habit.CHOOSER); val b = play(5, Bot.Habit.CHOOSER); assertEquals(a.score, b.score); assertEquals(a.z, b.z, 0f) }
    @Test fun rewindingUndoesExactly() { for (k in Kind.values().filter { !it.defiant && !it.prize }) { val h = Street(4).build(3, 0f, 60f, k).first(); val was = listOf(h.gap(0f), h.gap(0.7f)); h.t = 2.5f; h.t = 0.7f; assertEquals(was[1], h.gap(h.t), 0f); h.t = 0f; assertEquals(was[0], h.gap(h.t), 0f) } }
    /** The street is laid out round a flight that gets through: at the planned moment there is air, and never so much that it is boring. */
    @Test fun everyStreetHasAWay() { for (seed in 1L..120L) for (d in listOf(0, 1, 2, 3, 4, 6, 8, 12, 20)) for (h in Street(seed).build(d, 0f, Tuning.speed(d.toFloat())).filter { !it.kind.prize }) { val g = h.gap(h.plan); assertTrue("seed $seed district $d ${h.kind} air $g", g > 0.35f && (h.last || g < 5.5f)) } }
    @Test fun nothingKillsBeforeItGoesOff() { for (seed in 1L..60L) for (h in Street(seed).build(4, 0f, 60f)) if (h.kind != Kind.BRIDGE && h.kind != Kind.FAN && h.kind != Kind.VOID && !h.kind.prize) assertTrue("${h.kind}", h.gap(0f) > 2f) }
    @Test fun explosionsComeInOrderAndLeaveRoom() { for (seed in 1L..120L) for (d in listOf(0, 1, 2, 3, 5, 8, 14, 24)) { val l = Street(seed).build(d, 0f, Tuning.speed(d.toFloat())).filter { !it.kind.prize }; for ((a, b) in l.zipWithNext()) if (a.kind != Kind.VOID && b.kind != Kind.VOID) assertTrue("seed $seed district $d ${a.kind} ${b.kind} ${b.z - a.z}", b.z - b.half - a.z - a.half > 3f); assertTrue(l.last().last && l.count { it.last } == 1) } }
    @Test fun fuelRunsOutAndSaysSo() { val s = Sim(3); s.press(true); var dry = false; while (!s.dead) { s.step(); if (s.events.any { it.type == Ev.DRY }) dry = true; s.events.clear() }; assertTrue(dry) }
    @Test fun aCoreFillsTheTankAndOpensTheNextDistrict() { var seen = 0; for (seed in 1L..12L) { val s = Sim(seed); val b = Bot(seed, Bot.Habit.CHOOSER, 0f, 0f); while (!s.dead && s.time < 80f) { s.press(b.finger(s)); s.step(); if (s.events.any { it.type == Ev.BOOM }) { seen++; assertEquals(1f, s.fuel, 0.001f); assertTrue(s.district > 0) }; s.events.clear() } }; assertTrue("$seen", seen >= 10) }
    /** Whoever dies could still have been saved a moment before: no death comes out of nothing. */
    @Test fun deathsAreFair() { var fair = 0; var all = 0
        for (seed in 1L..40L) { val hist = ArrayList<Boolean>(); val s = Sim(seed); val b = Bot(seed, Bot.Habit.DARING, 0.10f, 0.25f); while (!s.dead && s.time < 120f) { val f = b.finger(s); hist += f; s.press(f); s.step(); s.events.clear() }; if (!s.dead || s.dry) continue; all++
            // fly it again up to 1.3 seconds before the end, then let a perfect eye take over
            val cut = hist.size - 156 - 60; val r = Sim(seed); if (cut < 1) { all--; continue }; for (i in 0 until cut) { r.press(hist[i]); r.step(); r.events.clear() }; val p = Bot(seed, Bot.Habit.CHOOSER, 0f, 0f); var n = 0; while (!r.dead && n++ < 420) { r.press(p.finger(r)); r.step(); r.events.clear() }; if (!r.dead) fair++ }
        assertTrue("$fair of $all", all > 10 && fair >= all * 0.88f) }
    /** What doesn't obey you: holding closes it, letting go opens it, and at rest it is open. */
    @Test fun crystalsAndTheVoidGoAgainstYou() { for (k in listOf(Kind.TEETH, Kind.VOID)) { val h = Street(9).build(3, 0f, 60f, k).first { it.kind == k }; var t = 0.3f; val was = h.gap(t); repeat(30) { t = h.tick(t, -Tuning.BACK, Tuning.DT) }; assertTrue(h.gap(t) < was); repeat(120) { t = h.tick(t, 1f, Tuning.DT) }; assertTrue(h.gap(t) > was - 0.3f); repeat(2000) { t = h.tick(t, -1f, 0.01f) }; assertTrue(h.gap(t) < 0f); repeat(4000) { t = h.tick(t, 1f, 0.01f) }; assertTrue(h.gap(t) > 5f) } }
    /** It never stops getting harder: the same hands last less and less, far past the eighth level. */
    @Test fun itNeverStopsClimbing() { val m = listOf(0f, 4f, 8f, 14f, 22f).map { l -> (1L..24L).map { seed -> val s = Sim(seed, l.toInt(), null, l, false); val b = Bot(seed, Bot.Habit.CHOOSER, 0.06f, 0.18f); while (!s.dead && s.time < 240f) { s.press(b.finger(s)); s.step(); s.events.clear() }; min(240f, s.time) }.average() }; for ((a, b) in m.zipWithNext()) assertTrue("$m", b < a)
        for (l in 0 until 40) { val a = l.toFloat(); val b = a + 1f; assertTrue(Tuning.speed(b) > Tuning.speed(a) && Tuning.gapA(b) < Tuning.gapA(a) && Tuning.air(b) < Tuning.air(a) && Tuning.refill(b) < Tuning.refill(a)) } }
    /** The overdrive: earned, short, smashes what is there, and never drops you in front of something you can't get past. */
    @Test fun theOverdriveIsEarnedAndEndsFairly() { var n = 0; var after = 0; for (seed in 1L..40L) { val s = Sim(seed); val b = Bot(seed, Bot.Habit.CHOOSER, 0f, 0f); var end = -1f; var chain = 0; while (!s.dead && s.time < 90f) { s.press(b.finger(s)); s.step(); for (e in s.events) { if (e.type == Ev.GRAZE || e.type == Ev.SNAP || e.type == Ev.SHARD) chain++; if (e.type == Ev.OVER) { n++; assertTrue(chain >= 4); chain = 0 }; if (e.type == Ev.CALM) end = s.time }; if (s.over > 0f) assertFalse(s.dead); s.events.clear() }; if (s.dead && end > 0f && s.time - end < 1.2f) after++ }; assertTrue("$n", n > 20); assertTrue("$after of $n", after <= n / 15) }
    @Test fun aSecondWindGivesYouAClearRoad() { var ok = 0; for (seed in 1L..30L) { val s = play(seed, Bot.Habit.SAFE); if (!s.dead) continue; val z = s.z; s.secondWind(); assertTrue(!s.dead && s.fuel >= 0.6f && s.z == z); val b = Bot(seed, Bot.Habit.CHOOSER, 0f, 0f); val t = s.time; while (!s.dead && s.time < t + 3f) { s.press(b.finger(s)); s.step(); s.events.clear() }; if (!s.dead) ok++ }; assertTrue("$ok", ok >= 27) }
    /** For a street that is the same for everybody: the seed decides it, however you play. */
    @Test fun oneSeedOneStreet() { fun marks(blur: Float): List<Float> { val s = Sim(77, 0, null, 1f, false); val b = Bot(3, Bot.Habit.CHOOSER, blur, 0f); val l = ArrayList<Float>(); while (s.district < 2 && s.time < 120f) { s.press(b.finger(s)); s.step(); if (s.events.any { it.type == Ev.NEXT }) l += s.hazards.filter { !it.done }.map { it.trig }; s.events.clear(); if (s.dead) return emptyList() }; return l }; val a = marks(0f); val b = marks(0.01f); assertTrue(a.isNotEmpty() && a == b) }
    @Test fun nothingIsEverLost() { for (seed in 1L..10L) { val s = play(seed, Bot.Habit.MASHER, limit = 60f); assertFalse(s.z.isNaN() || s.fuel.isNaN()); assertTrue(s.fuel in 0f..1f) } }
    /** Doing nothing never pays, and never costs anything either. */
    @Test fun onlyYourOwnDoingPays() { for (seed in 1L..40L) { val s = Sim(seed, 2, null, 2f, false); s.soft = true; var past = 0; while (s.time < 14f && !s.dead) { s.step(); for (e in s.events) { assertTrue("$seed ${e.type} ${e.h?.kind}", e.type != Ev.GRAZE && e.type != Ev.WIDE && e.type != Ev.SNAP && e.type != Ev.SHARD); if (e.type == Ev.PAST) past++ }; assertTrue(s.brush == null); s.events.clear() }; assertEquals(0, s.nerve); assertEquals(0f, s.drive, 0f) } }
    /** The snap: right on time it pays, later it doesn't, a blink too soon is forgiven, and really too soon kills. */
    private fun letGo(seed: Long, late: Float): Pair<Boolean, Boolean> { val s = Sim(seed, 0, Kind.TOWER, 0f, false); var safe = 0f; while (!s.dead && s.time < 12f) { val f = s.foe; if (f == null) s.press(false) else if (!s.back) { if (safe == 0f) s.press((f.z - f.half - s.z) / s.v < 0.8f) } else { if (late < 0f) { if (s.need <= -late) { s.press(false); safe = 1f } } else if (f.safeFor > late) { s.press(false); safe = 1f } }; s.step(); if (safe > 0f && s.events.any { it.type == Ev.GRAZE || it.type == Ev.WIDE || it.type == Ev.PAST }) break; s.events.clear() }; return (s.snaps > 0) to s.dead }
    @Test fun theSnapIsAMatterOfTime() { fun n(late: Float): List<Pair<Boolean, Boolean>> { return (1L..20L).map { letGo(it, late) } }
        val now = n(0.02f); assertTrue("$now", now.count { it.first && !it.second } >= 18); assertTrue(n(0.25f).none { it.first }); val soon = n(-0.03f); assertTrue("$soon", soon.count { it.first && !it.second } >= 15); val early = n(-0.26f); assertTrue("$early", early.count { it.second } >= 15) }
    /** A shard is never in your way by itself: getting one takes a hold, and there is always one that gets it. */
    @Test fun shardsAskForTime() { var n = 0; var got = 0; for (seed in 1L..60L) for (d in 1..5) for (h in Street(seed).build(d, 0f, Tuning.speed(d.toFloat())).filter { it.kind.prize }) { n++; assertTrue(h.gap(h.plan) > 2f); if (h.gap(h.at) < -2f && h.trig / Tuning.speed(d.toFloat()) > h.at) got++ }; assertTrue("$n", n > 200); assertEquals(n, got) }
}
