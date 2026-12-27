package com.uruj.unexplode.desktop

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.uruj.unexplode.gfx.*
import com.uruj.unexplode.sim.*

/** The app icon is a real frame of the game, once with time running on and once with it running back. args: outDir seed seconds... */
object Icon {
    @JvmStatic fun main(a: Array<String>) {
        Lwjgl3Application(object : ApplicationAdapter() {
            override fun create() {
                for ((n, at) in a.drop(2).map { it.toFloat() }.withIndex()) for (b in 0..1) {
                    val s = Sim(a[1].substringBefore('@').toLong(), a[1].substringAfter('@', "0").toInt()); val bot = Bot(7L, Bot.Habit.CHOOSER, 0.02f, 0.05f); val r = Renderer(); r.resize(1024, 1024, 1f); val fx = Fx(); fx.shakeOn = false; fx.reset(s); r.step = 1 / 60f; var t = 0f
                    while (t < at) { t += 1 / 60f; repeat(2) { s.press(bot.finger(s)); s.step(); for (e in s.events) fx.on(e, s); s.events.clear() }; fx.update(s, 1 / 60f, s.slow / 60f, s.w); fx.camera(s, 1 / 60f) }
                    fx.force(b.toFloat()); r.draw(s, fx); Shots.grab("${a[0]}/i${n}_$b.png"); r.dispose()
                }
                Gdx.app.exit()
            }
        }, Shots.config(1024, 1024))
    }
}
