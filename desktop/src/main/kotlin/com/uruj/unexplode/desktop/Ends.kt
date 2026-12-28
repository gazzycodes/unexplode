package com.uruj.unexplode.desktop

import com.uruj.unexplode.sim.*

/** When does holding beat the end of a district? Tries every moment to press and to let go. args: KIND */
object Ends {
    /** Flies to the end like a good player, then does exactly this: finger down [from] seconds after it goes off, up [to] seconds after. */
    fun run(k: Kind, seed: Long, l: Float, fuel: Float, from: Float, to: Float): String {
        val s = Sim(seed, 0, k, l, false); var on = -1f; val d0 = s.district
        while (!s.dead && s.time < 30f) { val h = s.next(); if (on < 0f && h != null && h.boss && h.live) { on = 0f; s.fuelTo(fuel) }
            if (on >= 0f) { s.press(on >= from && on < to); on += Tuning.DT * s.slow }; s.step(); for (e in s.events) if (e.type == Ev.CORE) return "ok"; s.events.clear() }
        return if (on < 0f) "early" else if (s.fuel <= 0.02f) "dry" else "hit"
    }
    @JvmStatic fun main(a: Array<String>) {
        val k = Kind.valueOf(a.getOrElse(0) { "CORE" }); val seeds = 1L..8L
        for (l in listOf(0f, 1f, 2f, 4f, 8f)) for (f in listOf(1f, 0.6f)) {
            fun line(name: String, r: (Float) -> Pair<Float, Float>) = println("  $name " + (0..22).joinToString("") { i -> val q = r(i * 0.15f); val x = seeds.toList().parallelStream().map { run(k, it, l, f, q.first, q.second) }.filter { it != "early" }.toList(); if (x.isEmpty()) "  -" else "%3d".format(x.count { it == "ok" } * 100 / x.size).let { if (it == "100") " ##" else it } })
            println("$k level $l fuel $f   (each step 0.15 s)"); line("press at, hold on   ") { it to 9f }; line("hold from 0 until   ") { 0f to it }; line("hold from 1.2 until ") { 1.2f to 1.2f + it }
        }
    }
}
