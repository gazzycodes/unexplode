package com.uruj.unexplode.sim

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class Ev { GO, HOLD, LET, DRY, BLOW, GRAZE, WIDE, DIE, CORE, NEXT, BOOM, LOW }
class Event(val type: Ev, val h: Hazard? = null, val n: Int = 0, val k: Float = 0f)

/** The rules. You fly straight on; the finger decides which way time runs for everything else. Nothing here knows about pictures or sound. */
class Sim(val seed: Long, start: Int = 0, /** For the guide: a street with nothing else on it. */ val only: Kind? = null) {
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
    val burn get() = Tuning.BURN * (1f + 0.07f * min(8, district))
    /** Lessons slow the clock from outside. */
    var lessonSlow = 1f
    private var far = 0f; private var empty = false; private var lowSaid = false

    init { fill(start, 0f) }
    private fun fill(d: Int, z0: Float) { v = min(Tuning.VMAX, Tuning.V0 + Tuning.VUP * d); fromZ = z0; hazards += street.build(d, z0, v, only); coreZ = hazards.last().z }

    fun press(on: Boolean) { hold = on }
    /** What comes next: the first thing not yet passed. */
    fun next(): Hazard? = hazards.firstOrNull { !it.done }

    fun step() {
        if (dead) return
        val near = hazards.firstOrNull { it.live && !it.done && it.z + it.half > z }
        // the closer it gets, the slower it goes: that is when you want to see it
        var want = 1f; if (near != null && ride <= 0f) { val s = (near.z - near.half - z) / v; val g = near.gap(near.t); if (s < 0.24f && g < 5.5f) want = 0.42f }
        slow += (want - slow) * (if (want < slow) 0.16f else 0.07f)
        val dt = Tuning.DT * slow * lessonSlow; time += dt
        val was = back; back = hold && fuel > 0f && !(empty && hold); if (!hold) empty = false
        if (hold && fuel <= 0f && !empty) { empty = true; back = false; events += Event(Ev.DRY) }
        if (back && !was) { events += Event(Ev.HOLD); heldFor = 0f }; if (!back && was) events += Event(Ev.LET, k = heldFor)
        if (back) { heldFor += dt; if (armed == null) fuel = max(0f, fuel - burn * dt) }
        if (fuel < 0.22f) { if (!lowSaid) { lowSaid = true; events += Event(Ev.LOW) } } else if (fuel > 0.35f) lowSaid = false
        w += ((if (back) -Tuning.BACK else 1f) - w) * min(1f, dt / Tuning.TURN); world += w * dt
        ride = max(0f, ride - dt)
        val pace = v * (1f + 0.9f * min(1f, ride)); z += pace * dt
        // you passed the core with time wound up: let go, and it all goes off behind you
        armed?.let { c -> charge += dt; if (!back || charge > 1.1f) { armed = null; hold = false; boom(c) } }
        far += pace * dt; while (far >= 5f) { far -= 5f; score += 1 + nerve / 4 }
        for (h in hazards) {
            if (h.done) { h.t = max(0f, h.t + w * dt); continue }
            if (!h.live) { if (h.z - z < h.trig) { h.live = true; events += Event(Ev.BLOW, h) } else break } else h.t = max(0f, h.t + w * dt)
            val d = h.z - z
            if (abs(d) <= h.half) { val g = h.gap(h.t); if (g < h.minGap) h.minGap = g; if (g < 0f) { dead = true; deadZ = z; killer = h; dry = fuel <= 0.02f; events += Event(Ev.DIE, h); return } }
            else if (d < -h.half) pass(h)
        }
        while (hazards.size > 3 && hazards[0].z < z - 160f && hazards[0].done) hazards.removeAt(0)
    }

    private fun pass(h: Hazard) {
        h.done = true; val g = h.minGap
        if (h.kind == Kind.CORE) { armed = h; charge = 0f; nerve = min(Tuning.MOST_NERVE, nerve + 2); events += Event(Ev.CORE, h); return }
        val tier = if (g < Tuning.INSANE) 0 else if (g < Tuning.CLOSE) 1 else if (g < Tuning.NEAR) 2 else 3; h.grade = tier
        if (tier == 3) { wides++; val had = nerve; nerve /= 2; events += Event(Ev.WIDE, h, had - nerve); return }
        if (tier < 2) nerve = min(Tuning.MOST_NERVE, nerve + (if (tier == 0) 2 else 1)); bestNerve = max(bestNerve, nerve)
        fuel = min(1f, fuel + Tuning.REFILL[tier] * (1f - 0.05f * min(8, district))); val pay = Tuning.PAY[tier] * (1 + nerve); score += pay; grazes++; tiers[tier]++
        events += Event(Ev.GRAZE, h, pay, g)
    }

    private fun boom(c: Hazard) {
        val pay = 500 * (district + 1); score += pay.toLong(); district++; ride = 2.4f; fuel = 1f
        events += Event(Ev.BOOM, c, pay); fill(district, z + v * 1.9f * 2.0f); events += Event(Ev.NEXT, n = district)
    }

    /** The first core of your life is not lost for want of fuel. */
    fun gift(f: Float) { fuel = max(fuel, f) }
    /** After the end: everything drifts on, or runs back along the way you came. */
    fun drift(dt: Float, pace: Float, fly: Float) { w = pace; world += pace * dt; z = max(fromZ - 40f, z + v * fly * dt); for (h in hazards) if (h.live) h.t = max(0f, h.t + pace * dt) }

    /** For planning ahead: what gap [h] would leave if you do [holdFrom]..[holdTo] seconds from now. */
    fun foresee(h: Hazard, holdFrom: Float, holdTo: Float, speed: Float = 1f): Float {
        var t = h.t; var x = w; var u = 0f; var p = z; val dt = 1f / 60f; var live = h.live; var least = 99f
        while (p < h.z + h.half && u < 6f) { val b = u >= holdFrom && u < holdTo; x += ((if (b) -Tuning.BACK else 1f) - x) * min(1f, dt / Tuning.TURN); if (live) t = max(0f, t + x * dt * speed) else if (h.z - p < h.trig) live = true; p += v * dt; u += dt; if (abs(p - h.z) <= h.half) least = min(least, h.gap(t)) }
        return least
    }
}
