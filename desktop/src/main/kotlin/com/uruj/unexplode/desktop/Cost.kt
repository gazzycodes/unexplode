package com.uruj.unexplode.desktop

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.uruj.unexplode.Unexplode
import com.uruj.unexplode.sim.*

/** What a frame costs to draw and to work out here, so two builds can be compared. args: outDir w h scale */
object Cost {
    @JvmStatic fun main(a: Array<String>) {
        System.setProperty("user.home", a[0])
        Lwjgl3Application(object : Unexplode(DesktopPlatform(false)) {
            override fun render() {
                val pass = LinkedHashMap<String, Double>(); var at = 0L; val ms = ArrayList<Double>(); val think = ArrayList<Double>(); var blocks = 0
                renderer.resize(a[1].toInt(), a[2].toInt(), a[3].toFloat()); renderer.step = 1 / 60f; save.known = 2047; save.told = 511; save.snaps = 9; for (k in Kind.values()) repeat(3) { save.tally(k, true) }
                val end = a.getOrNull(4)?.let { Kind.valueOf(it) }          // only the approach to this end, from close by
                for (seed in 1L..3L) {
                    if (end != null) { practise(end) } else begin(seed * 77); useBot(Bot(seed, Bot.Habit.CHOOSER, 0.02f, 0.05f)); var n = 0
                    renderer.mark = { k -> Gdx.gl.glFinish(); val t = System.nanoTime(); pass.merge(k, (t - at) / 1e6, Double::plus); at = t }
                    while (n++ < 60 * (if (end != null) 20 else 30) && !sim.dead) { drawing = if (end != null) n % 30 == 0 && sim.hazards.any { it.kind == end && it.live && it.z - sim.z in 0f..60f } else n % 60 == 0; if (!drawing) { val t = System.nanoTime(); frame(1 / 60f); think += (System.nanoTime() - t) / 1e6; continue }; Gdx.gl.glFinish(); val t = System.nanoTime(); at = t; frame(1 / 60f); Gdx.gl.glFinish(); ms += (System.nanoTime() - t) / 1e6; blocks = maxOf(blocks, renderer.drawn) }
                }
                ms.sort(); think.sort(); println("${ms.size} frames, middle %.1f ms, slowest tenth from %.1f ms; rules and screens: middle %.2f ms, 99 of 100 under %.2f ms; most blocks $blocks".format(ms[ms.size / 2], ms[ms.size * 9 / 10], think[think.size / 2], think[think.size * 99 / 100]))
                println("   " + pass.entries.joinToString("  ") { "${it.key} %.1f".format(it.value / ms.size) }); Gdx.app.exit()
            }
        }, Shots.config(a[1].toInt(), a[2].toInt()))
    }
}
