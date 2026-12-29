package com.uruj.unexplode.desktop

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.uruj.unexplode.gfx.*
import com.uruj.unexplode.sim.*

/** Lets a bot play and saves the frames asked for. args: outDir seed[@district or KIND[@full]] habit w h times... or "every:from:to:step" */
object Shots {
    fun grab(path: String) { val p = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.backBufferWidth, Gdx.graphics.backBufferHeight); PixmapIO.writePNG(FileHandle(path), p, 1, true); p.dispose() }
    fun config(w: Int, h: Int) = Lwjgl3ApplicationConfiguration().apply { setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30, 3, 3); setWindowedMode(w, h); useVsync(false); setForegroundFPS(0); disableAudio(true); setTitle("Unexplode") }
    @JvmStatic fun main(a: Array<String>) {
        val w = a[3].toInt(); val h = a[4].toInt(); val times = a.drop(5).flatMap { if (it.startsWith("every")) { val q = it.split(":").drop(1).map { it.toFloat() }; generateSequence(q[0]) { t -> t + q[2] }.takeWhile { t -> t < q[1] }.toList() } else listOf(it.toFloat()) }
        Lwjgl3Application(object : ApplicationAdapter() {
            override fun create() {
                val who = a[1].split('@'); val k = who.getOrNull(1) ?: "0"; val s = if (k[0].isDigit()) Sim(who[0].toLong(), k.toInt()) else Sim(who[0].toLong(), 0, Kind.valueOf(k)); if (who.size > 2) s.wind(); val b = Bot(7L, Bot.Habit.valueOf(a[2]), 0.02f, 0.05f); val r = Renderer(); r.resize(w, h, System.getenv("SCALE")?.toFloat() ?: 0.8f); val fx = Fx(); fx.reset(s); fx.look = System.getenv("HOUR")?.toFloat() ?: -1f; val f = 1 / 60f; r.step = f; var acc = 0f; var wall = 0f; var n = 0
                while (n < times.size && wall < 200f) {
                    wall += f; acc += f; while (acc >= Tuning.DT) { acc -= Tuning.DT; s.press(b.finger(s)); s.step(); for (e in s.events) fx.on(e, s); s.events.clear() }
                    fx.update(s, f, f * s.slow, s.w); fx.camera(s, f)
                    if (wall >= times[n]) { r.draw(s, fx); grab("${a[0]}/f%03d.png".format(n)); println("shot %d wall %.2f z %.0f back %b fuel %.2f next %s t %.2f/%.2f gap %.1f in %.0f blocks %d dead %b err %d".format(n, wall, s.z, s.back, s.fuel, s.next()?.kind, s.next()?.t ?: 0f, s.next()?.at ?: 0f, s.next()?.let { it.gap(it.t) } ?: 0f, (s.next()?.z ?: 0f) - s.z, r.drawn, s.dead, Gdx.gl.glGetError())); n++ }
                }
                Gdx.app.exit()
            }
        }, config(w, h))
    }
}
