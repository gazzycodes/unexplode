package com.uruj.unexplode.desktop

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.uruj.unexplode.Topic
import com.uruj.unexplode.Unexplode
import com.uruj.unexplode.sim.*

/** Walks through every screen the way a finger does, presses every button, and saves a picture of each. args: outDir w h [part] */
object Tour {
    @JvmStatic fun main(a: Array<String>) {
        System.setProperty("user.home", a[0]); var bad = 0; val pf = DesktopPlatform(false); val part = a.getOrNull(3) ?: "all"
        Lwjgl3Application(object : Unexplode(pf) {
            var n = 0; var down = false
            fun run(s: Float, stop: () -> Boolean = { false }) { var t = 0f; renderer.step = 1 / 60f; while (t < s && !stop()) { drawing = false; frame(1 / 60f); t += 1 / 60f }; drawing = true; frame(1 / 60f) }
            fun shot(name: String) { frame(1 / 60f); val e = Gdx.gl.glGetError(); if (e != 0) { println("GL ERROR $e"); bad++ }; Shots.grab("${a[0]}/%02d_$name.png".format(n++)); println("$name mode=$mode dead=${sim.dead} fuel=%.2f".format(sim.fuel)) }
            fun touch(x: Float, y: Float) { Gdx.input.inputProcessor.touchDown(x.toInt(), Gdx.graphics.height - y.toInt(), 0, 0) }
            fun lift(x: Float, y: Float) { Gdx.input.inputProcessor.touchUp(x.toInt(), Gdx.graphics.height - y.toInt(), 0, 0) }
            fun finger(x: Float, y: Float) { touch(x, y); frame(1 / 60f); lift(x, y); frame(1 / 60f) }
            fun press(w: String) { repeat(2) { frame(1 / 60f) }; val b = button(w); if (b == null) { println("NO BUTTON $w"); bad++ } else finger(b.first, b.second) }
            fun want(m: Mode, what: String) { if (mode != m) { println("WRONG after $what: $mode, wanted $m, dead ${sim.dead} over ${sim.over} slow ${sim.lessonSlow} back ${sim.back} ride ${sim.ride} next ${sim.next()?.kind} t ${sim.time} score ${sim.score} since ${sim.next()?.let { it.z - sim.z }}"); bad++ } }
            fun must(ok: Boolean, what: String) { if (!ok) { println("WRONG: $what"); bad++ } }
            override fun render() {
                val w = Gdx.graphics.width / 2f; val h = Gdx.graphics.height.toFloat()
                if (part == "all" || part == "menus") {
                    run(1.6f); shot("title_apart"); run(2.6f); shot("title"); finger(w, h * 0.6f); want(Mode.TITLE, "tap beside the buttons"); finger(30f, h * 0.3f); want(Mode.TITLE, "tap at the edge"); touch(w, h * 0.6f); run(0.3f); must(sim.back, "a finger on the title pulls time back"); shot("title_held"); lift(w, h * 0.6f)
                    press("settings"); want(Mode.SETTINGS, "settings"); run(0.2f); shot("settings"); press("Music"); press("Music"); press("Vibration"); press("Vibration"); press("Show frame"); press("Show frame"); press("Copy"); shot("copied"); pf.elder = true; val before = save.best; pf.clip = "nothing"; press("Bring"); must(save.best == before, "another text changes nothing"); pf.clip = "Unexplode 0.1.4\nbest 9866, runs 25, farthest 4757 m, cores 3, nerve 8, lessons 0, skill 0"; press("Bring"); run(0.2f); shot("brought"); must(save.best >= 9866L, "the best score comes over"); save.best = before; pf.elder = false; press("DONE"); want(Mode.TITLE, "done")
                    press("Guide"); want(Mode.GUIDE, "guide"); run(0.8f); shot("guide_topics"); for (t in Topic.values()) { press(t.label); if (topic != t) { println("WRONG topic $topic, wanted $t"); bad++ }; run(when (t) { Topic.CORE, Topic.AVENUE, Topic.DISTRICT -> 5.2f; Topic.VOID -> 6.4f; Topic.OVER -> 4.3f; Topic.CHAIN, Topic.GRADES, Topic.SCREEN -> 7.0f; else -> 3.05f }); shot("guide_${t.name.lowercase()}"); press("Topics"); if (topic != null) { println("WRONG: no list"); bad++ } }
                    press("Hold"); for (k in 1 until Topic.values().size) press("next"); if (topic != Topic.values().last()) { println("WRONG last page $topic"); bad++ }; press("previous"); press("Done"); want(Mode.TITLE, "done with the guide"); press("Guide"); press("DONE"); want(Mode.TITLE, "done with the list")
                }
                if (part == "all" || part == "play") {
                    press("PLAY"); want(Mode.PLAY, "play"); run(6f) { sim.lessonSlow < 0.05f }; must(sim.lessonSlow < 0.05f, "the first tower waits for you"); shot("lesson_hold"); run(3f); must(!sim.dead, "waiting in the lesson is safe"); touch(w, h * 0.4f); run(4f) { sim.lessonSlow in 0.01f..0.12f && sim.back }; shot("lesson_letgo"); lift(w, h * 0.4f); run(1.2f); shot("after_lesson")
                    press("pause"); want(Mode.PAUSE, "pause"); run(0.3f); shot("paused"); val z = sim.z; run(2f); must(sim.z == z, "nothing moves while paused"); press("Settings"); press("DONE"); want(Mode.PAUSE, "back to pause"); press("Guide"); want(Mode.GUIDE, "guide from pause"); press("Hold"); press("next"); run(1f); press("Done"); want(Mode.PAUSE, "back to the run"); must(sim.z == z, "the run waited"); press("RESUME"); want(Mode.PLAY, "resume")
                    // the phone takes the graphics away, in play, while paused and in the menu
                    pause(); want(Mode.PAUSE, "screen locked"); pf.graphics = 0L; resume(); render2(); pf.graphics = 2L; render2(); render2(); must(rebuilt == 1, "graphics rebuilt"); pause(); pf.handOut(); resume(); render2(); must(rebuilt == 2, "new graphics with the old number"); pf.handOut(); render2(); must(rebuilt == 3, "new graphics without a pause"); render2(); must(rebuilt == 3, "rebuilt once only"); shot("after_lock"); press("RESUME"); save.known = 2047; save.told = 511; save.snaps = 9; useBot(Bot(3, Bot.Habit.CHOOSER, 0.03f, 0.05f)); run(3f) { sim.dead }; shot("play"); run(45f) { sim.dead || sim.ride > 0f }; run(0.2f); shot("boom"); run(1.2f) { sim.dead }; shot("ride"); run(12f) { sim.dead }; shot("play_two"); useBot(null); run(30f) { sim.dead }; run(0.25f); shot("dying"); run(3f) { mode == Mode.RESULT }; want(Mode.RESULT, "death"); run(0.9f); shot("result"); finger(w, h * 0.55f); want(Mode.RESULT, "tap beside the buttons"); run(3f); shot("result_later"); pause(); pf.graphics = 3L; resume(); render2(); press("AGAIN"); want(Mode.PLAY, "again"); run(30f) { mode == Mode.RESULT }; run(0.5f); press("Menu"); want(Mode.TITLE, "menu"); pause(); pf.graphics = 4L; resume(); render2(); run(0.6f); shot("title_best")
                }
                // practice, from the guide, from the end of a run and out of a run that waits
                if (part == "all" || part == "practice") {
                    save.known = 2047; save.told = 511; save.snaps = 9; save.best = 4321L; menu(); fun fall() { // walls and crystals only catch somebody who holds, everything else somebody who doesn't
                        val holds = practice == Kind.BRIDGE || practice == Kind.TEETH; if (holds) touch(w, h * 0.5f); run(400f) { sim.dead }; if (holds) lift(w, h * 0.5f); run(6f) { mode == Mode.RESULT }; run(1.2f) }
                    for (k in Kind.values()) { press("Guide"); press(Topic.of(k).label); run(0.6f); if (k == Kind.CORE) shot("page_core"); press("PRACTISE"); if (mode != Mode.PLAY || practice != k) { println("WRONG practice $practice, wanted $k"); bad++ }; run(1.5f); if (k == Kind.TOWER) shot("practice"); fall(); want(Mode.RESULT, "practice $k"); shot("over_${k.name.lowercase()}"); press("AGAIN"); if (practice != k) { println("WRONG again $practice"); bad++ }; press("pause"); press("Main"); want(Mode.TITLE, "practice left"); if (practice != null) { println("WRONG still practising"); bad++ } }
                    if (save.best != 4321L) { println("WRONG best ${save.best}"); bad++ }
                    begin(5L); run(1.5f); val mine = sim; press("pause"); press("Guide"); press("Core"); press("PRACTISE"); fall(); shot("over_with_run"); press("AGAIN"); run(0.5f); press("pause"); press("Guide"); press("Wall"); press("PRACTISE"); fall(); press("Menu"); want(Mode.PAUSE, "back to the run"); if (sim !== mine || practice != null) { println("WRONG run lost"); bad++ }; press("RESUME"); want(Mode.PLAY, "run again"); fall(); shot("result"); press("Practise"); if (practice == null) { println("WRONG no practice"); bad++ }; fall(); press("Guide"); want(Mode.GUIDE, "guide after practice"); press("Done"); want(Mode.TITLE, "title")
                    // three meetings with the core by somebody who does what the big word says
                    for (n in 1..3) { practise(Kind.CORE); var down = false; var t = 0f; while (!sim.dead && sim.district == 0 && t < 30f) { t += 1 / 60f; if (press == 1 && !down) { touch(w, h * 0.5f); down = true } else if (press == 2 && down) { lift(w, h * 0.5f); down = false }; run(0f); if ((t * 60).toInt() % 24 == 0 && t > 1.8f) shot("core_$n") }; if (down) lift(w, h * 0.5f); println("meeting $n: beaten ${sim.district} after %.1f s, help ${save.won(Kind.CORE)}".format(t)) }
                }
                // the lessons of the snap and of the shard, by somebody who does what the big word says a third of a second later
                if (part == "all" || part == "new") for (q in listOf(Kind.TOWER, Kind.SHARD)) { save.known = if (q == Kind.SHARD) 1023 else 2047; save.told = 511; save.snaps = if (q == Kind.TOWER) 0 else 9; practise(q); val b = Bot(4L, Bot.Habit.CHOOSER, 0f, 0f); var down = false; var t = 0f; var asked = 0; var wait = 0f; var n = 0; fun got() = if (q == Kind.TOWER) save.snaps else sim.shards
                    while (!sim.dead && t < 40f && got() < 3) { t += 1 / 60f; if (press != asked) { asked = press; wait = 0f }; wait += 1 / 60f; val f = if (press > 0) (if (wait > 0.33f) press == 1 else down) else if (sim.lessonSlow < 0.9f) down else b.finger(sim); if (f != down) { if (f) touch(w, h * 0.5f) else lift(w, h * 0.5f); down = f }; val had = got(); run(0f); if (press > 0 && wait in 0.30f..0.32f || got() > had) { if (n++ < 14) shot("new_${q}_$press") } }
                    if (down) lift(w, h * 0.5f); println("lesson $q: got ${got()} in %.0f s, dead ${sim.dead} ${sim.killer?.kind}, lost ${sim.fault}".format(t)); must(got() >= 3, "$q can be learnt") }
                // pictures of whole runs as they look on the phone. args: outDir w h film [seed level from step count]
                if (part == "film") { save.known = 2047; save.told = 511; save.snaps = 9; val seed = a.getOrNull(4)?.toLong() ?: 3L; begin(seed, a.getOrNull(5)?.toFloat() ?: 0f); val b = Bot(seed, Bot.Habit.CHOOSER, 0.02f, 0.05f); useBot(b); run(a.getOrNull(6)?.toFloat() ?: 5f); repeat(a.getOrNull(8)?.toInt() ?: 8) { shot("film"); run(a.getOrNull(7)?.toFloat() ?: 1f) } }
                // does any word ever stand on another, or under the camera? Whole runs, looked at five times a second, with a hole in the screen, with lessons and without, and with long numbers
                if (part == "all" || part == "words") {
                    val W = Gdx.graphics.width; val H = Gdx.graphics.height; val r = 52f * W / 1080f; val hole = com.uruj.unexplode.ui.Ui.Box("camera", W / 2f - r, H - 2 * r, 2 * r, 2 * r, false); val seen = java.util.TreeMap<String, Int>(); ui.audit = true; ui.resize(W, H, (2 * r).toInt(), 0); drawing = false
                    fun look() { frame(1 / 60f); for (c in ui.clashes(hole)) seen.merge(mode.name + ": " + c.replace(Regex("[0-9,]+"), "9"), 1, Int::plus) }
                    val half = a.getOrNull(4)          // "0", "1" or "2": a third of it, so that three can run at once
                    for ((k, l) in listOf(0f, 0f, 1f, 2f, 3f, 5f, 9f).withIndex()) { if (half != null && half != "${k % 2}") continue;  save.known = if (k % 2 == 0) 2047 else 0; save.told = if (k % 2 == 0) 511 else 192; save.snaps = if (k % 2 == 0) 9 else 0; more = if (k == 2 || k == 4) 98765000L else if (k == 5) 1234000L else 0L; begin(900L + k, l); var t = 0f; val b = Bot(k.toLong(), Bot.Habit.CHOOSER, 0.02f, 0.05f)
                        while (t < 75f && !sim.dead) { drawing = false; for (i in 0 until 14) { if (i > 0 && springing) break; t += 1 / 60f; val want = if (press == 1) true else if (press == 2) false else b.finger(sim); if (want && !down) { touch(w, h * 0.5f); down = true } else if (!want && down) { lift(w, h * 0.5f); down = false }; frame(1 / 60f) }; drawing = false; look() }
                        if (down) { lift(w, h * 0.5f); down = false }; run(2f); look(); if (k == 3) shot("words_result"); if (mode == Mode.PLAY && !sim.dead) { press("pause"); look() } }
                    if (half == null || half == "2") {menu(); look(); press("settings"); look(); press("DONE"); press("Guide"); look(); press("Hold"); for (t in Topic.values()) { for (i in 0 until 90) { drawing = false; for (n in 0 until 5) frame(1 / 60f); drawing = false; look() }; if (t != Topic.values().last()) press("next") }; press("Done") }; more = 0L; ui.audit = false
                    seen.forEach { (k, v) -> println("CLASH $v x $k"); bad++ }; drawing = true; println("words looked at"); ui.resize(W, H, 0, 0)
                }
                // twelve people who have never seen it: they do what the lesson says and nothing else, then what they think is right
                if (part == "all" || part == "lesson") for (k in 1..12) { save.known = 0; save.told = 128; save.snaps = 0; begin(100L + k); val b = Bot(k.toLong(), Bot.Habit.CHOOSER, 0.10f, 0.25f); var t = 0f; var waited = 0f; var held = false; drawing = false; var first = -1f; var inLesson = 0
                    while (!sim.dead && t < 120f) { t += 1 / 60f; if (press == 1) { waited += 1 / 60f; if (waited > 0.35f) held = true } else if (press == 2) { waited += 1 / 60f; if (waited > 0.25f) held = false } else { waited = 0f; if (sim.lessonSlow > 0.99f) held = b.finger(sim) }
                        if (held && !down) { touch(w, h * 0.5f); down = true } else if (!held && down) { lift(w, h * 0.5f); down = false }; val was = save.known; frame(1 / 60f); if (save.known != was) inLesson++; if (sim.lessonSlow < 0.99f) first = t }
                    if (down) { lift(w, h * 0.5f); down = false }; println("new player $k: %.0f s, %d lessons, last lesson at %.0f s, ended by %s, fault %d, fuel %.2f, snaps %d, cores %d".format(t, inLesson, first, sim.killer?.kind, sim.fault, sim.fuel, sim.snaps, sim.district)) }
                if (bad == 0 || part != "film") println(if (bad == 0) "TOUR CLEAN" else "TOUR: $bad WRONG"); Gdx.app.exit()
            }
            fun render2() { super.render() }
        }, Shots.config(a[1].toInt(), a[2].toInt()))
    }
}
