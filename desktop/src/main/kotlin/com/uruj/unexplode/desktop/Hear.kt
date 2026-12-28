package com.uruj.unexplode.desktop

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.uruj.unexplode.PcmOut
import com.uruj.unexplode.Unexplode
import com.uruj.unexplode.sim.Bot
import java.io.DataOutputStream
import java.io.File

/** Writes down what a run sounds like, in step with the game's own clock. args: outDir seconds */
object Hear {
    @JvmStatic fun main(a: Array<String>) {
        System.setProperty("user.home", a[0]); val out = DataOutputStream(File(a[0], "run.pcm").outputStream().buffered()); val gate = java.util.concurrent.Semaphore(0)
        val pf = object : com.uruj.unexplode.Platform by DesktopPlatform(false) { override fun openAudio() = object : PcmOut { override val rate = 48000; override fun write(stereo: ShortArray, samples: Int) { gate.acquire(samples / 2); for (i in 0 until samples) { out.writeByte(stereo[i].toInt() and 255); out.writeByte(stereo[i].toInt() shr 8) } }; override fun pause() {}; override fun resume() {}; override fun close() { out.close() } } }
        Lwjgl3Application(object : Unexplode(pf) {
            override fun render() { Thread.sleep(1500); drawing = false; save.known = 2047; save.told = 511; save.snaps = 9; begin(5); useBot(Bot(3, Bot.Habit.CHOOSER, 0.03f, 0.05f)); val back = StringBuilder(); for (i in 0 until (a[1].toFloat() * 60).toInt()) { frame(1 / 60f); gate.release(800); while (gate.availablePermits() > 4000) Thread.sleep(1); if (i % 6 == 0) back.append(if (sim.back) 'B' else if (sim.dead) 'x' else if (sim.ride > 0f) 'R' else '.') }; println(back); println("cores ${sim.district} nerve ${sim.nerve} dead ${sim.dead}"); gate.release(1 shl 20); Gdx.app.exit() }
        }, Shots.config(270, 600))
    }
}
