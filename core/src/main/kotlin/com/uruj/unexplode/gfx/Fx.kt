package com.uruj.unexplode.gfx

import com.uruj.unexplode.sim.*
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Colours of one hour of the day: top of the sky, its foot, the sun, the shade, the signs. */
class Hour(val top: FloatArray, val low: FloatArray, val sun: FloatArray, val amb: FloatArray, val neon: FloatArray)

/** Everything that is only for the eye: camera, shaking, light, waves. The rules never look in here. */
class Fx {
    var time = 0f; private set
    var ex = 0f; var ey = 14f; var ez = -15f; var tx = 0f; var ty = 11f; var fov = 74f; var roll = 0f
    /** 0 forward, 1 when time runs back; the front of the colour change. */
    var back = 0f; private set; var sweep = 2f; private set
    var flash = 0f; private set; val flashColor = floatArrayOf(1f, 0.7f, 0.4f); var fringe = 0.006f; private set; var low = 0f; private set; var grey = 0f; private set
    var shakeOn = true; private var shake = 0f; private var kick = 0f; private val r = Random(5)
    var shipX = 0f; var shipY = Tuning.H; var shipRoll = 0f; var shipPitch = 0f; var ship = 1f; private set
    /** 1 on the title, where the camera looks from elsewhere. */
    var menu = 0f
    /** 1 in the guide: the camera looks lower, so the craft flies above the words. */
    var raise = 0f
    var glow = 0f; private set          // light of a close call on the ship
    /** 1 while nothing can stop you; and how full that is before it goes off. */
    /** The spark between you and what you are just getting away from: how bright, how close it was, and of what. */
    var spark = 0f; private set; var sparkOf: Hazard? = null; private set; var sparkTier = 1; private set
    /** The ring round you while you hold: how much longer, from 0 on; how clearly it is seen; and how fresh the gold is. */
    var ring = 0f; private set; var ringOn = 0f; private set; var ringGold = 0f; private set; var ringPrize = false; private set
    /** The ring that flies apart when you let go right on time, and the rush after it. */
    var burst = -1f; private set; var rush = 0f; private set; var won = 0f; private set
    var over = 0f; private set; var full = 0f; private set; private var race = 0f
    val top = FloatArray(3); val lowC = FloatArray(3); val sun = FloatArray(3); val amb = FloatArray(3); val neon = FloatArray(3); private var hour = 0f
    class Wave { var x = 0f; var y = 0f; var z = 0f; var r = 0f; var k = 0f; var grow = 0f }
    val shocks = Array(3) { Wave() }; private var shockAt = 0
    /** Harmless blasts along the street. */
    class Scene(val seed: Int, val z: Float, val side: Int, val y: Float, val near: Float = 78f + 60f * ((seed and 63) / 63f)) { var t = 0f; var live = false }
    val scenes = ArrayList<Scene>(); private var sceneZ = 60f
    val trail = FloatArray(TRAIL * 6); var trailN = 0; private set; var trailAt = 0; private set
    /** The craft's own explosion: its time, or below 0 when you are whole. */
    var wreckT = -1f; var wreckZ = 0f; private set
    var coreT = -1f; private set; var coreZ = 0f; private set          // the core that went off behind you

    fun reset(s: Sim) { shake = 0f; flash = 0f; scenes.clear(); sceneZ = 40f; trailN = 0; ship = 1f; grey = 0f; coreT = -1f; back = 0f; sweep = 2f; shocks.forEach { it.k = 0f }; hour = s.district.toFloat(); wreckT = -1f; colours(hour); low = 0f; glow = 0f; over = 0f; full = 0f; race = 0f; spark = 0f; sparkOf = null; ringOn = 0f; burst = -1f; rush = 0f; won = 0f }

    private fun colours(h: Float) {
        val i = h.toInt(); val f = h - i; val a = HOURS[i % HOURS.size]; val b = HOURS[(i + 1) % HOURS.size]; val k = f * f * (3 - 2 * f)
        for (c in 0..2) { top[c] = a.top[c] + (b.top[c] - a.top[c]) * k; lowC[c] = a.low[c] + (b.low[c] - a.low[c]) * k; sun[c] = a.sun[c] + (b.sun[c] - a.sun[c]) * k; amb[c] = a.amb[c] + (b.amb[c] - a.amb[c]) * k; neon[c] = a.neon[c] + (b.neon[c] - a.neon[c]) * k }
    }
    private fun shock(x: Float, y: Float, z: Float, k: Float, grow: Float) { val w = shocks[shockAt++ % 3]; w.x = x; w.y = y; w.z = z; w.r = 0.02f; w.k = k; w.grow = grow }
    private fun light(a: Float, c: Int) { if (a > flash) { flash = a; flashColor[0] = ((c shr 16) and 255) / 255f; flashColor[1] = ((c shr 8) and 255) / 255f; flashColor[2] = (c and 255) / 255f } }

    fun on(e: Event, s: Sim) {
        when (e.type) {
            Ev.BLOW -> { val h = e.h!!; shake = max(shake, 0.55f); if (h.kind == Kind.TEETH) light(0.08f, 0xA040FF) else if (h.kind != Kind.CORE) light(0.10f, 0xFF7A30); shock(if (h.kind == Kind.BRIDGE || h.kind == Kind.TEETH || h.kind == Kind.FAN) 0f else h.side * 10f, Tuning.H, h.z, 0.55f, 0.55f) }
            Ev.HOLD -> { sweep = 0f; kick = -1f }
            Ev.LET -> { shake = max(shake, 0.35f + min(0.6f, e.k)); kick = 1f; light(0.06f + 0.10f * min(1f, e.k), 0xFFA050) }
            Ev.GRAZE -> { val t = e.h!!.grade; shake = max(shake, if (t == 0) 1.1f else if (t == 1) 0.7f else 0.3f); if (t < 2) { light(if (t == 0) 0.32f else 0.14f, 0xC8F4FF); shock(0f, shipY, s.z + 2f, if (t == 0) 1.2f else 0.7f, 1.7f) }; glow = if (t == 0) 1.6f else 1f; spark = if (t == 2) 0.6f else 1f; sparkOf = e.h; sparkTier = t }
            Ev.SNAP -> { shake = max(shake, 1.2f); kick = 1.6f; burst = 0f; light(0.26f, 0xFFD070); shock(0f, shipY, s.z + 3f, 1.4f, 2.4f); glow = 1.6f }
            Ev.SHARD -> { shake = max(shake, 0.8f); light(0.34f, 0x80E8FF); shock(0f, shipY, s.z + 1f, 1.3f, 1.5f); won = 1f; glow = 1.8f }
            Ev.DIE -> { ship = 0f; wreckT = 0f; wreckZ = s.z; shake = 2.2f; light(0.9f, 0xFFB070); shock(0f, shipY, s.z, 1.6f, 1.1f) }
            Ev.BOOM -> { shake = 2.6f; light(1.3f, 0xFFE2B0); coreT = 0f; coreZ = e.h!!.z; for (i in 0..2) shock(0f, shipY + 8f * i, s.z + 4f + 20f * i, 1.1f, 0.9f + 0.3f * i)
                // the whole street goes with it, front after front, just ahead of you
                for (i in 0 until 16) scenes += Scene(r.nextInt() or 63, s.z + 45f + i * 15f + r.nextFloat() * 6f, if (i % 2 == 0) 1 else -1, 9f + r.nextFloat() * 22f, 62f); sceneZ = max(sceneZ, s.z + 290f) }
            Ev.OVER -> { shake = 2.0f; light(0.55f, 0xFFC860); for (i in 0..2) shock(0f, shipY, s.z + 2f + 14f * i, 1.2f, 0.9f + 0.5f * i); kick = 1f; race = 0f }
            Ev.SMASH -> { shake = max(shake, 1.35f); light(0.20f, 0xFFB050); shock(0f, shipY, s.z + 4f, 1.1f, 1.9f); glow = 1.2f }
            Ev.CALM -> { shake = 1.6f; light(0.30f, 0xFFE0B0); shock(0f, shipY, s.z + 10f, 1.4f, 1.3f) }
            else -> {}
        }
    }

    fun update(s: Sim, real: Float, dt: Float, w: Float) {
        time += real; val d = exp(-real * 7f); shake *= exp(-real * 4.2f); flash *= exp(-real * 8f); kick *= exp(-real * 7f); glow *= exp(-real * 3.5f)
        back += ((if (s.back) 1f else 0f) - back) * (1f - exp(-real * (if (s.back) 36f else 22f))); if (s.back) sweep += real * 4.2f else sweep = max(sweep, 2f)
        val b0 = s.brush; if (b0 != null) { sparkOf = b0; sparkTier = s.tier(min(b0.minGap, b0.gap(b0.t))).coerceAtMost(2); spark += (1f - spark) * (1f - exp(-real * 22f)) } else spark *= exp(-real * 5f)
        val lure = if (s.foe == null && s.back) s.prize() else null; val gold = s.back && (s.foe != null && s.foeAir >= 0f || lure != null && s.foresee(lure, 9f, 9f) < 0f); val left = if (lure != null) s.wait(lure) else s.need; val see = s.back && !s.dead && s.over <= 0f && (gold || left < 1.2f)
        ringPrize = lure != null; if (see) { val to = if (gold) 0f else left; ring = if (ringOn < 0.05f) to else ring + (to - ring) * (1f - exp(-real * 30f)) }; ringOn += ((if (see) (if (gold && ringGold > 0.5f) 0.25f else 1f) else 0f) - ringOn) * (1f - exp(-real * 16f)); ringGold = if (see && gold) ringGold + dt else 0f
        if (burst >= 0f) { burst += real; if (burst > 0.6f) burst = -1f }; rush += ((if (s.rush > 0f) 1f else 0f) - rush) * (1f - exp(-real * 14f)); won *= exp(-real * 3f)
        for (q in shocks) if (q.k > 0f) { q.r += q.grow * real; q.k -= real * 1.9f; if (q.k < 0f) q.k = 0f }
        low += ((if (s.fuel < 0.22f && !s.dead) 0.45f + 0.35f * sin(time * 9f) else 0f) - low) * (1f - exp(-real * 9f))
        grey += ((if (s.dead) 0.55f else 0f) - grey) * (1f - d); over += ((if (s.over > 0f) 1f else 0f) - over) * (1f - exp(-real * 9f)); full += ((if (s.drive >= 1f && !s.dead) 1f else 0f) - full) * (1f - exp(-real * 5f)); fringe = 0.004f + 0.022f * back + 0.02f * flash + 0.03f * max(max(over, 0.8f * rush), min(1f, s.ride))
        val to = s.district.toFloat() - min(1f, s.ride / 2.4f); if (hour < to) hour = min(to, hour + real * 0.6f)
        // while nothing can stop you, the day races past
        race = if (s.over > 0f) race + real * 1.25f else if (race > 0.01f) { val home = kotlin.math.ceil(race / HOURS.size) * HOURS.size; race += real * 5f; if (race >= home) 0f else race } else 0f
        colours(if (look >= 0f) look else max(0f, hour + race))
        // running back, the sun and the signs go cold by themselves: the colours that warn you must not drown in theirs
        if (back > 0.01f) { val l = sun[0] * 0.3f + sun[1] * 0.55f + sun[2] * 0.15f; val k = 0.85f * back; sun[0] += (l * 0.8f - sun[0]) * k; sun[1] += (l - sun[1]) * k; sun[2] += (l * 1.25f - sun[2]) * k; val n0 = neon[0]; neon[0] += (neon[2] - neon[0]) * k; neon[2] += (max(n0, 0.4f) - neon[2]) * k }
        if (coreT >= 0f) { coreT += dt * s.w.coerceAtLeast(0f); if (coreT > 3f) coreT = -1f }
        // the street blows up on its own as well
        while (sceneZ < s.z + 230f) { sceneZ += 13f + r.nextFloat() * 22f; val e = s.end; if (e != null && (e.kind == Kind.CORE || e.kind == Kind.VOID) && sceneZ > e.z - 110f && sceneZ < e.z + 20f) continue /* nothing harmless flies about in front of what kills */; scenes += Scene(r.nextInt(), sceneZ, if (r.nextBoolean()) 1 else -1, 18f + r.nextFloat() * 30f) }
        for (q in scenes) { if (!q.live && q.z - s.z < q.near) q.live = true else if (q.live) q.t = max(0f, q.t + dt * w) }; scenes.removeAll { it.z < s.z - 40f }
        if (wreckT >= 0f) { wreckT += dt * w; if (wreckT <= 0f) { wreckT = -1f; ship = 1f; trailN = 0 } }
        // how the craft moves in the air it cuts
        val b = 1f - exp(-real * 5f); shipX += (0.55f * sin(time * 0.9f) + 0.25f * sin(time * 2.3f) - shipX) * b; shipY += (Tuning.H + 0.25f * sin(time * 1.4f) - 0.35f * back - shipY) * b
        shipRoll += (-0.5f * cos(time * 0.9f) * 0.55f + 0.10f * sin(time * 3.1f) + (if (s.ride > 0f) 6.283f * smooth((2.1f - s.ride) / 0.9f) else 0f) - shipRoll) * (if (s.ride > 0f) 1f - exp(-real * 14f) else b); if (s.ride <= 0f && shipRoll > 4f) shipRoll -= 6.2831853f
        shipPitch += (0.10f * back - 0.05f * kick - shipPitch) * b
        for (k in 0..0) { val i = trailAt * 6; trail[i] = shipX; trail[i + 1] = shipY; trail[i + 2] = s.z; trail[i + 3] = shipRoll; trail[i + 4] = back; trailAt = (trailAt + 1) % TRAIL; trailN = min(TRAIL, trailN + 1) }
    }
    /** For pictures: the hour of this district, whatever is flown. */
    var look = -1f
    /** For pictures: as if time ran back, or not. */
    fun force(b: Float) { back = b; sweep = 2f }
    private fun smooth(x: Float): Float { val q = x.coerceIn(0f, 1f); return q * q * (3f - 2f * q) }

    fun camera(s: Sim, real: Float) {
        val q = if (shakeOn) shake * shake * 0.42f else 0f; val a = time * 47f
        val fast = max(max(min(1f, s.ride), over), 0.75f * rush); val f = 76f + 9f * back + 16f * fast + 5f * min(1.4f, (s.v - Tuning.V0) / 40f) - 2f * kick; fov += (f - fov) * (1f - exp(-real * 7f))
        ex = shipX * 0.35f + q * sin(a) ; ey = Tuning.H + 4.6f + q * sin(a * 1.31f + 1f) - 0.8f * fast; ez = -(13.5f - 2.2f * back + 3.5f * fast); tx = shipX * 0.15f + q * 0.8f * sin(a * 0.83f + 2f); ty = Tuning.H + 5.4f + q * 0.8f * sin(a * 1.13f)
        ty -= 8.5f * raise
        roll = -shipX * 1.6f + q * 2.2f * sin(a * 0.71f)
        if (menu > 0.001f) { val m = smooth(menu); val t = time * 0.16f; fun mix(x: Float, y: Float) = x + (y - x) * m
            ex = mix(ex, 5f * sin(t)); ey = mix(ey, Tuning.H + 1.4f + 1.2f * sin(t * 0.7f)); ez = mix(ez, -12.5f); tx = mix(tx, -0.5f * sin(t)); ty = mix(ty, Tuning.H + 5.5f); fov = mix(fov, 70f); roll = mix(roll, 7f * sin(t * 0.8f)) }
    }

    companion object {
        const val TRAIL = 26
        private fun c(vararg v: Double) = FloatArray(v.size) { v[it].toFloat() }
        val HOURS = arrayOf(
            Hour(c(0.055, 0.075, 0.20), c(0.62, 0.20, 0.085), c(3.4, 1.45, 0.45), c(0.16, 0.12, 0.23), c(0.10, 0.85, 0.75)),        // last hour of a hot day
            Hour(c(0.045, 0.02, 0.12), c(0.50, 0.055, 0.12), c(3.2, 0.50, 0.42), c(0.13, 0.07, 0.20), c(1.0, 0.72, 0.12)),        // red
            Hour(c(0.006, 0.018, 0.07), c(0.03, 0.13, 0.22), c(0.75, 1.75, 2.1), c(0.04, 0.07, 0.15), c(1.0, 0.12, 0.65)),       // a cold moon
            Hour(c(0.025, 0.07, 0.09), c(0.22, 0.38, 0.13), c(2.0, 2.5, 0.8), c(0.07, 0.13, 0.13), c(1.0, 0.35, 0.08)),          // poison
            Hour(c(0.12, 0.21, 0.44), c(0.66, 0.44, 0.42), c(3.4, 2.4, 1.7), c(0.20, 0.20, 0.30), c(0.08, 0.45, 1.0)))           // morning
    }
}
