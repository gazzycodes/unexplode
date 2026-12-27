package com.uruj.unexplode

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.utils.Align
import com.uruj.unexplode.audio.AudioEngine
import com.uruj.unexplode.gfx.Witness
import com.uruj.unexplode.gfx.Fx
import com.uruj.unexplode.gfx.Renderer
import com.uruj.unexplode.sim.*
import com.uruj.unexplode.ui.Ui
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** The game around the rules: screens, words, lessons, sound and the clock. */
open class Unexplode(private val platform: Platform) : ApplicationAdapter() {
    enum class Mode { TITLE, PLAY, PAUSE, RESULT, SETTINGS, GUIDE }
    var mode = Mode.TITLE; private set
    lateinit var save: Save; lateinit var renderer: Renderer; lateinit var ui: Ui; lateinit var fx: Fx
    lateinit var sim: Sim; private set
    private var audio: AudioEngine? = null; private lateinit var guard: FrameGuard
    private var acc = 0f; private var clock = 0f; private var since = 0f; private var quiet = 0f; private var opened = 0
    private var from = Mode.TITLE; private var bot: Bot? = null; private var show = Bot(5L, Bot.Habit.CHOOSER, 0f, 0f); private var finger = false; private var touched = false
    private var shown = 0f; private var newBest = false; private var passed = false; private var copied = 0f; private var hop = 0f; private var wasBest = 0L
    private var lost = 0L; private var stale = false; private var ends = 0f; private var page = 0
    var watch: ((Event) -> Unit)? = null; var drawing = true
    private val design = 0.80f
    private class Pop(val text: String, val f: Int, val c: Int, val life: Float, val size: Float, val seat: Int) { var age = 0f }
    private val pops = ArrayList<Pop>()

    override fun create() {
        platform.step("save"); save = Save(); platform.step("shaders"); renderer = Renderer(); fx = Fx(); fx.shakeOn = save.shake
        platform.step("words"); ui = Ui(); guard = FrameGuard(design, if (save.sharp in 40..100) save.sharp / 100f else design)
        platform.step("sound"); audio = try { platform.openAudio()?.let { AudioEngine(it) } } catch (e: Throwable) { Gdx.app.error("Unexplode", "sound", e); null }
        audio?.musicOn = save.music; audio?.soundOn = save.sound; audio?.start(); ui.heard = { audio?.play("tap", 0.7f) }
        title(); lost = platform.graphicsId(); witness = Witness(); born = witness.births; Gdx.input.inputProcessor = Hand(); Gdx.input.setCatchKey(Input.Keys.BACK, true); Gdx.input.setCatchKey(Input.Keys.MENU, true); platform.wantFps(0); platform.step("first picture")
        log("started best=${save.best} runs=${save.runs} rules=1")
    }
    private fun log(s: String) = Gdx.app.log("Unexplode", "GW $s")
    override fun resize(w: Int, h: Int) { if (w < 10 || h < 10 || stale || gone || witness.births != born) return; renderer.resize(w, h, guard.scale); ui.resize(w, h, Gdx.graphics.safeInsetTop, Gdx.graphics.safeInsetBottom); guard.settle() }

    // ---------------------------------------------------------------- runs
    private fun fresh(s: Sim) { sim = s; fx.reset(s); audio?.hush(); acc = 0f; pops.clear(); shown = 0f; passed = false; ends = 0f; finger = false; lesson = null; tellFor = 0f }
    private fun title() { fresh(Sim(7L + save.runs, 1)); show = Bot(7L, Bot.Habit.CHOOSER, 0f, 0f); fx.menu = 1f }
    fun begin(seed: Long = System.nanoTime()) { fresh(Sim(seed)); go(Mode.PLAY); guard.fresh(); save.runs++; audio?.play("go", 0.8f); audio?.fromTheTop(); log("run started seed=$seed known=${save.known}") }
    fun useBot(b: Bot?) { bot = b; if (b == null) finger = false }
    private fun go(m: Mode) { mode = m; since = 0f; quiet = 0f; platform.stayLit(m == Mode.PLAY); ui.forgetTouch(); touched = false }
    fun menu() { title(); go(Mode.TITLE) }
    /** The run that waits while you read the guide. */
    private var kept: Sim? = null
    private fun leaveGuide() { val k = kept; kept = null; if (k == null) menu() else { fresh(k); shown = k.score.toFloat(); go(Mode.PAUSE) } }
    fun guide(p: Int) { if (mode == Mode.PAUSE) kept = sim else if (mode != Mode.GUIDE) kept = null;  page = p; val k = Kind.values()[p]; fresh(Sim(3L + p, 0, k)); show = Bot(3L, Bot.Habit.CHOOSER, 0f, 0f); if (mode != Mode.GUIDE) go(Mode.GUIDE); save.told = save.told or 16 }

    private fun over() {
        wasBest = save.best; newBest = sim.score > wasBest && sim.score > 0; if (newBest) save.best = sim.score; save.far = max(save.far, sim.z.toInt()); save.nerve = max(save.nerve, sim.bestNerve); save.cores = max(save.cores, sim.district)
        val k = sim.killer!!; val line = "%.0fs %dm score %d %s%s at %.2f of %.2f fuel %.2f cores %d nerve %d graze %d/%d/%d wide %d fps %.0f sharp %.2f heat %d".format(java.util.Locale.US, sim.time, sim.z.toInt(), sim.score, k.kind.name, if (sim.dry) " dry" else "", k.t, k.at, sim.fuel, sim.district, sim.bestNerve, sim.tiers[0], sim.tiers[1], sim.tiers[2], sim.wides, guard.fps, guard.scale, platform.heat)
        save.log = (save.log.split("\n").filter { it.isNotEmpty() } + line).takeLast(20).joinToString("\n"); save.sharp = (guard.scale * 100).toInt(); save.flush(); log("result $line best=${save.best}"); if (newBest && wasBest > 0L) audio?.play("best", 0.8f); go(Mode.RESULT)
    }
    /** What a tester can paste into the chat: the phone and the last runs. Nothing leaves the phone by itself. */
    private fun report() = "Unexplode ${platform.versionName}\n${platform.device}, ${renderer.outW}x${renderer.outH} at ${platform.refresh.toInt()} Hz\nbest ${save.best}, runs ${save.runs}, farthest ${save.far} m, cores ${save.cores}, nerve ${save.nerve}, lessons ${save.known}\n${save.log}"
    private fun buzz(ms: Int, k: Float) { if (save.buzz && drawing && mode == Mode.PLAY) platform.buzz(ms, k) }

    private inner class Hand : InputAdapter() {
        override fun touchDown(x: Int, y: Int, p: Int, b: Int): Boolean {
            quiet = 0f; wakeUp(); val fy = Gdx.graphics.height - y.toFloat(); if (p > 0 && touched) return true
            // a finger on a button is for the button; anywhere else it holds time, also on the title, where it only plays with the city
            if (ui.covers(x.toFloat(), fy) || mode == Mode.PAUSE || mode == Mode.SETTINGS || mode == Mode.RESULT) ui.touchDown(x.toFloat(), fy) else { finger = true; touched = true }
            return true
        }
        override fun touchUp(x: Int, y: Int, p: Int, b: Int): Boolean { wakeUp(); if (touched) { finger = false; touched = false } else ui.touchUp(x.toFloat(), Gdx.graphics.height - y.toFloat()); return true }
        override fun touchCancelled(x: Int, y: Int, p: Int, b: Int): Boolean { finger = false; touched = false; ui.forgetTouch(); return true }
        override fun keyDown(k: Int): Boolean { quiet = 0f; wakeUp(); when (k) { Input.Keys.BACK, Input.Keys.ESCAPE -> back(); Input.Keys.SPACE -> finger = true; else -> return false }; return true }
        override fun keyUp(k: Int): Boolean { if (k == Input.Keys.SPACE) finger = false; return true }
    }
    private fun back() { when (mode) { Mode.PLAY -> if (!sim.dead) hold(); Mode.PAUSE, Mode.RESULT -> menu(); Mode.GUIDE -> leaveGuide(); Mode.SETTINGS -> go(from); Mode.TITLE -> Gdx.app.exit() } }
    private fun hold() { finger = false; go(Mode.PAUSE); save.flush() }
    private fun wakeUp() { if (!Gdx.graphics.isContinuousRendering) { Gdx.graphics.isContinuousRendering = true; Gdx.graphics.requestRendering(); guard.settle() } }

    override fun pause() { if (mode == Mode.PLAY && !sim.dead) hold(); finger = false; touched = false; save.flush(); audio?.sleep() }
    /** Android may have thrown the graphics away while the screen was dark, and at this moment it isn't sure that there are new ones. So nothing is rebuilt here: the next frame does it, because a frame always has graphics to draw with. */
    override fun resume() { stale = true; audio?.wake(); wakeUp() }
    private var gone = false; private var tries = 0; private lateinit var witness: Witness; private var born = 0; var rebuilt = 0; private set
    private fun rebuild() {
        val id = platform.graphicsId(); if (id == 0L && lost != 0L && tries++ < 600) return          // nothing to draw with yet
        val birth = witness.births
        try { if (id != lost || birth != born || gone) {
            // the old things go first: their numbers may already belong to something new
            if (!gone) { gone = true; try { renderer.dispose(); ui.dispose() } catch (e: Throwable) { log("old graphics: $e") } }
            renderer = Renderer(); ui = Ui().also { it.heard = { audio?.play("tap", 0.7f) } }; gone = false; lost = id; born = birth; rebuilt++; log("graphics rebuilt") }
            stale = false; tries = 0; resize(Gdx.graphics.width, Gdx.graphics.height)
        } catch (e: Throwable) { if (tries++ > 600) throw e; if (tries < 3) log("graphics not ready: $e"); stale = true; gone = true }
    }
    override fun dispose() { audio?.close(); if (this::renderer.isInitialized) renderer.dispose(); if (this::ui.isInitialized) ui.dispose(); if (this::witness.isInitialized) witness.dispose() }

    // ---------------------------------------------------------------- lessons
    private var lesson: Kind? = null; private var tell = ""; private var tellFor = 0f; var press = 0; private set          // 1 hold, 2 let go
    /** Time nearly stands in front of everything you meet for the first time, until your finger has done the right thing. */
    private fun teach(dt: Float): Float {
        press = 0; if (mode != Mode.PLAY || sim.dead) return 1f
        if (sim.armed != null) { press = 2; tell = "LET GO!"; tellFor = 0.2f; return 0.25f }
        val h = sim.next() ?: return 1f; val bit = 1 shl h.kind.ordinal; val seen = save.known and bit != 0; if (seen && !(h.kind == Kind.TOWER && save.told and 7 != 7)) { if (lesson != null) lesson = null; return 1f }
        if (!h.live) { if (h.trig + sim.v * 0.35f > h.z - sim.z && lesson != h.kind) lesson = h.kind; return 1f }
        if (h.kind == Kind.CORE && lesson == Kind.CORE && h.t < 0.05f) sim.gift(0.75f)
        lesson = h.kind; val s = (h.z - h.half - sim.z) / sim.v; if (s < 0f) return 1f; val free = sim.foresee(h, 9f, 9f); val want = when (h.kind) { Kind.CORE -> 1.0f; Kind.BRIDGE -> 0.6f; else -> 1.8f }
        if (sim.back) { if (free > want && h.kind != Kind.BRIDGE || h.kind == Kind.BRIDGE) { press = 2; return if (h.kind == Kind.CORE) 0.35f else 0.10f }; return if (h.kind == Kind.CORE) 1f else 0.65f }
        // the later you have to decide, the more you see of it: so first let it go off
        val ripe = if (h.kind == Kind.TOWER) h.at * 0.66f else if (h.kind == Kind.CORE) 0.9f else 0.55f
        if (free < 0.5f && h.t > ripe * 0.6f) { if (h.t > ripe) { press = 1; return 0.03f }; return 0.5f }
        return if (s < 0.9f) 0.45f else 0.7f
    }
    private fun say(t: String, secs: Float) { tell = t; tellFor = secs }
    private fun learnt(h: Hazard) { val was = save.known; if (h.kind == Kind.TOWER) { val n = save.told and 7; if (n < 7) save.told = (save.told and 7.inv()) or (n * 2 + 1) }; save.known = save.known or (1 shl h.kind.ordinal); lesson = null; if (save.known != was) save.flush() }

    // ---------------------------------------------------------------- the clock
    override fun render() {
        if (stale || witness.births != born) { rebuild(); if (stale || gone) return }
        val real = Gdx.graphics.deltaTime
        if (guard.frame(real, platform.refresh, mode == Mode.PLAY && !sim.dead, sim.back, platform.heat >= 3)) { renderer.resize(Gdx.graphics.width, Gdx.graphics.height, guard.scale); if (guard.capped) platform.wantFps(60) else platform.wantFps(0); log("sharpness ${guard.scale} capped=${guard.capped} fps=${guard.fps}") }
        frame(real); if (opened < 3 && ++opened == 3) platform.step("")
    }

    fun frame(real: Float) {
        val dt = min(real, 0.05f); clock += dt; since += dt; quiet += dt; copied -= dt; hop *= exp(-dt * 9f); tellFor -= dt; val back0 = mode == Mode.TITLE || mode == Mode.SETTINGS && from == Mode.TITLE; val demo = back0 || mode == Mode.GUIDE; val moving = mode == Mode.PLAY || demo || mode == Mode.RESULT
        fx.menu += ((if (back0) 1f else 0f) - fx.menu) * (1f - exp(-dt * 4.5f)); var world = 0f; var step = dt; fx.raise += ((if (mode == Mode.GUIDE) 1f else 0f) - fx.raise) * (1f - exp(-dt * 6f))
        if (moving && !sim.dead) {
            sim.lessonSlow = if (mode == Mode.PLAY) teach(dt) else 1f; acc += dt; var n = 0
            while (acc >= Tuning.DT && n++ < 12) {
                acc -= Tuning.DT; val b = bot; sim.press(if (demo && !finger) show.finger(sim) else if (b != null && mode == Mode.PLAY) b.finger(sim) else finger); sim.step(); for (e in sim.events) hear(e); sim.events.clear(); if (sim.dead) break
            }
            if (acc > Tuning.DT) acc = 0f; world = sim.w; step = dt * sim.slow * sim.lessonSlow
        } else if (moving) {
            // the end: for a moment all of it hangs in the air, then the whole street runs back to where it was whole
            ends += dt; val hang = if (mode == Mode.RESULT) 0f else 0.85f; world = if (ends < 0.85f || mode != Mode.RESULT && !demo) 0.16f else if (sim.z > sim.fromZ + 5f) -2.4f * min(1f, (ends - hang) * 2f) else -0.4f
            if (mode == Mode.RESULT) { world = -2.6f * min(1f, since * 1.6f) * (if (since > 2.6f) max(0.10f, 1f - (since - 2.6f)) else 1f); if (sim.z <= sim.fromZ + 3f) world = min(-0.10f, world * 0.05f) }
            sim.drift(dt, world, if (world > 0f) 0.05f else 0.75f * world / 1.0f)
            if (mode == Mode.PLAY && ends > 0.85f) over() else if (demo && ends > 1.0f) { if (mode == Mode.GUIDE) guide(page) else title() }
        }
        if (moving) fx.update(sim, dt, step, world)
        audio?.let { a -> a.volume = if (back0) 0.5f else if (mode == Mode.PAUSE || mode == Mode.SETTINGS) 0.55f else 1f; a.clear = if (mode == Mode.PAUSE || mode == Mode.SETTINGS) 0.3f else if (sim.dead) 0.45f else 1f
            a.flow = if (mode == Mode.PAUSE || mode == Mode.SETTINGS && from == Mode.PAUSE) 0f else if (sim.dead) (if (mode == Mode.RESULT) max(-1.4f, world).let { if (it > -0.3f) 0.7f else it } else 0.25f) else sim.w * (0.35f + 0.65f * min(1f, sim.slow * sim.lessonSlow + 0.1f))
            a.heat = if (mode == Mode.PLAY) min(1f, 0.30f + 0.075f * sim.nerve + 0.08f * sim.district) else if (mode == Mode.RESULT) 0.10f else 0.32f; a.hum = if (moving && sim.back && !sim.dead) 1f else 0f; a.pitch = 1f + 0.9f * (1f - sim.fuel) * (1f - sim.fuel); a.wind = if (mode == Mode.PLAY && !sim.dead) 0.35f + 0.6f * min(1f, sim.ride) else 0.1f }
        val i = pops.iterator(); while (i.hasNext()) { val p = i.next(); p.age += dt; if (p.age > p.life) i.remove() }
        val was = shown.toLong(); shown += (sim.score - shown) * (1f - exp(-dt * 12f)); if (sim.score - shown < 0.6f) shown = sim.score.toFloat(); if (shown.toLong() > was + 3) hop = max(hop, 0.6f)
        if (drawing) renderer.draw(sim, fx, if (mode == Mode.PAUSE) 0.35f else if (mode == Mode.SETTINGS) 0.22f else if (mode == Mode.RESULT) 1f - 0.45f * min(1f, since * 2f) else 1f)
        ui.begin(); screens(); if (drawing) ui.flush(); ui.endTouches(); ui.map()?.let { log("buttons $it") }
        val still = (mode == Mode.PAUSE || mode == Mode.SETTINGS) && quiet > 1.2f || mode == Mode.RESULT && since > 9f && quiet > 6f || (mode == Mode.TITLE || mode == Mode.GUIDE) && quiet > 60f
        if (still && Gdx.graphics.isContinuousRendering && bot == null) { Gdx.graphics.isContinuousRendering = false; audio?.flow = 0f; audio?.heat = -1f }
    }

    private fun pop(t: String, f: Int, c: Int, life: Float = 0.8f, size: Float = 1f, seat: Int = 0) { if (mode != Mode.PLAY) return; pops.removeAll { it.seat == seat }; pops += Pop(t, f, c, life, size, seat) }

    private fun hear(e: Event) {
        fx.on(e, sim); if (mode == Mode.PLAY) watch?.invoke(e); val a = audio; val loud = if (mode == Mode.PLAY) 1f else 0.45f; val h = e.h
        when (e.type) {
            Ev.BLOW -> { val pan = h!!.side * 0.55f
                when (h.kind) {
                    Kind.TOWER -> { a?.blast(if (h.seed and 1 == 0) "blow1" else "blow2", 0.85f * loud, ((h.seed shr 3) and 3) - 1.5f, pan); a?.blast("glass", 0.35f * loud, 0f, pan, 0.25f); a?.blast("strike", 0.8f * loud, 0f, -pan, h.at * 0.95f) }
                    Kind.BRIDGE -> { a?.blast("blow2", 1f * loud, 1f, 0f, h.a); a?.blast("glass", 0.6f * loud, -2f, 0f, h.a) }
                    Kind.TRAIN -> { a?.blast("blow1", 0.6f * loud, 4f, pan); a?.blast("train", 0.9f * loud, 0f, pan, max(0f, (h.at + h.out) / 2 - 1.2f)) }
                    Kind.SLAB -> { a?.blast("blow2", 0.6f * loud, 3f); a?.blast("land", 1f * loud, 0f, 0f, h.out) }
                    Kind.GEYSER -> { a?.blast("geyser", 1f * loud); a?.blast("land", 0.8f * loud, 2f, 0f, 2 * h.b / Tuning.G) }
                    Kind.CORE -> a?.blast("core", 0.9f * loud)
                }
                buzz(18, 0.45f) }
            Ev.HOLD -> { a?.play("hold", 0.45f * loud); buzz(10, 0.3f) }
            Ev.LET -> { a?.play("release", min(1f, 0.45f + e.k * 0.6f) * loud, -min(3f, e.k * 3f)); buzz(14, 0.35f + 0.4f * min(1f, e.k)) }
            Ev.DRY -> { a?.play("dry", 0.8f); pop("NO FUEL", 1, 0xFF4030, 0.9f, 1f, 1); buzz(40, 0.7f) }
            Ev.LOW -> if (mode == Mode.PLAY) { a?.play("low", 0.5f); if (save.told and 8 == 0) say("Low fuel. Graze things to refill.", 2.4f) }
            Ev.GRAZE -> { val t = h!!.grade; a?.play("graze$t", (1f - 0.25f * t) * loud, 0f, -h.side * 0.3f); if (t < 2) a?.play("ting", 0.5f * loud, SCALE[min(SCALE.size - 1, sim.nerve)].toFloat()); buzz(if (t == 0) 60 else if (t == 1) 30 else 12, if (t == 0) 1f else 0.6f)
                pop(when (t) { 0 -> "INSANE"; 1 -> "CLOSE"; else -> "NEAR" }, if (t == 0) 2 else 1, when (t) { 0 -> 0x7CF3FF; 1 -> 0xFFE2A8; else -> 0xC9B8B0 }, if (t == 0) 0.9f else 0.65f, if (t == 0) 1f else if (t == 1) 1f else 0.72f); pop("+${num(e.n.toLong())}", 0, 0xFFFFFF, 0.65f, 1f, 2)
                if (mode == Mode.PLAY) { learnt(h); if (save.told and 8 == 0 && t < 2) { save.told = save.told or 8; say("Close calls refill your fuel.", 2.6f) }; if (!passed && save.best > 0 && sim.score > save.best) { passed = true; pop("NEW BEST", 2, 0xFFD060, 1.6f, 0.8f, 3); a?.play("best", 0.6f) } } }
            Ev.WIDE -> { a?.play("wide", 0.4f * loud); if (e.n > 0) pop("TOO SAFE", 0, 0x9A90A0, 0.6f, 1f); if (mode == Mode.PLAY) learnt(h!!) }
            Ev.CORE -> if (mode == Mode.PLAY) learnt(h!!)
            Ev.BOOM -> { a?.play("mega", 1f * loud); a?.play("best", 0.5f * loud); pop("UNEXPLODED", 2, 0xFFFFFF, 1.9f, 0.82f, 3); pop("+${num(e.n.toLong())}   DISTRICT ${sim.district + 1}", 1, 0xFFD9A0, 1.9f, 0.8f, 4); buzz(220, 1f) }
            Ev.DIE -> { a?.play("die", 1f * loud); buzz(180, 1f) }
            else -> {}
        }
    }

    // ---------------------------------------------------------------- screens
    private fun num(v: Long) = String.format(java.util.Locale.US, "%,d", v)
    private fun r(c: Int) = ((c shr 16) and 255) / 255f
    private fun g(c: Int) = ((c shr 8) and 255) / 255f
    private fun b(c: Int) = (c and 255) / 255f
    private fun fit(t: String, f: com.badlogic.gdx.graphics.g2d.BitmapFont, w: Float, k: Float = 1f) = min(k, w / (ui.width(t, f) + 1f))

    private fun screens() {
        val u = ui.u
        when (mode) {
            Mode.TITLE -> titleScreen(); Mode.PLAY -> hud(); Mode.RESULT -> result(); Mode.SETTINGS -> settings(); Mode.GUIDE -> guideScreen()
            Mode.PAUSE -> { ui.center("PAUSED", ui.huge, ui.h * 0.78f); val bw = 720f * u; val x = (ui.w - bw) / 2; var y = ui.h * 0.54f
                if (ui.primary("RESUME", x, y, bw, 180f * u, 0.5f + 0.5f * sin(clock * 3f))) go(Mode.PLAY); y -= 184f * u
                if (ui.secondary("Start over", x, y, bw, 128f * u)) begin(); y -= 164f * u; if (ui.secondary("Guide", x, y, bw, 128f * u)) guide(0); y -= 164f * u; if (ui.secondary("Settings", x, y, bw, 128f * u)) { from = Mode.PAUSE; go(Mode.SETTINGS) }; y -= 164f * u; if (ui.secondary("Main menu", x, y, bw, 128f * u)) menu() }
        }
        if (save.fps) ui.text("${guard.fps.toInt()} fps  worst ${guard.worst.toInt()} ms  ${(guard.scale * 100).toInt()}% sharp", ui.small, 0f, ui.top - 4f * u, ui.w * 0.98f, Align.left, 1f, 1f, 1f, 0.9f, 0.7f)
    }

    /** The name does what the game does: it blows apart, hangs, and is pulled together again. Your finger pulls it too. */
    private fun name(y: Float) {
        val u = ui.u; val c = (clock % 6.4f) / 6.4f; var k = if (c < 0.10f) c / 0.10f else if (c < 0.30f) 1f else if (c < 0.42f) 1f - (c - 0.30f) / 0.12f else 0f; k = k * k * (3f - 2f * k); k *= 1f - fx.back; val f = ui.title; val blow = c < 0.30f
        for ((row, w) in listOf("UN", "EXPLODE").withIndex()) {
            var full = 0f; for (ch in w) full += ui.width(ch.toString(), f); val s = min(1f, (ui.w - 90f * u) / (if (row == 0) full * 2.6f else full)) * (if (row == 0) 1f else 1f); val s2 = if (row == 0) (ui.w - 90f * u) / 1080f / u * 1.0f else s; val sc = min(s2, 1.05f); var x = if (row == 0) 48f * u else (ui.w - full * sc) / 2
            for ((i, ch) in w.withIndex()) { val seed = row * 5 + i; val a = seed * 2.4f + 0.7f; val far = k * (110f + 60f * ((seed * 37) % 7) / 7f) * u; val dx = cos(a) * far; val dy = sin(a) * far * 1.2f; val cw = ui.width(ch.toString(), f) * sc; val hot = row == 1; val big = sc * (1f + 0.25f * k * sin(a * 3f)); val lit = if (blow) k else k * 0.4f
                ui.text(ch.toString(), f, x + dx, y - row * 205f * u * sc + dy, cw, Align.left, if (hot) 1f else 0.45f + 0.3f * lit, if (hot) 0.44f + 0.35f * lit else 0.90f, if (hot) 0.12f + 0.3f * lit else 1f, 1f, big); x += cw }
        }
    }
    private fun titleScreen() {
        val u = ui.u; name(ui.h * 0.88f); val bw = ui.w - 160f * u; val x = 80f * u; val y = ui.h * 0.185f
        if (ui.primary("PLAY", x, y, bw, 200f * u, 0.5f + 0.5f * sin(clock * 3.2f))) begin()
        if (save.best > 0) ui.center("BEST ${num(save.best)}", ui.mid, y + 290f * u, 1f, 0.93f, 0.84f) else ui.center("Hold to run the blast backwards", ui.mid, y + 290f * u, 1f, 0.93f, 0.84f, 1f, fit("Hold to run the blast backwards", ui.mid, ui.w - 80f * u))
        val half = (bw - 32f * u) / 2; if (ui.secondary("Guide", x, y - 172f * u, half, 132f * u)) guide(0); if (ui.secondary("Settings", x + half + 32f * u, y - 172f * u, half, 132f * u, "settings")) { from = Mode.TITLE; go(Mode.SETTINGS) }
    }

    /** Fuel: a wide bar at the foot of the screen, with a mark for what the core asks. */
    private fun gauge(y: Float, w: Float, h: Float) {
        val u = ui.u; val x = (ui.w - w) / 2; val f = sim.fuel; val bad = f < 0.22f; val beat = if (bad) 0.5f + 0.5f * sin(clock * 18f) else 0f; val c = if (sim.back) 0xFF8A2A else if (bad) 0xFF3020 else 0x54D8FF
        ui.plate(x - 7f * u, y - 7f * u, w + 14f * u, h + 14f * u, 0x080B16, 0.72f, if (bad) 0xFF5A40 else 0xFFFFFF, if (bad) 0.4f + 0.6f * beat else 0.35f, 3f * u); if (f > 0.01f) ui.plate(x, y, max(h, w * f), h, c, 1f, 0xFFFFFF, 0.85f, 2f * u, (8f + 16f * fx.glow) * u, 1f)
        val core = sim.hazards.lastOrNull { it.kind == Kind.CORE && !it.done }; if (core != null && core.z - sim.z < sim.v * 14f) { val q = min(0.95f, (max(0f, (core.trig / sim.v - core.at) / (1f + Tuning.BACK)) + 0.12f) * sim.burn); val ok = f >= q; ui.panel(x + w * q - 3f * u, y - 16f * u, 6f * u, h + 32f * u, 2f * u, 1f, if (ok) 1f else 0.8f, if (ok) 1f else 0.3f, 1f); ui.text("CORE", ui.small, x + w * q - 100f * u, y + h + 58f * u, 200f * u, Align.center, 1f, if (ok) 1f else 0.8f, if (ok) 1f else 0.3f, 1f, 0.75f) }
        ui.text("FUEL", ui.small, x + 26f * u, y + h / 2 + ui.small.capHeight * 0.4f, 300f * u, Align.left, 0.02f, 0.05f, 0.10f, if (f > 0.25f) 0.9f else 0f, 0.8f)
    }
    private fun hud() {
        val u = ui.u; val d = 118f * u; ui.text(num(shown.toLong()), ui.huge, 44f * u, ui.top - 6f * u, ui.w, Align.left, 1f, 1f, 1f, 1f, 0.86f * (1f + 0.08f * hop))
        val m = 1 + sim.nerve; if (m > 1) ui.text("x$m", ui.big, 46f * u, ui.top - 150f * u, ui.w, Align.left, 1f, 0.80f - 0.025f * m, 0.35f - 0.015f * m, 1f, 1f + 0.35f * fx.glow.coerceAtMost(1f))
        // how far the core still is
        val core = sim.hazards.lastOrNull { it.kind == Kind.CORE && !it.done }; if (core != null) { val w = ui.w - 2 * 46f * u; val q = ((sim.z - sim.fromZ) / (core.z - sim.fromZ)).coerceIn(0f, 1f); val y = ui.top + 14f * u; ui.panel(46f * u, y, w, 7f * u, 4f * u, 1f, 1f, 1f, 0.25f); ui.panel(46f * u, y, w * q, 7f * u, 4f * u, 1f, 0.55f, 0.2f, 1f); ui.panel(46f * u + w - 13f * u, y - 9f * u, 26f * u, 26f * u, 13f * u, 1f, 0.75f, 0.35f, 1f, glow = 10f * u) }
        if (!sim.dead) gauge(ui.bottom + 40f * u, ui.w - 200f * u, 62f * u)
        for (p in pops) { val q = p.age / p.life; val a = min(1f, (1f - q) * 4f); val f = when (p.f) { 0 -> ui.mid; 1 -> ui.big; else -> ui.huge }; val k = p.size * (1f + 0.6f * exp(-p.age * 17f)); val s = min(k, (ui.w - 60f * u) / (ui.width(p.text, f) + 1f)); val y = when (p.seat) { 0 -> ui.h * 0.215f; 1 -> ui.h * 0.215f; 2 -> ui.h * 0.158f; 3 -> ui.h * 0.80f; else -> ui.h * 0.80f - 150f * u } + 26f * u * q; ui.center(p.text, f, y, r(p.c), g(p.c), b(p.c), a, s) }
        if (!sim.dead && ui.square(ui.w - d - 40f * u, ui.top - d - 10f * u, d, 0)) hold()
        if (sim.dead) return
        // the lesson speaks in the middle of the road, where you are looking anyway
        val l = lesson; val y1 = ui.h * 0.185f
        if (press > 0) { val t = if (press == 1) "HOLD" else "LET GO"; ui.center(t, ui.huge, y1 + 40f * u, if (press == 1) 0.45f else 1f, if (press == 1) 0.92f else 0.62f, if (press == 1) 1f else 0.2f, 1f, 1.15f + 0.07f * sin(clock * 16f)) }
        val line = if (l != null) TALK[l.ordinal].first else if (tellFor > 0f && sim.armed == null) tell else ""
        if (line.isNotEmpty()) { val s = fit(line, ui.mid, ui.w - 150f * u); val w = ui.width(line, ui.mid) * s + 70f * u; ui.panel((ui.w - w) / 2, ui.h * 0.845f - 30f * u, w, 104f * u, 14f * u, 0.03f, 0.04f, 0.09f, 0.72f); ui.center(line, ui.mid, ui.h * 0.845f + 22f * u + ui.mid.capHeight * s / 2, 1f, 0.95f, 0.88f, 1f, s) }
    }

    /** Why it ended, in words that say what to do next time. */
    private fun why(): Pair<String, String> { val h = sim.killer!!; if (sim.dry) return "OUT OF FUEL" to "Playing safe burns it. Close calls refill it."
        return when (h.kind) { Kind.TOWER -> "CRUSHED" to "The tower was already too low. Hold a bit longer."; Kind.BRIDGE -> "WALL" to "It had not blown open yet. Let go sooner."; Kind.TRAIN -> "HIT BY THE TRAIN" to (if (h.cx(h.t) * h.side > 0f) "It was still coming. Hold it back." else "You pulled it back into yourself. Let go."); Kind.SLAB -> "FLATTENED" to (if (h.cy(h.t) > Tuning.H) "It was still falling. Hold to lift it." else "It had not landed yet. Let go sooner."); Kind.GEYSER -> "ROAD KILL" to "Pass while the road hangs above you."; Kind.CORE -> "THE CORE GOT YOU" to "Hold it down longer. Bring more fuel." } }
    private fun result() {
        val u = ui.u; val a = min(1f, since * 4f); val (head, line) = why(); ui.center(head, ui.huge, ui.h * 0.90f, 1f, 0.42f, 0.16f, a, fit(head, ui.huge, ui.w - 90f * u, 0.95f)); ui.center(line, ui.mid, ui.h * 0.90f - 150f * u, 1f, 0.95f, 0.88f, a, fit(line, ui.mid, ui.w - 80f * u, 0.95f))
        val s = num(shown.toLong()); ui.center(s, ui.title, ui.h * 0.68f, 1f, 1f, 1f, a, fit(s, ui.title, ui.w - 100f * u, 0.95f) * (1f + 0.3f * exp(-since * 8f)))
        val y0 = ui.h * 0.68f - 215f * u; val near = wasBest - sim.score; val core = sim.hazards.lastOrNull { it.kind == Kind.CORE && !it.done }; val far = core?.let { (it.z - sim.deadZ).toInt() } ?: 9999
        val next = if (newBest) "NEW BEST" else if (far in 1..900 && sim.killer!!.kind != Kind.CORE) "The core was $far m away" else if (near < wasBest * 0.35f) "${num(near)} short of your best" else "BEST ${num(save.best)}"
        ui.center(next, if (newBest) ui.big else ui.mid, y0, 1f, 0.82f, 0.38f, a, fit(next, ui.mid, ui.w - 80f * u) * (if (newBest) 1f + 0.05f * sin(clock * 9f) else 1f))
        val bw = ui.w - 160f * u; val x = 80f * u; val y = y0 - 290f * u; val third = (bw - 40f * u) / 3
        for ((i, q) in listOf("${sim.grazes}" to "close calls", "x${1 + sim.bestNerve}" to "best chain", "${sim.district}" to "cores").withIndex()) { val cx = x + i * (third + 20f * u); ui.panel(cx, y, third, 172f * u, 10f * u, 0.03f, 0.04f, 0.09f, 0.62f * a); ui.text(q.first, ui.big, cx, y + 146f * u, third, Align.center, 0.55f, 0.92f, 1f, a); ui.text(q.second, ui.small, cx, y + 54f * u, third, Align.center, 1f, 0.95f, 0.88f, a, 0.85f) }
        val by = ui.h * 0.185f; if (ui.primary("AGAIN", x, by, bw, 210f * u, 0.5f + 0.5f * sin(clock * 3.6f)) && since > 0.25f) begin()
        val half = (bw - 32f * u) / 2; if (ui.secondary("Menu", x, by - 172f * u, half, 132f * u)) menu(); if (ui.secondary("Guide", x + half + 32f * u, by - 172f * u, half, 132f * u)) guide(sim.killer!!.kind.ordinal)
    }

    private fun guideScreen() {
        val u = ui.u; val k = Kind.values()[page]; val t = TALK[page]; ui.center(NAMES[page], ui.huge, ui.top - 10f * u, 1f, 0.50f, 0.15f, 1f, fit(NAMES[page], ui.huge, ui.w - 90f * u, 0.9f)); ui.center("${page + 1} of ${TALK.size}", ui.small, ui.top - 160f * u, 1f, 0.95f, 0.88f, 0.9f)
        val bw = ui.w - 120f * u; val x = 60f * u; val y = ui.bottom + 262f * u; ui.panel(x, y, bw, 290f * u, 16f * u, 0.03f, 0.04f, 0.09f, 0.78f); ui.para(t.first + " " + t.second, ui.mid, x + 44f * u, y + 252f * u, bw - 88f * u, 220f * u, 1f, 0.95f, 0.88f, 1f, 0.92f)
        if (!sim.dead && !(k == Kind.CORE && sim.ride > 0f)) { val on = sim.back; val s = if (on) "HOLDING" else "LETTING GO"; ui.center(s, ui.big, y + 402f * u, if (on) 0.45f else 1f, if (on) 0.92f else 0.66f, if (on) 1f else 0.25f, 1f, 0.8f) }
        ui.center(if (finger) "You have it" else "Hold anywhere to try it yourself", ui.small, y - 12f * u + 0f, 1f, 1f, 1f, 0.95f, 0.9f)
        val d = 150f * u; if (ui.square(x, ui.bottom + 28f * u, d, 2, page > 0) && page > 0) guide(page - 1); if (ui.square(x + bw - d, ui.bottom + 28f * u, d, 3, page < TALK.size - 1) && page < TALK.size - 1) guide(page + 1); if (ui.secondary(if (kept != null) "Back to your run" else "Done", x + d + 30f * u, ui.bottom + 28f * u, bw - 2 * d - 60f * u, d, "Done")) leaveGuide()
    }

    private fun settings() {
        val u = ui.u; val bw = min(920f * u, ui.w - 110f * u); val x = (ui.w - bw) / 2; val h = 134f * u; var y = ui.top - 250f * u; ui.center("SETTINGS", ui.huge, ui.top - 16f * u, 1f, 0.50f, 0.15f, 1f, 0.9f)
        fun row(t: String, n: String, on: Boolean, f: (Boolean) -> Unit) { if (ui.toggle(t, n, on, x, y - h + 60f * u, bw, h)) { f(!on); save.flush() }; y -= h + 24f * u }
        row("Music", "", save.music) { save.music = it; audio?.musicOn = it }; row("Sounds", "", save.sound) { save.sound = it; audio?.soundOn = it }; row("Vibration", "", save.buzz) { save.buzz = it; if (it) platform.buzz(30, 1f) }; row("Screen shake", "", save.shake) { save.shake = it; fx.shakeOn = it }; row("Show frame rate", "for testing", save.fps) { save.fps = it }
        y -= 4f * u; if (ui.secondary(if (save.known == 0) "Lessons run next time" else "Teach me again", x, y - 60f * u, bw, 120f * u, "Teach")) { save.known = 0; save.told = 0; save.flush() }
        if (ui.secondary(if (copied > 0f) "Copied. Paste it to Claude" else "Copy test report", x, y - 208f * u, bw, 120f * u, "Copy")) { platform.copy(report()); copied = 3f }
        if (ui.primary("DONE", x, max(ui.bottom + 70f * u, y - 410f * u), bw, 160f * u)) go(from); ui.center("Unexplode ${platform.versionName}", ui.small, ui.bottom + 34f * u, 1f, 1f, 1f, 0.8f, 0.8f)
    }
    /** For tests: the middle of the button whose name starts with [word]. */
    fun button(word: String) = ui.find(word)

    companion object {
        private val SCALE = intArrayOf(0, 0, 3, 5, 7, 10, 12, 15, 17, 19, 22, 24, 24, 27, 27, 29, 29, 31, 31, 34, 36)
        val NAMES = arrayOf("TOWER", "WALL", "TRAIN", "ROOF", "ROAD", "CORE")
        /** What each explosion wants from you: the line of the lesson, and what the guide adds. */
        val TALK = arrayOf(
            "Hold to lift the tower back up." to "Let go when there is just enough room. The closer you pass, the more fuel you get back.",
            "This wall has to blow open. Don't hold." to "Hold and it closes again. Hold for a blink just before, to squeeze through a smaller hole.",
            "Pass in front of the train or behind it." to "Hold to pull it back. If it is already past you, don't touch, or it comes back into you.",
            "Fly under the roof before it lands." to "Or let it land and fly over it. Hold to lift it up again.",
            "Pass while the road hangs above you." to "Too early and it hits you going up, too late and it hits you coming down.",
            "Hold long. Shrink the blast and fly under it." to "Bring enough fuel: the mark on the bar shows how much. Then let go, and it all blows up behind you.")
    }
}
