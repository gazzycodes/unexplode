package com.uruj.unexplode

import com.uruj.unexplode.sim.*
import org.junit.Assert.*
import org.junit.Test

/** Practice: one danger alone, from easy to hard. And the rule of the core, as the guide tells it. */
class PracticeTest {
    @Test fun everythingCanBePractised() { for (k in Kind.values()) { var beaten = 0; for (seed in 1L..6L) { val s = Sim(seed, 0, k, 0f, false); val b = Bot(seed, Bot.Habit.CHOOSER, 0f, 0f, k == Kind.SHARD); val seen = HashSet<Kind>()
        while (!s.dead && s.time < 40f) { for (h in s.hazards) if (h.live) seen += h.kind; s.press(b.finger(s)); s.step(); assertEquals("$k has overdrive", 0, s.overs); s.events.clear() }
        assertTrue("$k shows $seen", if (k == Kind.VOID || k == Kind.TEETH || k == Kind.BRIDGE || k == Kind.SHARD) seen - Kind.CORE == setOf(k, Kind.TOWER) else seen - Kind.CORE == setOf(k) - Kind.CORE); if (if (k.ends) s.district > 0 else if (k == Kind.SHARD) s.shards > 0 else s.pasts + s.grazes + s.wides > 5) beaten++; if (k.ends && s.district > 1) assertTrue(s.level >= 2f) }
        assertTrue("$k can hardly be beaten: $beaten of 6", beaten >= 4) } }
    /** Somebody who knows only this: hold while it is red, let go when it is gold. And who takes [slow] seconds to do it. */
    private fun rule(k: Kind, l: Float, fuel: Float, slow: Float, seed: Long): Boolean { val s = Sim(seed, 0, k, l, false); val line = ArrayDeque<Boolean>(); var set = false
        while (!s.dead && s.time < 20f) { val h = s.next()!!; if (h.live && !set) { set = true; s.fuelTo(fuel) }; val g = if (h.live) s.foresee(h, if (s.back) 0f else 9f, if (s.back) 0.02f else 9f) else 99f; line.addLast(g < 0.15f); val f = if (line.size > slow / Tuning.DT) line.removeFirst() else false; s.press(f); s.step(); if (s.events.any { it.type == Ev.CORE }) return true; s.events.clear() }; return false }
    @Test fun theRuleOfTheCoreIsTrue() { for (l in listOf(0f, 1f, 2f)) for (slow in listOf(0.1f, 0.3f, 0.5f)) { val n = (1L..12L).count { rule(Kind.CORE, l, 0.65f, slow, it) }; assertTrue("level $l, $slow s slow: $n of 12", n >= (if (l < 2f) 12 else 8)) } }
    @Test fun nobodyHoldingIsBlamedRight() { val s = Sim(3, 0, Kind.CORE, 0f, false); while (!s.dead) s.step(); assertEquals(0, s.fault)
        val q = Sim(3, 0, Kind.CORE, 0f, false); while (!q.dead) { val h = q.next()!!; q.press(h.live && h.z - q.z < q.v * 0.9f); q.step() }; assertEquals(1, q.fault)
        val p = Sim(3, 0, Kind.CORE, 0f, false); while (!p.dead) { val h = p.next()!!; p.press(h.live && h.z - p.z > p.v * 2.4f); p.step() }; assertEquals(2, p.fault) }
}
