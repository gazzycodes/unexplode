package com.uruj.unexplode.desktop

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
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
            fun want(m: Mode, what: String) { if (mode != m) { println("WRONG after $what: $mode, wanted $m"); bad++ } }
            fun must(ok: Boolean, what: String) { if (!ok) { println("WRONG: $what"); bad++ } }
            override fun render() {
                val w = Gdx.graphics.width / 2f; val h = Gdx.graphics.height.toFloat()
                if (part == "all" || part == "menus") {
                    run(1.6f); shot("title_apart"); run(2.6f); shot("title"); finger(w, h * 0.6f); want(Mode.TITLE, "tap beside the buttons"); finger(30f, h * 0.3f); want(Mode.TITLE, "tap at the edge"); touch(w, h * 0.6f); run(0.3f); must(sim.back, "a finger on the title pulls time back"); shot("title_held"); lift(w, h * 0.6f)
                    press("settings"); want(Mode.SETTINGS, "settings"); run(0.2f); shot("settings"); press("Music"); press("Music"); press("Vibration"); press("Vibration"); press("Show frame"); press("Show frame"); press("Copy"); shot("copied"); press("DONE"); want(Mode.TITLE, "done")
                    press("Guide"); want(Mode.GUIDE, "guide"); for (k in 0..5) { run(if (k == 5) 5.2f else 3.3f); shot("guide_$k"); if (k < 5) press("next") }; press("previous"); press("Done"); want(Mode.TITLE, "done with the guide")
                }
                if (part == "all" || part == "play") {
                    press("PLAY"); want(Mode.PLAY, "play"); run(6f) { sim.lessonSlow < 0.05f }; must(sim.lessonSlow < 0.05f, "the first tower waits for you"); shot("lesson_hold"); run(3f); must(!sim.dead, "waiting in the lesson is safe"); touch(w, h * 0.4f); run(4f) { sim.lessonSlow in 0.01f..0.12f && sim.back }; shot("lesson_letgo"); lift(w, h * 0.4f); run(1.2f); shot("after_lesson")
                    press("pause"); want(Mode.PAUSE, "pause"); run(0.3f); shot("paused"); val z = sim.z; run(2f); must(sim.z == z, "nothing moves while paused"); press("Settings"); press("DONE"); want(Mode.PAUSE, "back to pause"); press("Guide"); want(Mode.GUIDE, "guide from pause"); press("next"); run(1f); press("Done"); want(Mode.PAUSE, "back to the run"); must(sim.z == z, "the run waited"); press("RESUME"); want(Mode.PLAY, "resume")
                    // the phone takes the graphics away, in play, while paused and in the menu
                    pause(); want(Mode.PAUSE, "screen locked"); pf.graphics = 0L; resume(); render2(); pf.graphics = 2L; render2(); render2(); must(rebuilt == 1, "graphics rebuilt"); pause(); pf.handOut(); resume(); render2(); must(rebuilt == 2, "new graphics with the old number"); pf.handOut(); render2(); must(rebuilt == 3, "new graphics without a pause"); render2(); must(rebuilt == 3, "rebuilt once only"); shot("after_lock"); press("RESUME"); save.known = 63; save.told = 31; useBot(Bot(3, Bot.Habit.CHOOSER, 0.03f, 0.05f)); run(3f) { sim.dead }; shot("play"); run(45f) { sim.dead || sim.ride > 0f }; run(0.2f); shot("boom"); run(1.2f) { sim.dead }; shot("ride"); run(12f) { sim.dead }; shot("play_two"); useBot(null); run(30f) { sim.dead }; run(0.25f); shot("dying"); run(3f) { mode == Mode.RESULT }; want(Mode.RESULT, "death"); run(0.9f); shot("result"); finger(w, h * 0.55f); want(Mode.RESULT, "tap beside the buttons"); run(3f); shot("result_later"); pause(); pf.graphics = 3L; resume(); render2(); press("AGAIN"); want(Mode.PLAY, "again"); run(30f) { mode == Mode.RESULT }; run(0.5f); press("Menu"); want(Mode.TITLE, "menu"); pause(); pf.graphics = 4L; resume(); render2(); run(0.6f); shot("title_best")
                }
                // twelve people who have never seen it: they do what the lesson says and nothing else, then what they think is right
                if (part == "all" || part == "lesson") for (k in 1..12) { save.known = 0; save.told = 0; begin(100L + k); val b = Bot(k.toLong(), Bot.Habit.CHOOSER, 0.10f, 0.25f); var t = 0f; var waited = 0f; var held = false; drawing = false; var first = -1f; var inLesson = 0
                    while (!sim.dead && t < 120f) { t += 1 / 60f; if (press == 1) { waited += 1 / 60f; if (waited > 0.35f) held = true } else if (press == 2) { waited += 1 / 60f; if (waited > 0.25f) held = false } else { waited = 0f; if (sim.lessonSlow > 0.99f) held = b.finger(sim) }
                        if (held && !down) { touch(w, h * 0.5f); down = true } else if (!held && down) { lift(w, h * 0.5f); down = false }; val was = save.known; frame(1 / 60f); if (save.known != was) inLesson++; if (sim.lessonSlow < 0.99f) first = t }
                    if (down) { lift(w, h * 0.5f); down = false }; println("new player $k: %.0f s, %d lessons, last lesson at %.0f s, ended by %s, fuel %.2f, cores %d".format(t, inLesson, first, sim.killer?.kind, sim.fuel, sim.district)) }
                println(if (bad == 0) "TOUR CLEAN" else "TOUR: $bad WRONG"); Gdx.app.exit()
            }
            fun render2() { super.render() }
        }, Shots.config(a[1].toInt(), a[2].toInt()))
    }
}
