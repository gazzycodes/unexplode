package com.uruj.unexplode.desktop

import com.uruj.unexplode.sim.*

/** How long each kind of player lasts. args: runs, or "trace seed habit" */
object Balance {
    fun play(seed: Long, h: Bot.Habit, blur: Float, delay: Float, limit: Float = 420f): Sim { val s = Sim(seed); val b = Bot(seed, h, blur, delay); while (!s.dead && s.time < limit) { s.press(b.finger(s)); s.step(); s.events.clear() }; return s }
    @JvmStatic fun main(a: Array<String>) {
        if (a.getOrNull(0) == "trace") { val s = Sim(a[1].toLong()); val b = Bot(a[1].toLong(), Bot.Habit.valueOf(a[2]), a.getOrNull(3)?.toFloat() ?: 0f, a.getOrNull(4)?.toFloat() ?: 0.0f); while (!s.dead && s.time < 60f) { s.press(b.finger(s)); s.step(); for (e in s.events) println("%6.2f %-6s %-7s t %.2f plan %.2f at %.2f gap %.1f forced %b fuel %.2f nerve %d".format(s.time, e.type, e.h?.kind ?: "", e.h?.t ?: 0f, e.h?.plan ?: 0f, e.h?.at ?: 0f, e.h?.minGap ?: 0f, e.h?.forced ?: false, s.fuel, s.nerve)); s.events.clear() }; return }
        val n = a.getOrNull(0)?.toInt() ?: 60
        val set = Bot.Habit.values().map { Triple(it.name.lowercase(), it, 0.06f to 0.18f) } + listOf(Triple("chooser, new hand", Bot.Habit.CHOOSER, 0.13f to 0.30f), Triple("chooser, good", Bot.Habit.CHOOSER, 0.03f to 0.12f), Triple("robot", Bot.Habit.CHOOSER, 0f to 0f))
        for ((name, h, q) in set) {
            val runs = (1L..n).toList().parallelStream().map { play(it, h, q.first, q.second) }.toList(); val t = runs.map { it.time }.sorted(); val sc = runs.map { it.score }.sorted(); val by = runs.groupingBy { it.killer?.kind }.eachCount()
            println("%-18s median %6.1f s  tenth %5.1f  ninetieth %6.1f  score %7d  districts %.1f  graze %d/%d/%d  dry %d  %s".format(name, t[n / 2], t[n / 10], t[n * 9 / 10], sc[n / 2], runs.map { it.district }.average(), runs.sumOf { it.tiers[0] } / n, runs.sumOf { it.tiers[1] } / n, runs.sumOf { it.tiers[2] } / n, runs.count { it.dry }, by))
        }
        // are the streets themselves fair?
        val all = (1L..200L).flatMap { sd -> (0..6).flatMap { d -> Street(sd).build(d, 0f, 60f) } }; println("made " + all.groupingBy { it.kind }.eachCount() + " forced " + all.count { it.forced } + " of " + all.size)
    }
}
