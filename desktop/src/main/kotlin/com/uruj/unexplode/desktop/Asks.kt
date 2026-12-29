package com.uruj.unexplode.desktop

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.uruj.unexplode.Unexplode
import com.uruj.unexplode.sim.*

/**
 * Does the game ever ask for something that can't work? Plays whole runs with somebody who does what the words say, somebody who never lifts the finger, somebody who taps and somebody who does nothing,
 * and looks at every picture: a big word must be possible, must help, and must not stand there for something that is already done. args: outDir runs [part of parts]
 */
object Asks {
    @JvmStatic fun main(a: Array<String>) {
        System.setProperty("user.home", a[0]); val runs = a[1].toInt(); val part = a.getOrNull(2)?.toInt() ?: 0; val parts = a.getOrNull(3)?.toInt() ?: 1
        Lwjgl3Application(object : Unexplode(DesktopPlatform(false)) {
            override fun render() {
                val bad = java.util.TreeMap<String, Pair<Int, String>>(); val seen = java.util.TreeMap<String, Int>(); drawing = false; ui.audit = true; val w = Gdx.graphics.width / 2f; val h = Gdx.graphics.height * 0.5f; val p = Gdx.input.inputProcessor
                fun wrong(what: String, at: String) { val o = bad[what]; bad[what] = ((o?.first ?: 0) + 1) to (o?.second ?: at) }
                for (n in 0 until runs) { if (n % parts != part) continue; val r = java.util.Random(n.toLong()); val who = n % 5
                    save.known = when (n % 4) { 0 -> 0; 1 -> 2047; 2 -> r.nextInt(2048) or 1; else -> 1 }; save.told = if (n % 3 == 0) 192 else 511; save.snaps = if (n % 2 == 0) 0 else 9; for (k in Kind.values()) if (save.lost(k) > 0) save.tally(k, true)
                    begin(5000L + n, (n % 7) * 0.7f); if (n % 6 == 5) sim.wind(0.95f); val b = Bot(n.toLong(), Bot.Habit.CHOOSER, 0.03f, 0.05f); var down = false; var t = 0f; var stuck = 0f; var asked = 0; var wait = 0f; var last = 0f; var still = 0f; var off = 0
                    while (!sim.dead && t < 70f) {
                        t += 1 / 60f; if (press != asked) { asked = press; wait = 0f }; wait += 1 / 60f
                        val want = when (who) { 0, 1 -> if (press > 0) (if (wait > 0.25f) press == 1 else down) else if (sim.lessonSlow < 0.9f && !sim.back) false else if (sim.lessonSlow < 0.9f) down else b.finger(sim); 2 -> t > 1f && (t % 6f) < 5.2f; 3 -> (t * 3f).toInt() % 2 == 0; else -> if (press > 0 && wait > 2f) press == 1 else b.finger(sim) }
                        if (want != down) { down = want; if (want) p.touchDown(w.toInt(), h.toInt(), 0, 0) else p.touchUp(w.toInt(), h.toInt(), 0, 0) }
                        frame(1 / 60f); if (sim.dead) break; val words = ui.boxes.filter { it.word }.map { it.name }; val hold = words.any { it == "HOLD" }; val keep = words.any { it == "KEEP HOLDING" }; val let = words.any { it == "LET GO" }; val x = sim.next(); val k = x?.kind; val at = "run $n at %.1f s: $k t %.2f fuel %.2f over %.1f back ${sim.back} finger $down slow %.2f".format(t, x?.t ?: 0f, sim.fuel, sim.over, sim.lessonSlow)
                        if (hold || keep || let) seen.merge("${if (hold) "HOLD" else if (keep) "KEEP HOLDING" else "LET GO"} $k", 1, Int::plus)
                        // the finger can do nothing now
                        if (sim.over > 0f && (hold || keep || let)) wrong("asks for a finger in overdrive: $k", at)
                        if (sim.over > 0f && sim.lessonSlow < 0.99f) wrong("a lesson slows the overdrive: $k", at)
                        if ((hold || press == 1) && sim.fuel <= 0f) wrong("asks to hold with no fuel: $k", at)
                        if (press == 1 && down && !sim.back && sim.over <= 0f) { stuck += 1 / 60f; if (stuck > 0.12f) wrong("holds, and nothing happens: $k", at) } else stuck = 0f
                        // it can, but it doesn't help
                        if (press == 1 && x != null && x.live && k != Kind.SHARD && !k!!.defiant && k != Kind.BRIDGE && sim.prize() == null) { var ok = false; var q = 0.05f; while (q < 3.2f && !ok) { if (sim.foresee(x, 0f, q) > 0f) ok = true; q += 0.05f }; if (!ok) wrong("holding can't save you any more: $k", at) }
                        if (press == 2 && sim.armed == null && x != null && x.live && k != Kind.BRIDGE && !k!!.defiant && sim.foresee(x, 9f, 9f) < -0.05f) wrong("letting go now would kill you: $k", at)
                        // it is already done
                        off = if (hold && sim.back || keep && !sim.back) off + 1 else 0; if (off > 48) wrong(if (hold) "HOLD while you hold" else "KEEP HOLDING while you don't", at)          // it follows the finger within 0.8 s
                        if (let && !sim.back && sim.lessonSlow < 0.5f) { last += 1 / 60f; if (last > 0.75f) wrong("LET GO stays long after you did: $k", at) } else last = 0f
                        // time stands still and nobody says why
                        if (sim.lessonSlow < 0.2f && !hold && !keep && !let) { still += 1 / 60f; if (still > 0.7f) wrong("time stands still without a word: $k", at) } else still = 0f
                    }
                    if (down) p.touchUp(w.toInt(), h.toInt(), 0, 0) }
                println("asked: $seen"); bad.forEach { (k, v) -> println("WRONG ${v.first} x $k   first in ${v.second}") }; println(if (bad.isEmpty()) "ASKS CLEAN" else "ASKS: ${bad.size} WRONG"); Gdx.app.exit()
            }
        }, Shots.config(540, 1200))
    }
}
