package com.uruj.unexplode.desktop

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.uruj.unexplode.Topic
import com.uruj.unexplode.Unexplode
import com.uruj.unexplode.sim.Bot
import kotlin.math.abs

/**
 * Watches every screen in motion, picture by picture, and says what no still picture can: a word that comes and goes too fast to read, two words taking turns, a word that jumps,
 * a finger of the show that changes its mind, letters of the name that touch. args: secs [w h]
 */
object Flick {
    private const val SHORT = 0.40f
    /** Each of these is said anew every time something happens. */
    private val EVENTS = setOf("+9", "NEAR", "CLOSE", "INSANE", "9 m too far", "SNAP", "SHARD") + Topic.values().map { it.label.uppercase() + " +9" }
    @JvmStatic fun main(a: Array<String>) {
        System.setProperty("user.home", "/tmp/flick"); java.io.File("/tmp/flick").mkdirs(); val W = a.getOrNull(1)?.toInt() ?: 540; val H = a.getOrNull(2)?.toInt() ?: 1200
        Lwjgl3Application(object : Unexplode(DesktopPlatform(false)) {
            var bad = 0; val w get() = Gdx.graphics.width / 2f; val h get() = Gdx.graphics.height.toFloat()
            /** Ordinary numbers change all the time; what matters is the word around them. */
            fun plain(t: String) = t.replace(Regex("[0-9][0-9,]*"), "9")
            fun watch(name: String, secs: Float, each: (Float) -> Unit = {}, done: () -> Boolean = { false }) {
                val seen = HashMap<String, Float>(); val at = HashMap<String, Pair<Float, Float>>(); val gone = HashMap<String, Float>(); val said = java.util.TreeMap<String, Int>(); var t = 0f; var s = sim; var on = sim.back; var since = 0f; var first = true; val held = ArrayList<Float>(); val free = ArrayList<Float>(); val m = mode; var whole = 0; var n = 0
                fun say(x: String) { said.merge(x, 1, Int::plus) }
                while (t < secs && !done() && mode == m) {
                    each(t); frame(1 / 60f); t += 1 / 60f; n++; since += 1 / 60f
                    if (sim !== s) { s = sim; first = true; on = sim.back; since = 0f }
                    if (sim.back != on) { if (System.getenv("SAY") == name) println("%.2f %s live %s shows %s z %.0f".format(t, sim.back, sim.hazards.filter { it.live && !it.done }.map { it.kind }, sim.shows, sim.z)); if (!first) (if (on) held else free) += since; first = false; on = sim.back; since = 0f }
                    val now = ui.boxes.filter { it.word }; val names = now.map { plain(it.name) }.toSet()
                    for (b in now) { val k = plain(b.name); if (k.length < 2) continue; if (k !in seen) { val g = gone[k]; if (g != null && t - g < SHORT && k !in EVENTS) say("'$k' blinks: gone for %.2f s".format(t - g)); seen[k] = t }
                        val c = b.x + b.w / 2 to b.y + b.h / 2; val p = at[k]; if (p != null && k !in EVENTS && now.count { plain(it.name) == k } == 1 && (abs(p.first - c.first) > W * 0.05f && Regex("9|x9").matches(k).not() || abs(p.second - c.second) > H * 0.02f)) say("'$k' jumps"); at[k] = c }
                    for (k in seen.keys.filter { it !in names }) { val d = t - seen.remove(k)!!; at.remove(k); gone[k] = t; if (d < SHORT && t - d > 0.05f && !sim.dead && sim.over <= 0f) say("'$k' stays for only %.2f s".format(d)) }
                    val letters = now.filter { it.name.length == 1 && it.h > H * 0.03f }; if (name.startsWith("title")) { for (i in letters.indices) { val q = letters[i]; if (q.x < 0 || q.x + q.w > W || q.y + q.h > H) say("'${q.name}' leaves the screen"); for (j in 0 until i) if (q.hits(letters[j], 0.5f)) say("'${q.name}' covers '${letters[j].name}'") }; if (letters.size == 9 && letters.take(2).map { it.y }.distinct().size == 1 && letters.drop(2).map { it.y }.distinct().size == 1) whole++ }
                }
                if (demo(name)) for (x in held + free) if (x < 0.45f) say("the finger of the show changes its mind after %.1f s".format(x))
                bad += said.size; println("%-14s %4.1f s%s%s %s".format(name, t, if (held.isEmpty()) "" else "  holds %d, shortest %.2f".format(held.size, held.min()), if (name.startsWith("title")) "  name whole %d%%".format(100 * whole / n) else "", if (said.isEmpty()) "ok" else "")); said.forEach { (k, v) -> println("    WRONG $v x $k") }
            }
            fun demo(n: String) = n == "title" || n.startsWith("guide ") || n == "settings"
            fun tap(x: Float, y: Float) { val p = Gdx.input.inputProcessor; p.touchDown(x.toInt(), (h - y).toInt(), 0, 0); frame(1 / 60f); p.touchUp(x.toInt(), (h - y).toInt(), 0, 0); frame(1 / 60f) }
            fun press(k: String) { repeat(2) { frame(1 / 60f) }; val b = button(k); if (b == null) { println("NO BUTTON $k"); bad++ } else tap(b.first, b.second) }
            fun hold(on: Boolean) { val p = Gdx.input.inputProcessor; if (on) p.touchDown(w.toInt(), (h * 0.45f).toInt(), 0, 0) else p.touchUp(w.toInt(), (h * 0.45f).toInt(), 0, 0) }
            override fun render() {
                drawing = false; ui.audit = true; val secs = a[0].toFloat(); save.known = 2047; save.told = 511; save.snaps = 9; save.best = 1667
                menu(); watch("title", secs * 1.5f); var down = false; menu(); watch("title, tapped", secs, each = { t -> val want = (t * 1.7f).toInt() % 3 == 1; if (want != down) { down = want; hold(want) } }); if (down) hold(false)
                press("settings"); watch("settings", 6f); press("DONE"); press("Guide"); watch("guide", 8f)
                for (t in Topic.values()) { press(t.label); watch("guide ${t.label}", secs); press("Topics") }
                press("Tower"); down = false; watch("guide, tried", secs * 2, each = { t -> val want = (t / 1.1f).toInt() % 2 == 1; if (want != down) { down = want; hold(want) } }); if (down) hold(false); press("Done")
                // twelve first runs, with somebody who does what the lesson says; then what comes after them
                for (k in 1..12) { save.known = 0; save.told = 192; save.snaps = 0; begin(300L + k); val b = Bot(k.toLong(), Bot.Habit.CHOOSER, 0.05f, 0.2f); var wait = 0f; var asked = 0; down = false; var held = false
                    watch("first run $k", 90f, each = { if (sim.lessonSlow < 0.99f) { val v = if (ui.boxes.any { it.name == "HOLD" }) 1 else if (ui.boxes.any { it.name == "LET GO" }) 2 else 0; if (v != asked) { asked = v; wait = 0f }; wait += 1 / 60f; if (v > 0 && wait > 0.3f) held = v == 1 } else { wait = 0f; held = b.finger(sim) }; if (held != down) { down = held; hold(held) } }); if (down) hold(false)
                    if (k == 1) watch("result", 12f) }
                begin(77L); watch("run", 1.5f); press("pause"); watch("paused", 4f); press("RESUME"); watch("run again", 0.6f)
                println(if (bad == 0) "MOTION CLEAN" else "MOTION: $bad WRONG"); Gdx.app.exit()
            }
        }, Shots.config(W, H))
    }
}
