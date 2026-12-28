package com.uruj.unexplode.desktop

import com.uruj.unexplode.sim.*

/** How long each kind of player lasts. args: runs, or "trace seed habit" */
object Balance {
    fun play(seed: Long, h: Bot.Habit, blur: Float, delay: Float, limit: Float = 420f, d: Int = 0, l: Float = d.toFloat(), adapt: Boolean = true, greedy: Boolean = false): Sim { val s = Sim(seed, d, null, l, adapt); val b = Bot(seed, h, blur, delay, greedy); while (!s.dead && s.time < limit) { s.press(b.finger(s)); s.step(); s.events.clear() }; return s }
    @JvmStatic fun main(a: Array<String>) {
        if (a.getOrNull(0) == "trace") { val s = Sim(a[1].toLong()); val b = Bot(a[1].toLong(), Bot.Habit.valueOf(a[2]), a.getOrNull(3)?.toFloat() ?: 0f, a.getOrNull(4)?.toFloat() ?: 0.0f); while (!s.dead && s.time < 60f) { s.press(b.finger(s)); s.step(); for (e in s.events) println("%6.2f %-6s %-7s t %.2f plan %.2f at %.2f gap %.1f forced %b fuel %.2f nerve %d".format(s.time, e.type, e.h?.kind ?: "", e.h?.t ?: 0f, e.h?.plan ?: 0f, e.h?.at ?: 0f, e.h?.minGap ?: 0f, e.h?.forced ?: false, s.fuel, s.nerve)); s.events.clear() }; return }
        val n = a.getOrNull(0)?.toInt() ?: 60
        if (a.getOrNull(1) == "first") { for ((nm, q) in listOf("shaky" to (0.16f to 0.34f), "new hand" to (0.13f to 0.30f), "as in the tour" to (0.10f to 0.25f))) { val x = (1L..n).toList().parallelStream().map { play(it, Bot.Habit.CHOOSER, q.first, q.second, 300f) }.toList(); println("%-15s median %5.1f s, past the first end %d%%, killed by %s".format(nm, x.map { it.time }.sorted()[n / 2], 100 * x.count { it.district > 0 } / n, x.groupingBy { "${it.killer?.kind} ${it.fault}" }.eachCount().toList().sortedByDescending { it.second }.take(6))) }; return }
        if (a.getOrNull(1) == "climb") {          // does it ever stop getting harder? every level on its own, for three pairs of hands
            for ((name, q) in listOf("new hand" to (0.13f to 0.30f), "chooser" to (0.06f to 0.18f), "good" to (0.03f to 0.12f), "robot" to (0f to 0f))) println("%-9s".format(name) + listOf(0f, 1f, 2f, 3f, 4f, 6f, 8f, 10f, 12f, 15f, 20f, 26f).joinToString("") { l -> val t = (1L..n).toList().parallelStream().map { play(it, Bot.Habit.CHOOSER, q.first, q.second, 300f, l.toInt(), l, false).time }.toList().sorted(); "  L%.0f %.0f".format(l, t[n / 2]) }); return }
        val set = Bot.Habit.values().map { Triple(it.name.lowercase(), it, 0.06f to 0.18f) } + listOf(Triple("chooser, new hand", Bot.Habit.CHOOSER, 0.13f to 0.30f), Triple("chooser, good", Bot.Habit.CHOOSER, 0.03f to 0.12f), Triple("robot", Bot.Habit.CHOOSER, 0f to 0f), Triple("greedy", Bot.Habit.CHOOSER, 0.06f to 0.18f), Triple("greedy, good", Bot.Habit.CHOOSER, 0.03f to 0.12f))
        for ((name, h, q) in set) {
            val runs = (1L..n).toList().parallelStream().map { play(it, h, q.first, q.second, greedy = name.startsWith("greedy")) }.toList(); val t = runs.map { it.time }.sorted(); val sc = runs.map { it.score }.sorted(); val by = runs.groupingBy { it.killer?.kind }.eachCount()
            println("%-18s median %6.1f s  tenth %5.1f  ninetieth %6.1f  score %7d  districts %.1f  graze %d/%d/%d  dry %d  snap %.1f shard %.1f past %.1f  over %.1f x, %.0f%% of time, %.0f%% of score  level %.1f  %s".format(name, t[n / 2], t[n / 10], t[n * 9 / 10], sc[n / 2], runs.map { it.district }.average(), runs.sumOf { it.tiers[0] } / n, runs.sumOf { it.tiers[1] } / n, runs.sumOf { it.tiers[2] } / n, runs.count { it.dry }, runs.map { it.snaps }.average(), runs.map { it.shards }.average(), runs.map { it.pasts }.average(), runs.map { it.overs }.average(), runs.sumOf { it.overTime.toDouble() } * 100 / runs.sumOf { it.time.toDouble() }, runs.sumOf { it.overPay } * 100.0 / runs.sumOf { it.score }, runs.map { it.level }.average(), by))
        }
        // are the streets themselves fair?
        val all = (1L..200L).flatMap { sd -> (0..6).flatMap { d -> Street(sd).build(d, 0f, 60f) } }; println("made " + all.groupingBy { it.kind }.eachCount() + " forced " + all.count { it.forced } + " of " + all.size)
    }
}
