package com.uruj.unexplode.sim

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class Ev { GO, HOLD, LET, DRY, BLOW, GRAZE, WIDE, DIE, CORE, NEXT, BOOM, LOW, READY, OVER, SMASH, CALM }
class Event(val type: Ev, val h: Hazard? = null, val n: Int = 0, val k: Float = 0f)

/** The rules. You fly straight on; the finger decides which way time runs for everything else. Nothing here knows about pictures or sound. */
class Sim(val seed: Long, start: Int = 0, /** For practice: a street with nothing else on it, a little harder every time you get past its end. */ val only: Kind? = null, /** How hard it begins. */ start0: Float = start.toFloat(), /** False: the street doesn't look at how well you play, so one seed is one street for everybody. */ private val adapt: Boolean = true, /** For the title and the guide: a street of these alone that shows itself with calm holds. */ private val calm: List<Kind>? = null, private val marks: IntArray = Street.CALM_MARKS) {
    private val street = Street(seed)
    var z = 0f; private set
    var v = Tuning.V0; private set
    /** The pace of the world: 1 forward, -BACK while you hold. */
    var w = 1f; private set
    /** The world's own clock, for everything that moves without being dangerous. */
    var world = 0f; private set
    var time = 0f; private set
    var hold = false; private set
    /** Holding, with fuel to do it. */
    var back = false; private set
    var fuel = 1f; private set
    var nerve = 0; private set
    var score = 0L; private set
    var district = start; private set
    /** How hard it is now. Every district adds to it, and more when you fly it well. */
    var level = start0; private set
    var dead = false; private set
    var killer: Hazard? = null; private set
    /** True when time ran out of fuel before the end came. */
    var dry = false; private set
    val hazards = ArrayList<Hazard>()
    val events = ArrayList<Event>()
    /** Time itself slows when something is about to touch you. */
    var slow = 1f; private set
    /** Seconds left of the flight on the blast of a core. */
    var ride = 0f; private set
    /** Time you keep holding after a core: the blast waits for you to let go. */
    var charge = 0f; private set
    var armed: Hazard? = null; private set
    var grazes = 0; private set; var wides = 0; private set
    /** Where you were when it ended. */
    var deadZ = 0f; private set
    val tiers = IntArray(3)
    var bestNerve = 0; private set
    var heldFor = 0f; private set
    var coreZ = 0f; private set; var fromZ = 0f; private set
    /** Later districts drink more. */
    val burn get() = Tuning.burn(level)
    /** The overdrive: close calls fill it. Full, it goes off by itself, and for a few seconds nothing can stop you. */
    var drive = 0f; private set; var over = 0f; private set; var overs = 0; private set; var smashed = 0; private set; var overPay = 0L; private set; var overTime = 0f; private set
    private val need get() = 1f + 0.25f * min(6, overs)
    /** The last thing of this district, once it is laid out. */
    val end: Hazard? get() = hazards.lastOrNull()?.takeIf { it.last && !it.done }
    /** Where the end of the district begins. */
    var gate = 0f; private set
    private var passes = 0; private var fine = 0; private val met = HashSet<Kind>()
    /** Lessons slow the clock from outside. */
    var lessonSlow = 1f
    private var far = 0f; private var empty = false; private var lowSaid = false

    init { fill(start, 0f) }
    private fun fill(d: Int, z0: Float) { v = Tuning.speed(if (calm != null) 0f else level); fromZ = z0; startZ = z0; val l = if (calm != null) street.calm(calm, z0, v, marks) else street.build(d, z0, v, only, level, met); hazards += l; for (h in l) met += h.kind; coreZ = hazards.last().z; gate = l.first { it.boss }.z }

    fun press(on: Boolean) { hold = on }
    private var startZ = 0f
    /** A street that shows itself: is its finger down here? */
    val shows get() = calm != null && over <= 0f && street.held((z - startZ) / v)
    /** Nothing is on its way that somebody else's finger may have changed. */
    val quiet get() = hazards.none { it.live && !it.done } && !shows
    /** On the title nobody dies: what would hit you bursts. */
    var soft = false; private var wound = false
    /** What comes next: the first thing not yet passed. */
    fun next(): Hazard? = hazards.firstOrNull { !it.done }

    fun step() {
        if (dead) return
        val near = hazards.firstOrNull { it.live && !it.done && it.z + it.half > z }
        // the closer it gets, the slower it goes: that is when you want to see it
        var want = 1f; if (near != null && ride <= 0f && over <= 0f) { val s = (near.z - near.half - z) / v; val g = near.gap(near.t); if (s < 0.24f && g < 5.5f) want = Tuning.calm(level) }
        slow += (want - slow) * (if (want < slow) 0.16f else 0.07f)
        val dt = Tuning.DT * slow * lessonSlow; time += dt
        val was = back; back = hold && over <= 0f && fuel > 0f && !(empty && hold); if (!hold) empty = false
        if (hold && over <= 0f && fuel <= 0f && !empty) { empty = true; back = false; events += Event(Ev.DRY) }
        if (back && !was) { events += Event(Ev.HOLD); heldFor = 0f }; if (!back && was) events += Event(Ev.LET, k = heldFor)
        if (back) { heldFor += dt; if (armed == null) fuel = max(0f, fuel - burn * (if (near?.kind == Kind.CORE && near.t <= 0f) Tuning.pinned(level) else 1f) * dt) }
        if (fuel < 0.22f) { if (!lowSaid) { lowSaid = true; events += Event(Ev.LOW) } } else if (fuel > 0.35f) lowSaid = false
        w += ((if (back) -Tuning.BACK else 1f) - w) * min(1f, dt / Tuning.TURN); world += w * dt
        ride = max(0f, ride - dt)
        if (over > 0f) { over -= dt; overTime += dt; fuel = min(1f, fuel + 0.35f * dt); if (over <= 0f || gate - z < v * 2.9f) calm() }
        else if (drive >= 1f && only == null && (calm == null || wound) && armed == null && ride <= 0.4f && gate - z > v * 7.5f) { over = Tuning.OVER; overs++; drive = 0f; events += Event(Ev.OVER) }
        val pace = v * (1f + 0.9f * min(1f, ride)) * (if (over > 0f) Tuning.OVER_PACE else 1f); z += pace * dt
        // you passed the core with time wound up: let go, and it all goes off behind you
        armed?.let { c -> charge += dt; if (!back || charge > 1.1f) { armed = null; hold = false; boom(c) } }
        far += pace * dt; while (far >= 5f) { far -= 5f; score += 1 + nerve / 4 }
        for (h in hazards) {
            if (h.smash >= 0f) h.smash += dt
            if (h.done) { h.t = h.tick(h.t, w, dt); continue }
            if (!h.live) { if (h.z - z < h.trig) { h.live = true; events += Event(Ev.BLOW, h) } else break } else h.t = h.tick(h.t, w, dt)
            if (back && h === near) h.held += dt; val d = h.z - z
            if (over > 0f && d < h.half + 2.5f) { smash(h); continue }
            if (abs(d) <= h.half) { val g = h.gap(h.t); if (g < h.minGap) h.minGap = g; if (g < 0f && soft && !h.last) { smash(h, false); continue }; if (g < 0f) { dead = true; deadZ = z; killer = h; blame(h); dry = fuel <= 0.02f; events += Event(Ev.DIE, h); return } }
            else if (d < -h.half) pass(h)
        }
        while (hazards.size > 3 && hazards[0].z < z - 160f && hazards[0].done) hazards.removeAt(0)
    }

    /** 0 insane, 1 close, 2 near, 3 too wide to pay. */
    fun tier(gap: Float): Int { for (t in 0..2) if (gap < Tuning.near(t, level)) return t; return 3 }
    /** What one second of the first district is worth against one of this one. */
    private val worth get() = 1f + 0.12f * level
    private fun pass(h: Hazard) {
        h.done = true; val g = h.minGap; val tier = tier(g); h.grade = tier; passes++; if (tier < 2) fine++
        if (h.last) { armed = h; charge = 0f; nerve = min(Tuning.MOST_NERVE, nerve + 2); bestNerve = max(bestNerve, nerve); drive = min(1f, drive + 0.2f / need); if (tier < 3) { grazes++; tiers[tier]++ }; events += Event(Ev.CORE, h, k = g); return }
        if (tier == 3) { wides++; val had = nerve; nerve /= 2; drive *= 0.6f; events += Event(Ev.WIDE, h, had - nerve, g - Tuning.near(2, level)); return }
        if (tier < 2) nerve = min(Tuning.MOST_NERVE, nerve + (if (tier == 0) 2 else 1)); bestNerve = max(bestNerve, nerve)
        val was = drive; drive = min(1f, drive + Tuning.CHARGE[tier] / need); if (drive >= 1f && was < 1f) events += Event(Ev.READY)
        fuel = min(1f, fuel + Tuning.REFILL[tier] * Tuning.refill(level)); val pay = (Tuning.PAY[tier] * (1 + nerve) * worth).toInt(); score += pay; grazes++; tiers[tier]++
        events += Event(Ev.GRAZE, h, pay, g)
    }
    /** You fly through it, and it flies apart. */
    private fun smash(h: Hazard, pays: Boolean = true) { h.done = true; h.smash = 0f; if (!pays) return; smashed++; val pay = (Tuning.SMASH * (1 + nerve / 2) * worth).toInt(); score += pay; overPay += pay; events += Event(Ev.SMASH, h, pay) }
    /** The overdrive ends with a blow that clears the road, so nothing that you could no longer dodge is left on it. */
    private fun calm() { over = 0f; for (h in hazards) if (!h.done && !h.boss && h.z - z < v * 1.3f) { h.live = true; smash(h) }; events += Event(Ev.CALM) }

    private fun boom(c: Hazard) {
        val pay = (500 * (district + 1) * worth).toInt(); score += pay.toLong(); district++; ride = 2.4f; fuel = 1f; level += 1f + (if (adapt && passes > 0) 0.9f * fine / passes else 0.35f); passes = 0; fine = 0
        events += Event(Ev.BOOM, c, pay); fill(district, z + v * 1.9f * 2.0f); events += Event(Ev.NEXT, n = district)
    }

    /** For tests. */
    fun fuelTo(f: Float) { fuel = f }
    /** The first core of your life is not lost for want of fuel. */
    fun gift(f: Float) { fuel = max(fuel, f) }
    /** One more chance: you are whole again, with some fuel and a clear road. Nothing offers it yet. */
    fun secondWind(f: Float = 0.6f) { if (!dead) return; dead = false; killer = null; dry = false; empty = false; hold = false; back = false; fuel = max(fuel, f); w = 1f; slow = 1f; for (h in hazards) if (!h.done && h.z - z < v * 1.6f) { if (h.last) { h.done = true; h.smash = 0f; armed = h; charge = 0f } else smash(h, false) } }
    /** For the guide: the line is almost full, and one more close call sets it off. */
    fun wind(k: Float = 0.9f) { drive = k; wound = true }
    /** After the end: everything drifts on, or runs back along the way you came. */
    fun drift(dt: Float, pace: Float, fly: Float) { w = pace; world += pace * dt; z = max(fromZ - 40f, z + v * fly * dt); for (h in hazards) if (h.live) { h.t = h.tick(h.t, pace, dt); if (h.smash >= 0f) h.smash = h.smash + pace * dt } }

    /** What it takes to get past [h] if you hold from now until you may let go: that much fuel, or more than 1 when nothing helps any more. */
    fun cost(h: Hazard): Float {
        var t = h.t; var x = w; var u = 0f; var used = 0f; val dt = 1f / 60f; val all = (h.z - h.half - z) / v; var i = 0
        while (u < all + 0.5f) { x += (-Tuning.BACK - x) * min(1f, dt / Tuning.TURN); used += burn * (if (t <= 0f) Tuning.pinned(level) else 1f) * dt; t = h.tick(t, x, dt); u += dt; if (i++ % 4 == 3 && foresee(h, 0f, u) > 0.4f) return used }
        return 2f
    }
    /** What went wrong with the thing that ended it: 0 never held, 1 held too late, 2 let go too soon, 3 held too long. */
    var fault = 0; private set
    private fun blame(h: Hazard) { val held = if (h.boss) hazards.filter { it.boss && it.kind == h.kind }.maxOf { it.held } else h.held; fault = if (held <= 0.05f) 0 else if (back) (if (h.kind.defiant || h.kind == Kind.BRIDGE) 3 else 1) else if (h.kind.defiant || h.kind == Kind.BRIDGE) 3 else 2 }

    /** For planning ahead: what gap [h] would leave if you do [holdFrom]..[holdTo] seconds from now. */
    fun foresee(h: Hazard, holdFrom: Float, holdTo: Float, speed: Float = 1f): Float {
        var t = h.t; var x = w; var u = 0f; var p = z; val dt = 1f / 60f; var live = h.live; var least = 99f
        while (p < h.z + h.half && u < 6f) { val b = u >= holdFrom && u < holdTo; x += ((if (b) -Tuning.BACK else 1f) - x) * min(1f, dt / Tuning.TURN); if (live) t = h.tick(t, x, dt * speed) else if (h.z - p < h.trig) live = true; p += v * dt; u += dt; if (abs(p - h.z) <= h.half) least = min(least, h.gap(t)) }
        return least
    }
}
