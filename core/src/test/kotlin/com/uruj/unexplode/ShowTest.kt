package com.uruj.unexplode

import com.uruj.unexplode.sim.*
import org.junit.Assert.*
import org.junit.Test

/** The title and the guide fly by themselves. Whoever watches must be able to copy the finger, and it must never crash. */
class ShowTest {
    private fun watch(name: String, kinds: List<Kind>) { for (seed in 1L..12L) { val s = Sim(seed, 0, null, 0f, false, kinds); var on = false; var since = 0f; var first = true; var held = 0; val passed = HashSet<Kind>()
        while (s.time < 45f) { s.press(s.shows); s.step(); for (e in s.events) if (e.type == Ev.GRAZE || e.type == Ev.CORE || e.type == Ev.WIDE || e.type == Ev.PAST || e.type == Ev.SHARD) passed += e.h!!.kind; s.events.clear(); assertFalse("$name $seed crashed into ${s.killer?.kind} at ${s.time}", s.dead); since += Tuning.DT
            if (s.back != on) { if (!first) assertTrue("$name $seed ${if (on) "held" else "let go"} for only $since at ${s.time}", since > 0.45f); first = false; if (on) held++; on = s.back; since = 0f } }
        assertTrue("$name $seed held $held times", held >= 3); assertTrue("$name $seed shows ${passed}", passed.containsAll(kinds)); assertTrue("$name $seed ran dry", s.fuel > 0.1f) } }
    @Test fun everyDangerShowsItselfCalmly() { val bad = Kind.values().mapNotNull { k -> try { watch(k.name, listOf(k)); null } catch (e: AssertionError) { e.message } }; assertTrue(bad.joinToString("\n"), bad.isEmpty()) }
    @Test fun theTitleShowsItselfCalmly() = watch("title", Street.TITLE)
}
