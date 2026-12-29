package com.uruj.unexplode.desktop

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.glutils.GLFrameBuffer
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.uruj.unexplode.PcmOut
import com.uruj.unexplode.Platform
import com.uruj.unexplode.Unexplode

class DesktopPlatform(private val sound: Boolean) : Platform {
    /** Tests change it to pretend that the graphics were thrown away. */
    var graphics = 1L
    override fun graphicsId() = graphics
    /** What libGDX does on Android the moment there are new graphics. */
    fun handOut() { val a = Gdx.app; Mesh.invalidateAllMeshes(a); Texture.invalidateAllTextures(a); ShaderProgram.invalidateAllShaderPrograms(a); GLFrameBuffer.invalidateAllFrameBuffers(a) }
    override fun openAudio(): PcmOut? {
        if (!sound) return object : PcmOut {      // no speaker, but every sound is still made, so a test finds what breaks in it
            override val rate = 48000
            override fun write(stereo: ShortArray, samples: Int) = Thread.sleep(samples / 2 * 1000L / 48000)
            override fun pause() {}
            override fun resume() {}
            override fun close() {}
        }
        val d = Gdx.audio.newAudioDevice(48000, false)
        return object : PcmOut {
            override val rate = 48000
            override fun write(stereo: ShortArray, samples: Int) = d.writeSamples(stereo, 0, samples)
            override fun pause() {}
            override fun resume() {}
            override fun close() = d.dispose()
        }
    }
    override fun buzz(millis: Int, strength: Float) {}
    override val refresh get() = 60f
    override fun wantFps(fps: Int) {}
    override val versionName = "desktop"
    var clip = ""; override var elder = false
    override fun copy(text: String) { println(text); clip = text }
    override fun paste() = clip
}

/** Play on a computer: hold the mouse button or the space bar. */
fun main() { Lwjgl3Application(Unexplode(DesktopPlatform(true)), Shots.config(486, 1080).apply { disableAudio(false); useVsync(true); setForegroundFPS(120) }) }
