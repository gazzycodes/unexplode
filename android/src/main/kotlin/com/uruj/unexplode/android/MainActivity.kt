package com.uruj.unexplode.android

import android.content.ClipData
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.hardware.display.DisplayManager
import android.media.AudioTrack
import android.opengl.EGL14
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.Surface
import android.view.SurfaceView
import android.view.WindowManager
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.uruj.unexplode.BuildConfig
import com.uruj.unexplode.PcmOut
import com.uruj.unexplode.Platform
import com.uruj.unexplode.Topic
import com.uruj.unexplode.Unexplode
import com.uruj.unexplode.sim.Bot

class MainActivity : AndroidApplication(), Platform {
    private var vibrator: Vibrator? = null
    private var view: SurfaceView? = null
    @Volatile private var hz = 60f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Crash.install(this)
        Crash.step(this, "window")
        volumeControlStream = AudioManager.STREAM_MUSIC
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        }
        vibrator = if (Build.VERSION.SDK_INT >= 31) (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
                   else @Suppress("DEPRECATION") (getSystemService(VIBRATOR_SERVICE) as Vibrator)
        val config = AndroidApplicationConfiguration().apply {
            useGL30 = true
            useImmersiveMode = true
            useAccelerometer = false; useCompass = false; useGyroscope = false
            disableAudio = true              // the game brings its own mixer
            r = 8; g = 8; b = 8; a = 0; depth = 0; stencil = 0; numSamples = 0
        }
        val lose = if (BuildConfig.DEBUG) intent.getStringExtra("lose") else null
        val game = if (BuildConfig.DEBUG && intent.getBooleanExtra("scenes", false)) Scenes(this) else if (lose != null) Loser(this) else Unexplode(this)
        view = initializeForView(game, config) as? SurfaceView
        if (lose == "all") (view as? GLSurfaceView)?.preserveEGLContextOnPause = false
        setContentView(view)
        hz = currentHz()
        // Android changes the screen's pace by itself, for heat or battery. The game must know, or it takes a slower screen for a slow phone
        (getSystemService(DISPLAY_SERVICE) as DisplayManager).registerDisplayListener(onScreen, Handler(Looper.getMainLooper()))
    }
    private val onScreen = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) {}
        override fun onDisplayRemoved(id: Int) {}
        override fun onDisplayChanged(id: Int) { hz = currentHz() }
    }
    override fun onDestroy() { (getSystemService(DISPLAY_SERVICE) as DisplayManager).unregisterDisplayListener(onScreen); super.onDestroy() }

    /** Debug builds only: walks through every screen and plays by itself, so an emulator can show real play. It says what it shows, and the script takes the pictures. */
    private class Scenes(p: Platform) : Unexplode(p) {
        private fun log(s: String) = Log.i("Unexplode", "GW scene $s")
        private fun press(word: String) { val b = button(word); if (b == null) { log("NO BUTTON $word"); return }; val p = com.badlogic.gdx.Gdx.input.inputProcessor; val y = com.badlogic.gdx.Gdx.graphics.height - b.second.toInt(); p.touchDown(b.first.toInt(), y, 0, 0); p.touchUp(b.first.toInt(), y, 0, 0) }
        private fun wait(name: String, secs: Float) = sequence { var t = 0f; var said = false; while (t < secs) { t += com.badlogic.gdx.Gdx.graphics.deltaTime.coerceAtMost(0.5f); if (!said && t > 0.4f) { said = true; log(name) }; yield(Unit) } }
        private fun until(limit: Float, done: () -> Boolean) = sequence { var t = 0f; while (t < limit && !done()) { t += com.badlogic.gdx.Gdx.graphics.deltaTime.coerceAtMost(0.5f); yield(Unit) } }
        private fun bot(seed: Long) = Bot(seed, Bot.Habit.CHOOSER, 0.02f, 0.05f)
        private val script = sequence {
            yieldAll(wait("title", 5f)); press("settings"); yieldAll(wait("settings", 3f)); if (mode != Mode.SETTINGS) log("WRONG SCREEN settings"); press("DONE"); yieldAll(wait("menu", 1f)); press("Guide")
            yieldAll(wait("topics", 2f)); press("Hold"); for (t in Topic.values()) { yieldAll(wait("guide_${t.name.lowercase()}", 2f)); if (topic != t) log("WRONG TOPIC $topic $t"); if (t != Topic.values().last()) press("next") }; press("Topics"); yieldAll(wait("topics_again", 2f)); if (topic != null) log("WRONG SCREEN topics"); press("Core"); yieldAll(wait("core_page", 2f)); val knew = save.known; save.known = 2047; save.told = 511; for (k in com.uruj.unexplode.sim.Kind.values()) repeat(3) { save.tally(k, true) }; press("PRACTISE"); yieldAll(wait("practice", 5f)); if (practice != com.uruj.unexplode.sim.Kind.CORE) log("WRONG practice $practice"); yieldAll(until(90f) { mode == Mode.RESULT }); save.known = knew; yieldAll(wait("core_got_you", 2f)); press("Guide"); yieldAll(wait("void", 2f)); press("Done"); yieldAll(wait("back", 1f)); if (mode != Mode.TITLE) log("WRONG SCREEN title")
            press("PLAY"); yieldAll(until(20f) { sim.lessonSlow < 0.05f }); yieldAll(wait("lesson", 2f)); if (mode != Mode.PLAY) log("WRONG SCREEN play"); press("pause"); yieldAll(wait("paused", 3f)); if (mode != Mode.PAUSE) log("WRONG SCREEN pause"); press("Main"); save.known = 2047; save.told = 511; save.snaps = 9
            for (k in 1..3) { begin(40L + k, 1.5f * k); useBot(bot(40L + k)); for (n in 1..4) yieldAll(wait("run_${k}_$n", 4f)); yieldAll(until(60f) { sim.ride > 0f || sim.dead }); yieldAll(wait("boom_$k", 2f)); yieldAll(wait("next_$k", 5f)); useBot(null); for (q in com.uruj.unexplode.sim.Kind.values()) repeat(3) { save.tally(q, true) }; yieldAll(until(60f) { mode == Mode.RESULT }); yieldAll(wait("result_$k", 4f)); if (mode != Mode.RESULT) log("WRONG SCREEN result") }
            press("AGAIN"); yieldAll(wait("again", 2f)); if (mode != Mode.PLAY) log("WRONG SCREEN again"); useBot(null); for (q in com.uruj.unexplode.sim.Kind.values()) repeat(3) { save.tally(q, true) }; yieldAll(until(60f) { mode == Mode.RESULT }); yieldAll(wait("result_again", 2f)); press("Menu"); yieldAll(wait("title_best", 3f)); if (mode != Mode.TITLE) log("WRONG SCREEN menu")
            log("all done"); while (true) { if (mode == Mode.TITLE || mode == Mode.RESULT) { yieldAll(wait("again", 2f)); begin(); useBot(bot(System.nanoTime())) }; yield(Unit) }
        }.iterator()
        override fun render() { super.render(); com.badlogic.gdx.Gdx.graphics.isContinuousRendering = true; if (script.hasNext()) script.next() }
    }

    /** Debug builds only: what a real phone may do in the dark and an emulator never does. After every return the first pictures have no graphics to draw with, though Android says that they are there. */
    private class Loser(val p: MainActivity) : Unexplode(p) {
        private var dark = 0
        override fun resume() { super.resume(); dark = 6 }
        override fun render() {
            if (dark == 0) { super.render(); return }
            dark--; val d = EGL14.eglGetCurrentDisplay(); val c = EGL14.eglGetCurrentContext(); val a = EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW); val b = EGL14.eglGetCurrentSurface(EGL14.EGL_READ)
            EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT); p.pretend = 77L
            try { super.render() } finally { EGL14.eglMakeCurrent(d, a, b, c); p.pretend = 0L; if (dark == 0) Log.i("Unexplode", "GW dark is over") }
        }
    }
    private var pretend = 0L

    private fun currentHz(): Float {
        val d = if (Build.VERSION.SDK_INT >= 30) display else @Suppress("DEPRECATION") windowManager.defaultDisplay
        return d?.refreshRate ?: 60f
    }

    override fun wantFps(fps: Int) = runOnUiThread {
        try {
            val d = (if (Build.VERSION.SDK_INT >= 30) display else @Suppress("DEPRECATION") windowManager.defaultDisplay) ?: return@runOnUiThread
            val now = d.mode
            val modes = d.supportedModes.filter { it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight }
            // 120 is as fast as the picture needs to be; past that only heat grows
            val pick = if (fps == 0) (modes.filter { it.refreshRate <= 121f }.maxByOrNull { it.refreshRate } ?: now)
                       else modes.filter { it.refreshRate >= fps - 1f }.minByOrNull { it.refreshRate } ?: now
            window.attributes = window.attributes.apply { preferredDisplayModeId = pick.modeId }
            if (Build.VERSION.SDK_INT >= 30) view?.holder?.surface?.takeIf { it.isValid }?.setFrameRate(pick.refreshRate, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
            view?.postDelayed({ hz = currentHz() }, 700)
        } catch (e: Exception) { Log.w("Unexplode", "display mode: $e") }
    }

    override val refresh get() = hz
    private fun speeds(): List<Float> = try { val d = (if (Build.VERSION.SDK_INT >= 30) display else @Suppress("DEPRECATION") windowManager.defaultDisplay); val now = d?.mode; d?.supportedModes?.filter { it.physicalWidth == now?.physicalWidth && it.physicalHeight == now.physicalHeight }?.map { it.refreshRate }?.sorted()?.distinct() ?: emptyList() } catch (_: Exception) { emptyList() }
    private val rates by lazy { speeds() }
    override val paces get() = rates.joinToString("/") { "%.0f".format(java.util.Locale.US, it) }
    override fun has(fps: Int) = rates.any { it > fps - 3f && it < fps + 6f }
    override fun step(s: String) = if (s.isEmpty()) { Crash.opened(this); Log.i("Unexplode", "GW open and drawing"); Unit } else Crash.step(this, s)
    override val versionName: String get() = BuildConfig.VERSION_NAME
    override fun graphicsId() = if (pretend != 0L) pretend else try { EGL14.eglGetCurrentContext().nativeHandle } catch (_: Throwable) { 0L }

    override fun buzz(millis: Int, strength: Float) {
        val v = vibrator ?: return
        try {
            val a: Int = if (v.hasAmplitudeControl()) (strength * 255).toInt().coerceIn(1, 255) else VibrationEffect.DEFAULT_AMPLITUDE
            if (a == VibrationEffect.DEFAULT_AMPLITUDE && strength < 0.5f) return     // a weak motor can't whisper, so stay quiet
            v.vibrate(VibrationEffect.createOneShot(millis.toLong(), a))
        } catch (e: Exception) { Log.w("Unexplode", "vibration: $e") }
    }

    override fun stayLit(on: Boolean) = runOnUiThread { if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    override val device: String get() = "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT}), ${Build.SUPPORTED_ABIS.firstOrNull()}"
    private val power by lazy { getSystemService(POWER_SERVICE) as PowerManager }
    override val heat: Int get() = try { if (Build.VERSION.SDK_INT >= 29) power.currentThermalStatus else -1 } catch (_: Exception) { -1 }

    override fun paste(): String = try { (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString() ?: "" } catch (e: Exception) { "" }
    override val elder by lazy { try { packageManager.getPackageInfo("com.uruj.unexplode", 0); true } catch (e: Exception) { false } }
    override fun copy(text: String) = runOnUiThread { (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(ClipData.newPlainText("Unexplode test report", text)) }

    override fun openAudio(): PcmOut? = try {
        val am = getSystemService(AUDIO_SERVICE) as AudioManager
        val best = am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48000
        val min = AudioTrack.getMinBufferSize(best, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(best).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(maxOf(min, 384 * 4 * 3)).build()
        t.play()
        object : PcmOut {
            override val rate = best
            override fun write(stereo: ShortArray, samples: Int) { if (t.write(stereo, 0, samples) < 0) Thread.sleep(8) }
            override fun pause() { t.pause(); t.flush() }
            override fun resume() { t.play() }
            override fun close() { try { t.stop() } catch (_: Exception) {}; t.release() }
        }
    } catch (e: Exception) { Log.e("Unexplode", "no sound", e); null }
}
