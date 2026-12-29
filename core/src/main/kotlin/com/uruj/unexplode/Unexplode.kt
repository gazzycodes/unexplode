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
    private var from = Mode.TITLE; private var bot: Bot? = null; private var finger = false; private var touched = false
    private var shown = 0f; private var newBest = false; private var passed = false; private var copied = 0f; private var brought = ""; private var broughtFor = 0f; private var hop = 0f; private var wasBest = 0L
    private var lost = 0L; private var stale = false; private var ends = 0f; var topic: Topic? = null; private set
    private var yours = false; private var veil = 0f; private var pull = 0f
    var watch: ((Event) -> Unit)? = null; var drawing = true
    private val design = 0.80f
    private class Pop(val text: String, val f: Int, val c: Int, val life: Float, val size: Float, val seat: Int, /** Above the big word of a lesson. */ val up: Boolean) { var age = 0f }
    private val pops = ArrayList<Pop>(); protected val springing get() = pops.any { it.age < 0.2f }

    override fun create() {
        platform.step("save"); save = Save(); platform.step("shaders"); renderer = Renderer(); fx = Fx(); fx.shakeOn = save.shake
        platform.step("words"); ui = Ui(); guard = FrameGuard(design, if (save.sharp in 40..100) save.sharp / 100f else design)
        platform.step("sound"); audio = try { platform.openAudio()?.let { AudioEngine(it) } } catch (e: Throwable) { Gdx.app.error("Unexplode", "sound", e); null }
        audio?.musicOn = save.music; audio?.soundOn = save.sound; audio?.start(); ui.heard = { audio?.play("tap", 0.7f) }
        title(); lost = platform.graphicsId(); witness = Witness(); born = witness.births; Gdx.input.inputProcessor = Hand(); Gdx.input.setCatchKey(Input.Keys.BACK, true); Gdx.input.setCatchKey(Input.Keys.MENU, true); platform.step("first picture")
        save.opens++; if (save.pace == 90 && save.opens % 10 == 0) save.pace = 0          // now and then the full speed gets another chance
        // the coloured edges came with build 2: whoever knew the towers before gets shown once more, with them
        // build 4 changed what pays and added the ring: one tower with help shows it to whoever learnt the old way
        if (save.told and 128 == 0) { if (save.known != 0) save.told = (save.told and 7.inv()) or 3; save.told = save.told or 128 }
        if (save.told and 64 == 0) { save.known = save.known and 1.inv(); save.told = (save.told and 7.inv()) or 64 }; save.flush(); platform.wantFps(save.pace)
        log("started best=${save.best} runs=${save.runs} rules=1")
    }
    private fun log(s: String) = Gdx.app.log("Unexplode", "GW $s")
    override fun resize(w: Int, h: Int) { if (w < 10 || h < 10 || stale || gone || witness.births != born) return; renderer.resize(w, h, guard.scale); ui.resize(w, h, Gdx.graphics.safeInsetTop, Gdx.graphics.safeInsetBottom); guard.settle() }

    // ---------------------------------------------------------------- runs
    private fun fresh(s: Sim) { sim = s; fx.reset(s); audio?.hush(); acc = 0f; pops.clear(); shown = 0f; passed = false; ends = 0f; finger = false; lesson = null; tellFor = 0f; yours = false; word = 0; line = "" }
    /** The city behind the title flies itself, with calm holds, and nobody dies there. */
    /** What is practised, or nothing in a real run. Practice counts for no record. */
    var practice: Kind? = null; private set; private var waits: Kind? = null
    fun practise(k: Kind) { fresh(Sim(System.nanoTime(), 0, k, 0f, false)); practice = k; frames = 0; played = 0f; slowest = 0f; hz = 0f; told = -1; go(Mode.PLAY); guard.fresh(); audio?.play("go", 0.8f); audio?.fromTheTop(); log("practice $k") }
    private fun title() { practice = null; fresh(Sim(7L + save.runs, 1, null, 0f, false, Street.TITLE)); sim.soft = true; fx.menu = 1f }
    fun begin(seed: Long = System.nanoTime(), level: Float = if (Integer.bitCount(save.known) < 4) 0f else ((save.skill / 100f) * 0.45f - 0.4f).coerceIn(0f, 2.5f)) { practice = null; kept = null; fresh(Sim(seed, 0, null, level)); frames = 0; played = 0f; slowest = 0f; hz = 0f; told = -1; go(Mode.PLAY); guard.fresh(); save.runs++; audio?.play("go", 0.8f); audio?.fromTheTop(); log("run started seed=$seed known=${save.known}") }
    private var frames = 0; private var played = 0f; private var slowest = 0f; private var hz = 0f; private var told = -1
    fun useBot(b: Bot?) { bot = b; if (b == null) finger = false }
    private fun go(m: Mode) { mode = m; since = 0f; quiet = 0f; platform.stayLit(m == Mode.PLAY); ui.forgetTouch(); touched = false }
    fun menu() { kept = null; title(); go(Mode.TITLE) }
    /** The run that waits while you read the guide. */
    private var kept: Sim? = null
    private fun leaveGuide() { val k = kept; kept = null; if (k == null) menu() else { fresh(k); practice = waits; shown = k.score.toFloat(); go(Mode.PAUSE) } }
    /** The guide: a topic, or the list of all of them. */
    fun guide(t: Topic?) {
        if (mode == Mode.PAUSE) { if (practice == null || kept == null) { kept = sim; waits = practice } } else if (mode != Mode.GUIDE && !(mode == Mode.RESULT && practice != null)) kept = null; practice = null; topic = t; fresh(Sim(3L + (t?.ordinal ?: 40), 0, null, 0f, false, t?.kinds ?: Street.TITLE, t?.marks ?: Street.CALM_MARKS)); if (t == null) sim.soft = true
        if (t == Topic.OVER) sim.wind(); veil = 1f; if (mode != Mode.GUIDE) go(Mode.GUIDE); save.told = save.told or 16
    }

    private fun over() {
        save.tally(sim.killer!!.kind, false); save.flush()
        if (practice != null) { wasBest = save.best; newBest = false; save.flush(); log("practice over $practice beaten ${sim.district}"); go(Mode.RESULT); return }
        wasBest = save.best; newBest = sim.score > wasBest && sim.score > 0; if (newBest) save.best = sim.score; save.far = max(save.far, sim.z.toInt()); save.nerve = max(save.nerve, sim.bestNerve); save.cores = max(save.cores, sim.district)
        val k = sim.killer!!; val line = "%.0fs %dm score %d %s%s at %.2f of %.2f fuel %.2f cores %d nerve %d graze %d/%d/%d wide %d alone %d snap %d shard %d level %.1f over %d fps %.0f low %.0f of %.0f sharp %.2f heat %d".format(java.util.Locale.US, sim.time, sim.z.toInt(), sim.score, k.kind.name, if (sim.dry) " dry" else "", k.t, k.at, sim.fuel, sim.district, sim.bestNerve, sim.tiers[0], sim.tiers[1], sim.tiers[2], sim.wides, sim.pasts, sim.snaps, sim.shards, sim.level, sim.overs, frames / max(0.1f, played), 1f / max(0.004f, slowest), hz, guard.scale, platform.heat)
        save.log = (save.log.split("\n").filter { it.isNotEmpty() } + line).takeLast(20).joinToString("\n"); save.sharp = (guard.scale * 100).toInt(); save.skill = (save.skill + (sim.level * 100f - save.skill) * 0.3f).toInt(); if (guard.uneven && save.pace != 90 && platform.has(90)) { save.pace = 90; platform.wantFps(90); log("steady 90") }; save.flush(); log("result $line best=${save.best}"); if (newBest && wasBest > 0L) audio?.play("best", 0.8f); go(Mode.RESULT)
    }
    /** What a tester can paste into the chat: the phone and the last runs. Nothing leaves the phone by itself. */
    private fun report() = "Unexplode ${platform.versionName}\n${platform.device}, ${renderer.outW}x${renderer.outH}, screen ${platform.paces} Hz${if (save.pace > 0) ", steady ${save.pace}" else ""}\nbest ${save.best}, runs ${save.runs}, farthest ${save.far} m, cores ${save.cores}, nerve ${save.nerve}, lessons ${save.known}, skill ${save.skill}\n${save.log}"
    private fun buzz(ms: Int, k: Float) { if (save.buzz && drawing && mode == Mode.PLAY) platform.buzz(ms, k) }

    private inner class Hand : InputAdapter() {
        override fun touchDown(x: Int, y: Int, p: Int, b: Int): Boolean {
            quiet = 0f; wakeUp(); val fy = Gdx.graphics.height - y.toFloat(); if (p > 0 && touched) return true
            // a finger on a button is for the button; anywhere else it holds time, also on the title, where it only plays with the city
            if (ui.covers(x.toFloat(), fy) || mode == Mode.PAUSE || mode == Mode.SETTINGS || mode == Mode.RESULT) ui.touchDown(x.toFloat(), fy) else { finger = true; touched = true; if (mode == Mode.PLAY && sim.over > 0f && save.smash < 4) { save.smash++; say("No need to hold. You smash through it all.", 1.8f) } }
            return true
        }
        override fun touchUp(x: Int, y: Int, p: Int, b: Int): Boolean { wakeUp(); if (touched) { finger = false; touched = false } else ui.touchUp(x.toFloat(), Gdx.graphics.height - y.toFloat()); return true }
        override fun touchCancelled(x: Int, y: Int, p: Int, b: Int): Boolean { finger = false; touched = false; ui.forgetTouch(); return true }
        override fun keyDown(k: Int): Boolean { quiet = 0f; wakeUp(); when (k) { Input.Keys.BACK, Input.Keys.ESCAPE -> back(); Input.Keys.SPACE -> finger = true; else -> return false }; return true }
        override fun keyUp(k: Int): Boolean { if (k == Input.Keys.SPACE) finger = false; return true }
    }
    private fun back() { when (mode) { Mode.PLAY -> if (!sim.dead) hold(); Mode.PAUSE, Mode.RESULT -> menu(); Mode.GUIDE -> if (topic != null) guide(null) else leaveGuide(); Mode.SETTINGS -> go(from); Mode.TITLE -> Gdx.app.exit() } }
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
        // in overdrive the finger does nothing, so nothing is asked and nothing waits: the lesson comes with the next danger of this kind
        if (sim.over > 0f) { lesson = null; ringing = false; shut = false; pulled = null; return 1f }
        if (sim.armed != null) { press = 2; tell = "LET GO!"; tellFor = 0.2f; return 0.25f }
        // a shard has to be seen flying past before anyone believes that it can be had
        val gift = sim.prize(); if (gift != null && help(Kind.SHARD) > 0 && (sim.foe == null || sim.foeAir > 0.3f) && (!sim.back || pulled === gift)) { lesson = Kind.SHARD; val s = (gift.z - sim.z) / sim.v; val mine = sim.foresee(gift, 9f, 9f) < -0.4f
            if (sim.back) { if (mine) { press = 2; return 0.08f }; return 0.7f }; if (mine) return 0.8f; if (gift.t > gift.at + 0.12f && s > 0.25f && sim.wait(gift) < 1.2f) { sim.gift(0.5f); pulled = gift; press = 1; return 0.03f }; return if (s > 0.25f) 0.6f else 1f }
        val h = sim.next() ?: return 1f; val end = sim.end; val fresh = { k: Kind -> help(k) > 0 }
        // the end of a district is one thing, even when it begins with others
        if (h.boss && end != null && end.kind == Kind.VOID && fresh(Kind.VOID)) { lesson = Kind.VOID; if (h.live && fresh(h.kind).not()) return if (h.kind == Kind.VOID && sim.back) { press = 2; 0.15f } else 0.75f }
        else if (!fresh(h.kind) && !(h.kind == Kind.TOWER && save.told and 7 != 7)) {
            // the ring: once holding itself is understood, letting go right on time is the next thing to learn
            val f = sim.foe; if (save.snaps < 3 && f != null && sim.back && !h.boss && practice.let { it == null || it == Kind.TOWER } && !f.snap && f.safeFor < Tuning.snap(sim.level)) { ringing = true; if (sim.need <= 0f && sim.foeAir >= 0f && sim.foresee(h, 9f, 9f) >= 0f) { press = 2; return if (save.snaps == 0) 0.05f else 0.2f }; if (sim.need < 0.6f) return if (save.snaps == 0) 0.35f else 0.6f }; if (lesson != null) lesson = null; shut = false; if (ringing && !sim.back) ringing = false; return 1f }
        if (!h.live) { if (h.trig + sim.v * 0.35f > h.z - sim.z && lesson != h.kind) lesson = h.kind; return 1f }
        if (h.kind == Kind.CORE && lesson == Kind.CORE && h.t < 0.05f) sim.gift(0.75f) else if (sim.fuel < 0.15f) sim.gift(0.4f)
        if (lesson != Kind.VOID) lesson = h.kind; val s = (h.z - h.half - sim.z) / sim.v; if (s < 0f) return 1f
        // crystals have to be seen closing before anyone believes it
        if (h.kind == Kind.TEETH) { if (h.t > 0.75f) shut = true; if (!shut) { if (s > 1.5f) return 0.9f; if (s < 0.75f) return 0.6f; if (!sim.back) { if (sim.fuel < 0.3f) sim.gift(0.4f); press = 1; return 0.03f }; return 0.75f }; if (sim.back) { press = 2; return 0.07f }; return 0.6f }
        val free = if (h.kind == Kind.AVENUE) sim.hazards.filter { it.kind == Kind.AVENUE && !it.done }.minOf { sim.foresee(it, 9f, 9f) } else sim.foresee(h, 9f, 9f); val want = when (h.kind) { Kind.CORE, Kind.AVENUE -> 1.0f; Kind.BRIDGE -> 0.6f; else -> 1.8f }
        if (sim.back) { if (free > want && h.kind != Kind.BRIDGE || h.kind == Kind.BRIDGE) { press = 2; return if (h.kind == Kind.CORE) 0.35f else 0.10f }; return if (h.kind == Kind.CORE) 1f else 0.65f }
        // the later you have to decide, the more you see of it: so first let it go off
        val ripe = if (h.kind.falls) h.at * 0.66f else if (h.kind == Kind.CORE) 0.9f else 0.55f
        if (free < 0.5f && h.t > ripe * 0.6f) { if (h.t > ripe) { if (!sim.savable(h)) return 1f; press = 1; return 0.03f }; return 0.5f }
        return if (s < 0.9f) 0.45f else 0.7f
    }
    private var shut = false; private var ringing = false; private var pulled: Hazard? = null
    /** How much help a kind gets: 2 the full lesson, with time standing still; 1 only the words. The ends of a district are helped until they have been beaten three times, and whatever ends two runs in a row is explained again. */
    private fun help(k: Kind) = if (save.known and (1 shl k.ordinal) == 0 || save.lost(k) >= 2) 2 else if (k.asks && save.won(k) < 3) (if (save.won(k) == 0) 2 else 1) else 0
    /** The big word of a lesson: 1 HOLD, 2 LET GO. It stands until it is really time for another one, whatever the finger does in between, so it never flickers. */
    private var word = 0; private var wordAge = 0f; private var idle = 0f; private var grip = false; private var gripAge = 0f; private var other = 0f
    /** The line of a lesson, or a remark. Every line stays long enough to be read. */
    private var line = ""; private var lineAge = 0f; private var hush = 0f
    private fun prompt(dt: Float) {
        wordAge += dt; lineAge += dt; gripAge += dt; if (mode != Mode.PLAY) return; if (sim.dead) { word = 0; line = ""; return }
        if (sim.over > 0f && word > 0) { word = 0; wordAge = 0f; idle = 0f; line = ""; lineAge = 0f }
        val h = sim.next(); val hit = h != null && h.live && sim.foresee(h, 9f, 9f) < 0.5f
        val w = if (press > 0) press else if (word == 1 && lesson != null && (sim.back || hit)) 1 else 0
        // what was just said about the last thing may be read first: time stands almost still anyway
        idle = if (w == 0) idle + dt else 0f; if (w != word && (w == 0 && wordAge > 0.6f && gripAge > 0.5f && idle > (if (word == 2 && !sim.back) 0.1f else 0.2f) || w > 0 && (word > 0 && wordAge > 0.45f && gripAge > 0.45f || word == 0 && pops.none { it.seat < 3 && it.age < 0.45f }))) { word = w; wordAge = 0f; grip = sim.back; gripAge = 0f; other = 0f; if (w > 0) pops.removeAll { it.seat < 3 && !it.up } }
        // which of the two HOLD words it is follows the finger, but not every quick tap: a word has to stay long enough to be read
        if (word != 1 || sim.back == grip) other = 0f else { other += dt; if (other > (if (grip) 0.12f else 0.3f) && gripAge > 0.5f) { grip = sim.back; gripAge = 0f; other = 0f } }
        val l = lesson; val t = if (l != null) TALK[l.ordinal] else if (ringing) "Let go right as the ring closes." else if (tellFor > 0f && sim.armed == null) tell else ""; hush = if (t.isEmpty()) hush + dt else 0f; if (t != line && (line.isEmpty() || lineAge > 1.0f && (t.isNotEmpty() || hush > 0.25f))) { line = t; lineAge = 0f }
    }
    private fun say(t: String, secs: Float) { tell = t; tellFor = secs }
    private fun learnt(h: Hazard, own: Boolean = true) { if (!own && h.kind != Kind.BRIDGE && !h.kind.defiant) return; save.tally(h.kind, true); val was = save.known; if (h.kind == Kind.TOWER) { val n = save.told and 7; if (n < 7) save.told = (save.told and 7.inv()) or (n * 2 + 1) }; save.known = save.known or (1 shl h.kind.ordinal); lesson = null; if (save.known != was) save.flush() }

    // ---------------------------------------------------------------- the clock
    override fun render() {
        if (stale || witness.births != born) { rebuild(); if (stale || gone) return }
        val real = Gdx.graphics.deltaTime
        if (guard.frame(real, platform.refresh, mode == Mode.PLAY && !sim.dead, sim.back, platform.heat >= 3)) { renderer.resize(Gdx.graphics.width, Gdx.graphics.height, guard.scale); if (guard.capped) platform.wantFps(60) else platform.wantFps(save.pace); log("sharpness ${guard.scale} capped=${guard.capped} fps=${guard.fps}") }
        if (mode == Mode.PLAY && !sim.dead && real < 0.25f) { frames++; played += real; if (played > 1f) { late[lateAt++ % late.size] = real; slowest = max(slowest * 0.9995f, late.average().toFloat()) }; hz = max(hz, platform.refresh) }
        frame(real); if (opened < 3 && ++opened == 3) platform.step("")
    }

    /** The slowest third of a second of a run says more about how it felt than the average. */
    /** Tests add to the score that is shown, to see whether a long number still fits. */
    var more = 0L
    private val late = FloatArray(30); private var lateAt = 0
    fun frame(real: Float) {
        val dt = min(real, 0.05f); frameDt = dt; clock += dt; since += dt; quiet += dt; broughtFor -= dt; copied -= dt; hop *= exp(-dt * 9f); tellFor -= dt; val back0 = mode == Mode.TITLE || mode == Mode.SETTINGS && from == Mode.TITLE; val demo = back0 || mode == Mode.GUIDE; val moving = mode == Mode.PLAY || demo || mode == Mode.RESULT
        fx.menu += ((if (back0) 1f else 0f) - fx.menu) * (1f - exp(-dt * 4.5f)); var world = 0f; var step = dt; fx.raise += ((if (mode == Mode.GUIDE) 1f else 0f) - fx.raise) * (1f - exp(-dt * 6f))
        if (moving && !sim.dead) {
            sim.lessonSlow = if (mode == Mode.PLAY) teach(dt).let { t -> val n = sim.next(); if (n != null && t < 0.55f && sim.armed == null && help(lesson ?: n.kind) == 1) 0.55f else t } else 1f; prompt(dt); acc += dt; var n = 0
            while (acc >= Tuning.DT && n++ < 12) {
                acc -= Tuning.DT; val b = bot; sim.press(if (demo) showing() else if (b != null && mode == Mode.PLAY) b.finger(sim) else finger); sim.step(); for (e in sim.events) hear(e); sim.events.clear(); if (sim.dead) break
            }
            if (acc > Tuning.DT) acc = 0f; world = sim.w; step = dt * sim.slow * sim.lessonSlow
        } else if (moving) {
            prompt(dt)
            // the end: for a moment all of it hangs in the air, then the whole street runs back to where it was whole
            ends += dt; val hang = if (mode == Mode.RESULT) 0f else 0.85f; world = if (ends < 0.85f || mode != Mode.RESULT && !demo) 0.16f else if (sim.z > sim.fromZ + 5f) -2.4f * min(1f, (ends - hang) * 2f) else -0.4f
            if (mode == Mode.RESULT) { world = -2.6f * min(1f, since * 1.6f) * (if (since > 2.6f) max(0.10f, 1f - (since - 2.6f)) else 1f); if (sim.z <= sim.fromZ + 3f) world = min(-0.10f, world * 0.05f) }
            sim.drift(dt, world, if (world > 0f) 0.05f else 0.75f * world / 1.0f)
            if (mode == Mode.PLAY && ends > 0.85f) over() else if (demo && ends > 1.0f) { again { if (mode == Mode.GUIDE) guide(topic) else { title(); veil = 1f } } }
        }
        if (demo && sim.dead) veil = max(veil, ((ends - 0.65f) / 0.35f).coerceIn(0f, 1f)) else veil = max(0f, veil - dt * 3.2f); pull += ((if (finger) 1f else 0f) - pull) * (1f - exp(-dt * 6f))
        if (mode == Mode.GUIDE && topic == Topic.OVER) { spent = if (sim.overs > 0 && sim.over <= 0f) spent + dt else 0f; if (spent > 0.8f) veil = max(veil, (spent - 0.8f) / 0.3f); if (spent > 1.1f) again { guide(topic) } }
        if (moving) fx.update(sim, dt, step, world)
        audio?.let { a -> a.volume = if (back0) 0.5f else if (mode == Mode.PAUSE || mode == Mode.SETTINGS) 0.55f else 1f; a.clear = if (mode == Mode.PAUSE || mode == Mode.SETTINGS) 0.3f else if (sim.dead) 0.45f else 1f
            a.flow = if (mode == Mode.PAUSE || mode == Mode.SETTINGS && from == Mode.PAUSE) 0f else if (sim.dead) (if (mode == Mode.RESULT) max(-1.4f, world).let { if (it > -0.3f) 0.7f else it } else 0.25f) else sim.w * (0.35f + 0.65f * min(1f, sim.slow * sim.lessonSlow + 0.1f))
            a.heat = if (mode == Mode.PLAY) min(1f, 0.30f + 0.075f * sim.nerve + 0.08f * sim.district) else if (mode == Mode.RESULT) 0.10f else 0.32f; a.hum = if (moving && sim.back && !sim.dead) 1f else 0f; a.pitch = 1f + 0.9f * (1f - sim.fuel) * (1f - sim.fuel); a.wind = if (mode == Mode.PLAY && !sim.dead) 0.35f + 0.6f * min(1f, sim.ride) else 0.1f }
        val i = pops.iterator(); while (i.hasNext()) { val p = i.next(); p.age += dt; if (p.age > p.life) i.remove() }
        val was = shown.toLong(); shown += (sim.score - shown) * (1f - exp(-dt * 12f)); if (sim.score - shown < 0.6f) shown = sim.score.toFloat(); if (shown.toLong() > was + 3) hop = max(hop, 0.6f)
        if (drawing) renderer.draw(sim, fx, if (mode == Mode.PAUSE) 0.35f else if (mode == Mode.SETTINGS) 0.22f else if (mode == Mode.RESULT) 1f - 0.45f * min(1f, since * 2f) else 1f)
        ui.begin(); if (veil > 0.01f && (mode == Mode.GUIDE || back0)) ui.panel(0f, 0f, ui.w, ui.h, 0f, 0.02f, 0.02f, 0.05f, veil * veil * (3f - 2f * veil)); screens(); if (drawing || ui.audit) ui.flush(); ui.endTouches(); ui.map()?.let { log("buttons $it") }
        val still = (mode == Mode.PAUSE || mode == Mode.SETTINGS) && quiet > 1.2f || mode == Mode.RESULT && since > 9f && quiet > 6f || (mode == Mode.TITLE || mode == Mode.GUIDE) && quiet > 60f
        if (still && Gdx.graphics.isContinuousRendering && bot == null) { Gdx.graphics.isContinuousRendering = false; audio?.flow = 0f; audio?.heat = -1f }
    }

    private var spent = 0f; private var let = 0
    /** A show begins again. A finger that is down stays down. */
    private fun again(f: () -> Unit) { val held = finger; val mine = yours && let < 180; f(); finger = held; yours = held || mine }
    /** Who flies while the city shows itself: its own calm finger, or yours. Yours keeps it until everything it touched is behind you. */
    private fun showing(): Boolean { if (finger) { yours = true; let = 0 } else if (yours && let++ > 180 && sim.quiet) yours = false; return if (yours) finger else sim.shows }
    private fun pop(t: String, f: Int, c: Int, life: Float = 0.8f, size: Float = 1f, seat: Int = 0) { if (mode != Mode.PLAY && !(mode == Mode.GUIDE && topic != null)) return; /* whatever stands here was said a moment ago and may be read first */ if (seat < 3 && pops.any { it.seat == seat && it.age < 0.42f }) return; pops.removeAll { it.seat == seat }; pops += Pop(t, f, c, life, size, seat, word > 0) }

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
                    Kind.TEETH -> a?.play("teeth", 0.7f * loud); Kind.FAN -> a?.blast("fan", 0.9f * loud, ((h.seed shr 3) and 3) - 1.5f, 0f); Kind.VOID -> a?.play("void", 0.8f * loud)
                    Kind.SHARD -> a?.play("ting", 0.35f * loud, 12f, h.side * 0.6f)
                    Kind.AVENUE -> { a?.blast(if (h.seed and 1 == 0) "blow1" else "blow2", 0.7f * loud, ((h.seed shr 3) and 3) - 2.5f, pan); a?.blast("strike", 0.9f * loud, -2f, -pan, h.at * 0.95f) }
                }
                buzz(18, 0.45f) }
            Ev.HOLD -> { a?.play("hold", 0.45f * loud); buzz(10, 0.3f) }
            Ev.LET -> { a?.play("release", min(1f, 0.45f + e.k * 0.6f) * loud, -min(3f, e.k * 3f)); buzz(14, 0.35f + 0.4f * min(1f, e.k)) }
            Ev.DRY -> { a?.play("dry", 0.8f); pop("NO FUEL", 1, 0xFF4030, 0.9f, 1f, 1); buzz(40, 0.7f) }
            Ev.LOW -> if (mode == Mode.PLAY) { a?.play("low", 0.5f); if (save.told and 8 == 0) say("Low fuel. Graze things to refill.", 2.4f) }
            Ev.GRAZE -> { val t = h!!.grade; a?.play("graze$t", (1f - 0.25f * t) * loud, 0f, -h.side * 0.3f); if (t < 2) a?.play("ting", 0.5f * loud, SCALE[min(SCALE.size - 1, sim.nerve)].toFloat()); buzz(if (t == 0) 60 else if (t == 1) 30 else 12, if (t == 0) 1f else 0.6f)
                if (!h.snap) pop(when (t) { 0 -> "INSANE"; 1 -> "CLOSE"; else -> "NEAR" }, if (t == 0) 2 else 1, when (t) { 0 -> 0x7CF3FF; 1 -> 0xFFE2A8; else -> 0xC9B8B0 }, if (t == 0) 0.9f else 0.65f, if (t == 0) 1f else if (t == 1) 1f else 0.72f); pop("${Topic.of(h.kind).label.uppercase()} +${num(e.n.toLong())}", 0, 0xFFFFFF, 0.8f, 1f, if (h.snap) 0 else 2)
                if (mode == Mode.PLAY) { learnt(h); if (save.told and 8 == 0 && t < 2 && !h.snap) { save.told = save.told or 8; say("Close calls refill your fuel.", 2.6f) }; if (!passed && practice == null && save.best > 0 && sim.score > save.best) { passed = true; pop("NEW BEST", 2, 0xFFD060, 1.6f, 0.8f, 3); a?.play("best", 0.6f) } } }
            Ev.SNAP -> { a?.play("graze0", 0.8f * loud, 3f); a?.play("ting", 0.7f * loud, SCALE[min(SCALE.size - 1, sim.nerve + 2)].toFloat()); a?.play("release", 0.9f * loud, 5f); buzz(70, 1f); pop("SNAP", 2, 0xFFD060, 0.7f, 0.8f); pop("+${num(e.n.toLong())}", 0, 0xFFF0C0, 0.65f, 1f, 2); if (mode == Mode.PLAY && save.snaps < 99) save.snaps++ }
            Ev.SHARD -> { a?.play("full", 0.6f * loud, 5f); a?.play("ting", 0.8f * loud, SCALE[min(SCALE.size - 1, sim.nerve + 3)].toFloat()); buzz(50, 0.9f); pop("SHARD", 1, 0x7CF3FF, 0.8f, 1f); pop("+${num(e.n.toLong())}", 0, 0xD8FAFF, 0.75f, 1f, 2); if (mode == Mode.PLAY) learnt(h!!) }
            Ev.PAST -> if (mode == Mode.PLAY) { learnt(h!!, false); if (save.told and 256 == 0 && lesson == null && h.minGap < 5f) { save.told = save.told or 256; say("You didn't hold for that, so it pays nothing.", 2.8f) } }
            Ev.WIDE -> { a?.play("wide", 0.4f * loud); pop("${kotlin.math.ceil(e.k).toInt()} m too far", 0, 0xB4AAB8, 0.8f, 1f); if (mode == Mode.PLAY) learnt(h!!) }
            Ev.CORE -> if (mode == Mode.PLAY) learnt(h!!)
            Ev.BOOM -> { a?.play("mega", 1f * loud); a?.play("best", 0.5f * loud); pop("UNEXPLODED", 2, 0xFFFFFF, 1.9f, 0.82f, 3); pop(if (practice != null) "BEATEN ${sim.district} TIMES".let { if (sim.district == 1) "BEATEN ONCE" else it } else "+${num(e.n.toLong())}   DISTRICT ${sim.district + 1}", 1, 0xFFD9A0, 1.9f, 0.8f, 4); buzz(220, 1f) }
            Ev.READY -> { a?.play("full", 0.7f * loud); buzz(40, 0.8f) }
            Ev.OVER -> { sim.lessonSlow = 1f; press = 0; word = 0; line = ""; lineAge = 0f; a?.play("over", 0.9f * loud); a?.play("mega", 0.5f * loud); pop("UNSTOPPABLE", 2, 0xFFD060, 1.7f, 0.82f, 3); buzz(160, 1f); if (mode == Mode.PLAY && save.told and 32 == 0) { save.told = save.told or 32; say("Overdrive! You smash through everything.", 3f) } }
            Ev.SMASH -> { a?.play("smash", 0.85f * loud, (sim.smashed % 5) - 2f, -h!!.side * 0.3f); pop("+${num(e.n.toLong())}", 1, 0xFFE2A8, 0.55f, 1f); buzz(45, 1f) }
            Ev.CALM -> { a?.play("release", 1f * loud); buzz(60, 0.8f); if (mode == Mode.PLAY && save.smash in 0..5 && sim.overs <= 1) say("Overdrive is over. Hold again.", 1.8f) }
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
                if (ui.secondary("Start over", x, y, bw, 128f * u)) practice.let { if (it != null) practise(it) else begin() }; y -= 164f * u; if (ui.secondary("Guide", x, y, bw, 128f * u)) guide(null); y -= 164f * u; if (ui.secondary("Settings", x, y, bw, 128f * u)) { from = Mode.PAUSE; go(Mode.SETTINGS) }; y -= 164f * u; if (ui.secondary("Main menu", x, y, bw, 128f * u)) menu() }
        }
        if (save.fps) ui.text("${guard.fps.toInt()} fps  worst ${guard.worst.toInt()} ms  ${(guard.scale * 100).toInt()}% sharp", ui.small, 0f, ui.top - 4f * u, ui.w * 0.98f, Align.left, 1f, 1f, 1f, 0.9f, 0.7f)
    }

    /** How far apart the name is, [t] seconds after the screen opened: whole for most of the time, one blast, a moment in the air, and one smooth way back. */
    private fun apart(t: Float): Float { val c = t % 9f - 2.8f; return if (c < 0f) 0f else if (c < 1.3f) 0.88f * (1f - exp(-c * 7f)) + 0.12f * c / 1.3f else if (c < 2.3f) { val x = 2.3f - c; x * x * (3f - 2f * x) } else 0f }
    /** The name does what the game does: it blows apart, hangs, and is pulled together again. Your finger pulls it too. Every letter has air of its own, so none ever covers another. */
    private fun name(y: Float) {
        val u = ui.u; val f = ui.title; val wide = ui.w - 90f * u; var whole = 0f; for (ch in "EXPLODE") whole += ui.width(ch.toString(), f); val sc = min(wide / whole, 1.05f); val cap = f.capHeight * sc; val row = 205f * u * sc; val air = row - cap
        val floor = ui.h * 0.185f + 290f * u + 70f * u; val drop = min(330f * u, y - row - cap - floor).coerceAtLeast(0f); val lift = min(150f * u, ui.top - 16f * u - y).coerceAtLeast(0f); var i = 0
        for ((line, w) in listOf("UN", "EXPLODE").withIndex()) { var x = if (line == 0) (ui.w - whole * sc) / 2 else (ui.w - whole * sc) / 2
            for (ch in w) { val k = apart(since - 0.02f * ((i * 4) % 9)) * (1f - pull); val cw = ui.width(ch.toString(), f) * sc; val small = 1f - k * SHRINK[i]; val hot = line == 1; val lit = k * 0.8f
                // within its own width it may drift sideways by what it gave up in size, and up or down as far as nobody else flies
                val dx = cw * (1f - small) * (0.5f + 0.42f * SIDE[i]) + (if (i == 1) k * wide * 0.30f else 0f); val dy = if (line == 0) lift * k * RISE[i] else if (RISE[i] > 0f) air * 0.7f * k * RISE[i] else drop * k * RISE[i]; val top = y - line * row - cap * (1f - small) / 2 + dy
                ui.text(ch.toString(), f, x + dx, top, cw, Align.left, if (hot) 1f else 0.45f + 0.3f * lit, if (hot) 0.44f + 0.35f * lit else 0.90f, if (hot) 0.12f + 0.3f * lit else 1f, 1f, sc * small); x += cw; i++ }
        }
    }
    private fun titleScreen() {
        val u = ui.u; name(ui.h * 0.88f); val bw = ui.w - 160f * u; val x = 80f * u; val y = ui.h * 0.185f
        if (ui.primary("PLAY", x, y, bw, 200f * u, 0.5f + 0.5f * sin(clock * 3.2f))) begin()
        if (save.best > 0) ui.center("BEST ${num(save.best)}", ui.mid, y + 290f * u, 1f, 0.93f, 0.84f) else ui.center("Hold to run the blast backwards", ui.mid, y + 290f * u, 1f, 0.93f, 0.84f, 1f, fit("Hold to run the blast backwards", ui.mid, ui.w - 80f * u))
        val half = (bw - 32f * u) / 2; if (ui.secondary("Guide", x, y - 172f * u, half, 132f * u)) guide(null); if (ui.secondary("Settings", x + half + 32f * u, y - 172f * u, half, 132f * u, "settings")) { from = Mode.TITLE; go(Mode.SETTINGS) }
    }

    /** Fuel: a wide bar at the foot of the screen, with a mark for what the core asks. */
    private var mark = 0f; private var markOf: Hazard? = null; private var frameDt = 0f
    private fun gauge(y: Float, w: Float, h: Float) {
        val u = ui.u; val x = (ui.w - w) / 2; val f = sim.fuel; val bad = f < 0.22f; val beat = if (bad) 0.5f + 0.5f * sin(clock * 18f) else 0f; val c = if (sim.back) 0xFF8A2A else if (bad) 0xFF3020 else 0x54D8FF
        if (has(Sign.FUEL)) { ui.plate(x - 7f * u, y - 7f * u, w + 14f * u, h + 14f * u, 0x080B16, 0.72f, if (bad) 0xFF5A40 else 0xFFFFFF, if (bad) 0.4f + 0.6f * beat else 0.35f, 3f * u); if (f > 0.01f) ui.plate(x, y, max(h, w * f), h, c, 1f, 0xFFFFFF, 0.85f, 2f * u, (8f + 16f * fx.glow) * u, 1f); ui.part("fuel", x, y, w, h); ui.text("FUEL", ui.small, x + 26f * u, y + h / 2 + ui.small.capHeight * 0.4f, 300f * u, Align.left, if (f > 0.25f) 0.02f else 1f, if (f > 0.25f) 0.05f else 0.85f, if (f > 0.25f) 0.10f else 0.8f, 0.9f, 0.8f) }
        // close calls fill the line above it; when that is full, nothing can stop you
        val d = if (sim.over > 0f) sim.over / Tuning.OVER else sim.drive; val ready = sim.over > 0f || sim.drive >= 1f; val dy = y + h + 16f * u; val dh = 16f * u; val glow = if (ready) 0.7f + 0.3f * sin(clock * 20f) else 0.75f
        if (has(Sign.DRIVE)) { ui.panel(x, dy, w, dh, 5f * u, 0.03f, 0.04f, 0.09f, 0.7f, 1f, 0.85f, 0.45f, 0.35f, 2f * u); if (d > 0.01f) ui.panel(x, dy, w * min(1f, d), dh, 5f * u, 1f * glow, 0.74f * glow, 0.12f * glow, 1f, glow = (if (ready) 22f else 7f) * u); ui.part("drive", x, dy, w, dh) }
        val core = sim.end?.takeIf { it.kind == Kind.CORE }; if (has(Sign.CORE_MARK) && core != null && (core.z - sim.z < sim.v * 9f || mode == Mode.GUIDE)) { val q0 = if (core.live) min(0.97f, sim.cost(core)) else min(0.95f, (max(0f, (core.trig / sim.v - core.at) / (1f + Tuning.BACK)) + 0.12f) * sim.burn); if (markOf !== core) { markOf = core; mark = q0 } else mark += (q0 - mark) * (1f - exp(-frameDt * 7f)); val q = mark; val ok = f >= q; ui.panel(x + w * q - 3f * u, y - 12f * u, 6f * u, h + 24f * u, 2f * u, 1f, if (ok) 1f else 0.8f, if (ok) 1f else 0.3f, 1f); ui.text("CORE", ui.small, x + w * q - 100f * u, dy + dh + 44f * u, 200f * u, Align.center, 1f, if (ok) 1f else 0.8f, if (ok) 1f else 0.3f, 1f, 0.75f) }
    }
    /** Is this part of the play screen on show? In a run all of it, in the guide what the topic is about. */
    private fun has(s: Sign) = mode == Mode.PLAY || topic?.signs?.contains(s) == true
    /** Score and chain. */
    private fun scoreLine(y0: Float, d: Float) {
        val u = ui.u; val d = 118f * u; val m = 1 + sim.nerve; val pts = if (practice != null && has(Sign.PRACTICE)) "PRACTICE" else num(shown.toLong() + more); val chain = if (m > 1) 215f * u else 0f; val s0 = min(0.86f, (ui.w - d - 160f * u - chain) / (ui.width(pts, ui.huge) + 1f))
        if (has(Sign.SCORE)) ui.text(pts, ui.huge, 44f * u, y0, ui.w, Align.left, 1f, 1f, 1f, 1f, s0 * (1f + 0.05f * hop))
        if (has(Sign.CHAIN) && m > 1) { val k = 0.92f * (1f + 0.12f * fx.glow.coerceAtMost(1f)); ui.text("x$m", ui.big, 44f * u + ui.width(pts, ui.huge) * s0 * 1.05f + 22f * u, y0 - ui.huge.capHeight * s0 + ui.big.capHeight * k, chain, Align.left, 1f, max(0.62f, 0.92f - 0.015f * m), max(0.12f, 0.50f - 0.02f * m), 1f, k) }
    }
    /** How far it is to the end of the district. */
    private fun wayLine(y: Float) {
        val u = ui.u; val end = sim.end ?: return; if (has(Sign.WAY)) { val w = ui.w - 2 * 46f * u; val q = ((sim.z - sim.fromZ) / (end.z - sim.fromZ)).coerceIn(0f, 1f); val v = end.kind == Kind.VOID; ui.panel(46f * u, y, w, 7f * u, 4f * u, 1f, 1f, 1f, 0.25f); ui.panel(46f * u, y, w * q, 7f * u, 4f * u, if (v) 0.7f else 1f, if (v) 0.2f else 0.55f, if (v) 1f else 0.2f, 1f); ui.panel(46f * u + w - 26f * u, y - 9f * u, 26f * u, 26f * u, 13f * u, if (v) 0.8f else 1f, if (v) 0.3f else 0.75f, if (v) 1f else 0.35f, 1f, glow = 10f * u); ui.part("way", 46f * u, y - 9f * u, w, 26f * u) }
    }
    private fun shows(p: Pop) = mode == Mode.PLAY || if (p.seat >= 3) (if (topic == Topic.OVER) p.seat == 3 else topic == Topic.DISTRICT || topic?.about?.ends == true) else topic?.signs?.any { it == Sign.GRADE || it == Sign.CHAIN || it == Sign.SCORE || it == Sign.EDGE || it == Sign.FUEL || it == Sign.RING } == true || topic?.about == Kind.SHARD
    /** The big words: how close it was at [low], what happened at [high]. */
    private fun words(low: Float, high: Float) {
        val u = ui.u
        for (p in pops) { if (!shows(p)) continue; val q = p.age / p.life; val a = min(1f, (1f - q) * 4f); val f = when (p.f) { 0 -> ui.mid; 1 -> ui.big; else -> ui.huge }; val most = (ui.w - 60f * u) / (ui.width(p.text, f) + 1f); val s = min(p.size * (1f + 0.6f * exp(-p.age * 17f)), most); val grown = f.capHeight * (s - min(p.size, most)) * (if (p.seat < 2) 1f else 0.5f); /* it springs in from its foot, away from the points under it */ val y = grown + when (p.seat) { 0, 1 -> low + (if (p.up) 330f * u else 0f); 2 -> low - 165f * u + (if (p.up) 330f * u else 0f); 3 -> high; else -> high - 150f * u } + (if (p.seat < 3) 26f * u * q else 0f); ui.center(p.text, f, y, r(p.c), g(p.c), b(p.c), a, s) }
    }
    private fun hud() {
        // from the top: score and chain, how far it is to the end, the lesson, the big words. Each has its own height, so none ever stands on another
        val u = ui.u; val d = 118f * u; scoreLine(ui.top - 6f * u, d); wayLine(ui.top - 160f * u)
        // the end is announced, so there is something to be afraid of
        val end = sim.end; if (end != null && told != sim.district && !sim.dead && sim.gate - sim.z < sim.v * 3.6f && sim.over <= 0f) { told = sim.district; pop(ENDS[end.kind]!!.first, 2, if (end.kind == Kind.VOID) 0xF0C8FF else 0xFFFFFF, 1.8f, 0.82f, 3); audio?.play("ahead", 0.8f) }
        if (!sim.dead) gauge(ui.bottom + 40f * u, ui.w - 200f * u, 62f * u)
        words(max(ui.h * 0.225f, ui.bottom + 420f * u), ui.top - 350f * u)
        if (!sim.dead && has(Sign.PAUSE) && ui.square(ui.w - d - 40f * u, ui.top - d - 10f * u, d, 0)) hold()
        if (sim.dead) return
        // the lesson speaks in the middle of the road, where you are looking anyway
        val y1 = max(ui.h * 0.185f, ui.bottom + 300f * u)
        if (word > 0) { val on = word == 1; val asks = on != sim.back; val big = if (!on) "LET GO" else if (grip) "KEEP HOLDING" else "HOLD"; ui.center(big, ui.huge, y1 + 40f * u, if (on) 0.45f else 1f, if (on) 0.92f else 0.62f, if (on) 1f else 0.2f, 1f, min(1.12f, (ui.w - 90f * u) / (ui.width(big, ui.huge) * 1.05f + 1f)) + (if (asks) 0.05f * sin(clock * 9f) else 0f)) }
        if (line.isNotEmpty()) { val s = fit(line, ui.mid, ui.w - 150f * u); val w = ui.width(line, ui.mid) * s + 70f * u; val y = ui.top - 296f * u; ui.panel((ui.w - w) / 2, y, w, 104f * u, 14f * u, 0.03f, 0.04f, 0.09f, 0.72f); ui.part("lesson", (ui.w - w) / 2, y, w, 104f * u); ui.center(line, ui.mid, y + 52f * u + ui.mid.capHeight * s / 2, 1f, 0.95f, 0.88f, 1f, s) }
    }

    /** Why it ended, in words that say what to do next time. */
    private fun why(): Pair<String, String> {
        val h = sim.killer!!; val f = sim.fault; val late = "You pressed too late."; val soon = "You let go too soon."; val never = "You didn't hold."
        if (sim.dry) return "OUT OF FUEL" to (if (h.kind == Kind.CORE) "The core needs more. The white mark shows how much." else if (sim.wides > 1) "${sim.wides} times you were too far to be paid. Look for gold." else "Close calls refill it. Look for gold edges.")
        return when (h.kind) {
            Kind.TOWER -> "CRUSHED" to (when (f) { 0 -> "$never Red edges mean hold."; 1 -> "$late Hold when its edges are red."; else -> "$soon Wait for gold edges." })
            Kind.BRIDGE -> "WALL" to (if (f == 3 && h.held > 0.05f) "You held, and it closed again. Don't hold here." else "It had not blown open yet. Hold less before it.")
            Kind.TRAIN -> "HIT BY THE TRAIN" to (if (h.cx(h.t) * h.side > 0f) "It was still coming. Hold it back." else "You pulled it back into yourself. Let go.")
            Kind.SLAB -> "FLATTENED" to (if (h.cy(h.t) > Tuning.H) "It was still falling. Hold to lift it." else "It had not landed yet. Let go sooner.")
            Kind.GEYSER -> "ROAD KILL" to "Pass while the road hangs above you."
            Kind.CORE -> "THE CORE GOT YOU" to (when (f) { 0 -> "$never Hold while the gate is red."; 1 -> "$late Hold as soon as the gate is red."; else -> "$soon Wait until the gate is gold." })
            Kind.TEETH -> "SHUT" to (if (h.held > 0.05f) "You held too long. They close while you hold." else "They close while you hold. Let go sooner.")
            Kind.FAN -> "SLICED" to (if (f == 0) "$never A short hold turns a red blade back." else "A red blade will hit you. A short hold turns it.")
            Kind.AVENUE -> "BURIED" to (when (f) { 0 -> "$never One long hold lifts them all."; 1 -> "$late Hold before the first house."; else -> "$soon Wait for gold edges." })
            Kind.VOID -> "SWALLOWED" to "You held too much. It grows while you hold."; Kind.SHARD -> "" to "" } }
    private fun result() {
        val u = ui.u; val a = min(1f, since * 4f); val (head, line) = why(); ui.center(head, ui.huge, ui.h * 0.90f, 1f, 0.42f, 0.16f, a, fit(head, ui.huge, ui.w - 90f * u, 0.95f)); ui.center(line, ui.mid, ui.h * 0.90f - 150f * u, 1f, 0.95f, 0.88f, a, fit(line, ui.mid, ui.w - 80f * u, 0.95f))
        val s = if (practice != null) "${if (practice!!.ends) sim.district else sim.grazes + sim.wides}" else num(shown.toLong() + more); ui.center(s, ui.title, ui.h * 0.68f, 1f, 1f, 1f, a, fit(s, ui.title, ui.w - 100f * u, 0.95f) * (1f + 0.3f * exp(-since * 8f)))
        val y0 = ui.h * 0.68f - 215f * u; val near = wasBest - sim.score; val end = sim.end; val far = end?.let { (it.z - sim.deadZ).toInt() } ?: 9999
        val next = if (practice != null) (if (practice!!.ends) "times beaten in practice" else "passed in practice") else if (newBest) "NEW BEST" else if (far in 1..900 && end != null && !sim.killer!!.boss) "$far m to ${ENDS[end.kind]!!.second}" else if (near < wasBest * 0.35f) "${num(near)} short of your best" else "BEST ${num(save.best)}"
        ui.center(next, if (newBest) ui.big else ui.mid, y0, 1f, 0.82f, 0.38f, a, fit(next, ui.mid, ui.w - 80f * u) * (if (newBest) 1f + 0.05f * sin(clock * 9f) else 1f))
        val bw = ui.w - 160f * u; val x = 80f * u; val y = y0 - 290f * u; val third = (bw - 48f * u) / 4
        for ((i, q) in listOf("${sim.grazes}" to "close calls", "${sim.snaps}" to "snaps", "x${1 + sim.bestNerve}" to "best chain", if (practice != null) "${(sim.fuel * 100).toInt()}%" to "fuel left" else "${sim.district}" to (if (sim.district == 1) "district" else "districts")).withIndex()) { val cx = x + i * (third + 16f * u); ui.panel(cx, y, third, 172f * u, 10f * u, 0.03f, 0.04f, 0.09f, 0.62f * a); val k = fit(q.first, ui.big, third - 32f * u); ui.text(q.first, ui.big, cx, y + 104f * u + ui.big.capHeight * k / 2, third, Align.center, 0.55f, 0.92f, 1f, a, k); ui.text(q.second, ui.small, cx, y + 54f * u, third, Align.center, 1f, 0.95f, 0.88f, a, 0.85f) }
        val by = ui.h * 0.185f; val p = practice; if (ui.primary("AGAIN", x, by, bw, 210f * u, 0.5f + 0.5f * sin(clock * 3.6f)) && since > 0.25f) { if (p != null) practise(p) else begin(); return }
        val k = sim.killer!!.kind; val about = if (sim.dry && p == null) Topic.FUEL else Topic.of(k)
        if (p != null) { val half = (bw - 32f * u) / 2; if (ui.secondary(if (kept != null) "Your run" else "Menu", x, by - 172f * u, half, 132f * u, "Menu")) { if (kept != null) leaveGuide() else menu() } else if (ui.secondary("Guide", x + half + 32f * u, by - 172f * u, half, 132f * u)) guide(about) }
        else { val w = (bw - 48f * u) / 3; if (ui.secondary("Menu", x, by - 172f * u, w, 132f * u)) menu() else if (ui.secondary("Practise", x + w + 24f * u, by - 172f * u, w, 132f * u)) practise(k) else if (ui.secondary("Guide", x + 2 * (w + 24f * u), by - 172f * u, w, 132f * u)) guide(about) }
    }

    private fun guideScreen() {
        val u = ui.u; val t = topic; val bw = ui.w - 120f * u; val x = 60f * u; val d = 150f * u; val by = ui.bottom + 28f * u
        if (t == null) { // everything there is, to jump to
            ui.panel(0f, 0f, ui.w, ui.h, 0f, 0.02f, 0.02f, 0.05f, 0.55f); ui.center("GUIDE", ui.huge, ui.top - 10f * u, 1f, 0.50f, 0.15f, 1f, 0.9f)
            val gap = 18f * u; val w = (bw - 2 * gap) / 3; val rows = Topic.GROUPS.indices.sumOf { g -> (Topic.values().count { it.group == g } + 2) / 3 }; val head = 92f * u; val room = ui.top - 190f * u - by - d - 30f * u; val h = min(140f * u, (room - head * Topic.GROUPS.size) / rows - gap); var y = ui.top - 190f * u - (room - head * Topic.GROUPS.size - rows * (h + gap)) * 0.35f
            for ((g, name) in Topic.GROUPS.withIndex()) { ui.text(name, ui.mid, x, y - 22f * u, bw, Align.left, 1f, 0.95f, 0.88f, 1f, 0.9f); y -= head
                for ((i, q) in Topic.values().filter { it.group == g }.withIndex()) { if (i > 0 && i % 3 == 0) y -= h + gap; if (ui.secondary(q.label, x + (i % 3) * (w + gap), y - h, w, h)) guide(q) }; y -= h + gap }
            if (ui.primary(if (kept != null) "BACK TO YOUR RUN" else "DONE", x, by, bw, d)) leaveGuide(); return
        }
        val screen = t == Topic.SCREEN; val y = ui.bottom + (if (t.trains != null) 416f else 262f) * u; val top = if (screen) ui.top - 330f * u else ui.top - 10f * u; ui.panel(0f, top - 215f * u, ui.w, (if (screen) 385f else 700f) * u, 0f, 0.02f, 0.02f, 0.05f, 0.62f)
        ui.center(t.title, ui.huge, top, 1f, 0.50f, 0.15f, 1f, fit(t.title, ui.huge, ui.w - 90f * u, 0.9f)); ui.center("${t.ordinal + 1} of ${Topic.values().size}", ui.small, top - 150f * u, 1f, 0.95f, 0.88f, 0.9f)
        // the parts of the play screen that the topic is about, alive
        if (screen) { val q = 118f * u; scoreLine(ui.top - 6f * u, q); wayLine(ui.top - 160f * u); ui.square(ui.w - q - 40f * u, ui.top - q - 10f * u, q, 0)
            ui.text("score, then chain", ui.small, 46f * u, ui.top - 185f * u, bw, Align.left, 0.55f, 0.92f, 1f); ui.text("pause", ui.small, 0f, ui.top - 185f * u, ui.w - 46f * u, Align.right, 0.55f, 0.92f, 1f); ui.text("line: way to the end", ui.small, 0f, ui.top - 235f * u, ui.w, Align.center, 0.55f, 0.92f, 1f) }
        else { if (has(Sign.SCORE)) ui.center("${num(shown.toLong())}   x${1 + sim.nerve}", ui.big, ui.top - 250f * u, 1f, 0.93f, 0.70f, 1f, 1.1f); wayLine(ui.top - 262f * u) }
        if (!sim.dead) gauge(y + 460f * u, bw - 80f * u, 62f * u)
        words(max(ui.h * 0.40f, y + (if (has(Sign.DRIVE) || has(Sign.FUEL)) 860f else 730f) * u), ui.top - 350f * u)
        ui.panel(x, y - 58f * u, bw, 478f * u, 16f * u, 0.03f, 0.04f, 0.09f, 0.80f); ui.para(t.line, ui.mid, x + 44f * u, y + 252f * u, bw - 88f * u, 220f * u, 1f, 0.95f, 0.88f, 1f, 0.92f)
        if (sim.ride <= 0f && sim.over <= 0f && !(t == Topic.OVER && (sim.overs > 0 || !sim.back || !(if (yours) finger else sim.shows)))) { // what the finger does: a word, and the finger itself
            val on = if (yours) finger else sim.shows; val word = if (on) "HOLDING" else "LETTING GO"; val k = 0.8f; val w = ui.width(word, ui.big) * k; val r = (if (on) 30f else 38f) * u; val cy = y + 392f * u - ui.big.capHeight * k / 2; val cx = (ui.w - w) / 2 - 62f * u
            ui.panel(cx - r, cy - r, 2 * r, 2 * r, r, if (on) 0.45f else 0.03f, if (on) 0.92f else 0.04f, if (on) 1f else 0.09f, if (on) 1f else 0.5f, if (on) 1f else 1f, if (on) 1f else 0.66f, if (on) 1f else 0.25f, 1f, 5f * u, glow = (if (on) 22f else 0f) * u)
            ui.center(word, ui.big, y + 392f * u, if (on) 0.45f else 1f, if (on) 0.92f else 0.66f, if (on) 1f else 0.25f, 1f, k) }
        ui.center(if (yours) "You have it" else "Hold anywhere to try it yourself", ui.small, y + 4f * u, 1f, 1f, 1f, 0.95f, 0.9f)
        if (t.trains != null && ui.primary("PRACTISE", x, by + d + 26f * u, bw, 126f * u)) { practise(t.trains); return }
        val n = t.ordinal; if (ui.square(x, by, d, 2, n > 0) && n > 0) guide(Topic.values()[n - 1]); if (ui.square(x + bw - d, by, d, 3, n < Topic.values().size - 1) && n < Topic.values().size - 1) guide(Topic.values()[n + 1])
        val half = (bw - 2 * d - 90f * u) / 2; if (ui.secondary("Topics", x + d + 30f * u, by, half, d)) guide(null); if (ui.secondary("Done", x + d + 60f * u + half, by, half, d)) leaveGuide()
    }

    private fun settings() {
        val u = ui.u; val bw = min(920f * u, ui.w - 110f * u); val x = (ui.w - bw) / 2; val h = 134f * u; var y = ui.top - 250f * u; ui.center("SETTINGS", ui.huge, ui.top - 16f * u, 1f, 0.50f, 0.15f, 1f, 0.9f)
        fun row(t: String, n: String, on: Boolean, f: (Boolean) -> Unit) { if (ui.toggle(t, n, on, x, y - h + 60f * u, bw, h)) { f(!on); save.flush() }; y -= h + 24f * u }
        row("Music", "", save.music) { save.music = it; audio?.musicOn = it }; row("Sounds", "", save.sound) { save.sound = it; audio?.soundOn = it }; row("Vibration", "", save.buzz) { save.buzz = it; if (it) platform.buzz(30, 1f) }; row("Screen shake", "", save.shake) { save.shake = it; fx.shakeOn = it }; row("Show frame rate", "for testing", save.fps) { save.fps = it }
        y -= 4f * u; if (ui.secondary(if (save.known == 0) "Lessons run next time" else "Teach me again", x, y - 60f * u, bw, 120f * u, "Teach")) { save.known = 0; save.told = 0; save.flush() }
        // the first builds lived under another name, and Android keeps what an app has saved to itself: the copied report carries the records over
        val old = platform.elder; val half = if (old) (bw - 24f * u) / 2 else bw
        if (ui.secondary(if (copied > 0f) (if (old) "Copied" else "Copied. Paste it to Claude") else "Copy test report", x, y - 208f * u, half, 120f * u, "Copy")) { platform.copy(report()); copied = 3f }
        if (old) { if (ui.secondary(if (broughtFor > 0f) brought else "Bring old best", x + half + 24f * u, y - 208f * u, half, 120f * u, "Bring")) { val b = save.bring(platform.paste()); brought = if (b == null) "Nothing copied yet" else "Best is ${num(save.best)}"; broughtFor = 4f }
            for ((i, t) in listOf("First, in the old app: Settings, Copy test report.", "Then come back and tap Bring old best.").withIndex()) ui.center(t, ui.small, y - (232f + i * 46f) * u, 1f, 0.95f, 0.88f, 1f, fit(t, ui.small, bw, 1.05f)) }
        if (ui.primary("DONE", x, max(ui.bottom + 70f * u, y - (if (old) 505f else 410f) * u), bw, 160f * u)) go(from); ui.center("Unexplode ${platform.versionName} by URUJ Labs", ui.small, ui.bottom + 34f * u, 1f, 1f, 1f, 0.8f, 0.8f)
    }
    /** For tests: the middle of the button whose name starts with [word]. */
    fun button(word: String) = ui.find(word)

    companion object {
        private val SCALE = intArrayOf(0, 0, 3, 5, 7, 10, 12, 15, 17, 19, 22, 24, 24, 27, 27, 29, 29, 31, 31, 34, 36)
        /** How the letters of UN and EXPLODE fly: how much smaller, how far to the side within their own width, how far up or down. */
        private val SHRINK = floatArrayOf(0.20f, 0.12f, 0.16f, 0.24f, 0.18f, 0.12f, 0.22f, 0.26f, 0.16f); private val SIDE = floatArrayOf(-1f, 1f, -0.9f, 0.6f, -0.4f, 0.8f, -0.8f, 0.5f, 1f); private val RISE = floatArrayOf(0.35f, 1f, -0.30f, 0.9f, -0.95f, -0.45f, 0.8f, -0.75f, -0.15f)
        /** How the end of a district is announced, and what it is called in a sentence. */
        val ENDS = mapOf(Kind.CORE to ("THE CORE" to "the core"), Kind.FAN to ("TURBINES" to "the turbines"), Kind.AVENUE to ("THE AVENUE FALLS" to "the falling avenue"), Kind.VOID to ("THE VOID" to "the void"))
        /** What each explosion wants from you, in the moment you meet it. The guide says more. */
        val TALK = arrayOf(
            "Hold until its edges turn gold. Then let go.",
            "This wall has to blow open. Don't hold.",
            "Pass in front of the train or behind it.",
            "Fly under the roof before it lands.",
            "Pass while the road hangs above you.",
            "Hold while the gate is red. Let go when it is gold.",
            "Crystals don't obey you. They close while you hold.",
            "Pass between two blades.",
            "The whole avenue falls. One long hold, then go.",
            "This one grows while you hold. Hold very little.",
            "A time shard. Hold to pull it back into your way.")
    }
}
