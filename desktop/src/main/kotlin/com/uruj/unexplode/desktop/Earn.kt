package com.uruj.unexplode.desktop

import com.uruj.unexplode.sim.*

/** What passes you, what of it you did something about, and what it paid. args: runs level */
object Earn {
    @JvmStatic fun main(a: Array<String>) {
        val n = a.getOrElse(0) { "30" }.toLong(); val l = a.getOrElse(1) { "0" }.toFloat()
        for ((name, h, q) in listOf(Triple("new hand", Bot.Habit.CHOOSER, 0.13f to 0.30f), Triple("chooser", Bot.Habit.CHOOSER, 0.06f to 0.18f), Triple("daring", Bot.Habit.DARING, 0.06f to 0.18f), Triple("safe", Bot.Habit.SAFE, 0.06f to 0.18f))) {
            val c = java.util.TreeMap<String, Int>(); var time = 0f; var slow = 0f; var held = 0f
            for (seed in 1L..n) { val s = Sim(seed, l.toInt(), null, l, false); val b = Bot(seed, h, q.first, q.second); val red = HashSet<Hazard>()
                while (!s.dead && s.time < 120f) { s.press(b.finger(s)); s.step(); time += Tuning.DT; if (s.slow < 0.9f) slow += Tuning.DT; if (s.back) held += Tuning.DT
                    for (x in s.hazards) if (x.live && !x.done && x !in red && s.foresee(x, 9f, 9f) < 0f) red += x
                    for (e in s.events) if (e.type == Ev.SNAP || e.type == Ev.SHARD || e.type == Ev.PAST) c.merge(e.type.name, 1, Int::plus) else if (e.type == Ev.GRAZE || e.type == Ev.WIDE) c.merge((if (e.h!! in red) "red " else "never red ") + (if (e.h!!.held > 0.05f) "touched " else "untouched ") + (if (e.type == Ev.WIDE) "wide" else listOf("INSANE", "CLOSE", "NEAR")[e.h!!.grade]), 1, Int::plus); s.events.clear() } }
            val all = c.values.sum(); println("%-9s slow %.0f%% held %.0f%% of time; %s".format(name, 100 * slow / time, 100 * held / time, c.entries.joinToString("  ") { "${it.key} ${it.value * 100 / all}%" }))
        }
    }
}
