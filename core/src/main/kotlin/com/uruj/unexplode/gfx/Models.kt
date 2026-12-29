package com.uruj.unexplode.gfx

import com.uruj.unexplode.sim.Hazard
import com.uruj.unexplode.sim.Kind
import com.uruj.unexplode.sim.Tuning
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt

/** Lists of pieces and of puffs. A piece is where it stands, when it breaks loose and how fast it then goes. The graphics chip does the rest from the time alone. */
class Pieces(most: Int, mostPuffs: Int) {
    val v = FloatArray(most * N); var n = 0; val p = FloatArray(mostPuffs * M); var m = 0
    /** The outside of the main body: middle x, middle y, half x, half z. */
    val box = FloatArray(4)
    fun clear() { n = 0; m = 0; box[0] = 0f; box[1] = 0f; box[2] = -1f; box[3] = -1f }
    fun put(x: Float, y: Float, z: Float, loose: Float, hx: Float, hy: Float, hz: Float, mat: Int, seed: Float, vx: Float = 0f, vy: Float = 0f, vz: Float = 0f, spin: Float = 0f, mode: Int = 0, hot: Float = 0f, extra: Float = 0f) {
        if ((n + 1) * N > v.size) return; val k = n++ * N
        v[k] = x; v[k + 1] = y; v[k + 2] = z; v[k + 3] = loose; v[k + 4] = hx; v[k + 5] = hy; v[k + 6] = hz; v[k + 7] = mat + 0.5f; v[k + 8] = vx; v[k + 9] = vy; v[k + 10] = vz; v[k + 11] = spin; v[k + 12] = mode.toFloat(); v[k + 13] = hot; v[k + 14] = seed; v[k + 15] = extra
    }
    /** [dust] 0 is fire and smoke, 1 is dust. */
    fun puff(x: Float, y: Float, z: Float, born: Float, vx: Float, vy: Float, vz: Float, size: Float, life: Float, dust: Float, rise: Float, seed: Float) {
        if ((m + 1) * M > p.size) return; val k = m++ * M
        p[k] = x; p[k + 1] = y; p[k + 2] = z; p[k + 3] = born; p[k + 4] = vx; p[k + 5] = vy; p[k + 6] = vz; p[k + 7] = size; p[k + 8] = seed; p[k + 9] = life; p[k + 10] = dust; p[k + 11] = rise
    }
    companion object { const val N = 16; const val M = 12 }
}

/** Turns an explosion of the rules into pieces. */
object Models {
    private const val NEVER = 999f
    private val C16 = cosh(1.6f) - 1f

    fun build(h: Hazard, o: Pieces) { o.clear(); val r = Random(h.seed.toLong()); when (h.kind) { Kind.TOWER, Kind.AVENUE -> tower(h, o, r); Kind.BRIDGE -> bridge(h, o, r); Kind.TRAIN -> train(h, o, r); Kind.SLAB -> slab(h, o, r); Kind.GEYSER -> geyser(h, o, r); Kind.CORE, Kind.VOID -> core(h, o, r); Kind.TEETH -> teeth(h, o, r); Kind.FAN -> fan(h, o, r); Kind.SHARD -> shard(o, r) } }
    private fun Random.f(a: Float, b: Float) = a + (b - a) * nextFloat()

    /** When a tower has tipped as far as [q]. */
    private fun whenLean(h: Hazard, q: Float): Float { val x = q / Hazard.CRIT * C16 + 1f; return ln(x + sqrt(x * x - 1f)) * h.at / 1.6f }

    private fun tower(h: Hazard, o: Pieces, r: Random) {
        val s = h.side.toFloat(); val thick = h.thick; val hz = h.half; val nx = 3; val nz = 2; val fl = 4.1f; val floors = (h.len / fl).toInt(); val style = r.nextFloat(); val rest = whenLean(h, Hazard.REST); val k = 1.6f / h.at
        o.box[0] = s * thick / 2; o.box[1] = h.len / 2; o.box[2] = thick / 2; o.box[3] = hz
        fun speed(t: Float) = Hazard.CRIT * k * sinh(k * t) / C16
        for (j in 0 until floors) for (i in 0 until nx) for (n in 0 until nz) {
            // measured from its foot at the street, which is what it turns about
            val x = s * (i + 0.5f) * thick / nx; val y = (j + 0.5f) * fl; val z = (n - 0.5f) * hz * 2f / nz; val low = j < 2
            var loose: Float; var vx: Float; var vy: Float; var vz: Float; var hot = 0f
            if (low) { loose = r.f(0f, 0.16f); vx = -s * r.f(1f, 9f) * (if (i == 0) 1f else 0.2f); vy = r.f(-1f, 2.5f); vz = (if (n == 0) -1 else 1) * r.f(1f, 9f); hot = 1.3f }
            else {
                // it breaks where it meets the houses on the other side, or when it lies on the ground
                loose = rest; var a = 0.35f; while (a < Hazard.REST) { val wx = s * Tuning.STREET + x * cos(a) - y * s * sin(a); if (wx * -s > Tuning.STREET - 1.5f) { loose = whenLean(h, a); break }; a += 0.02f }
                val t = loose; val q = s * min(Hazard.REST, Hazard.CRIT * (cosh(k * t) - 1f) / C16); val w = s * speed(t) * 0.55f; val rx = x * cos(q) - y * sin(q); val ry = x * sin(q) + y * cos(q)
                vx = -w * ry * 0.35f + r.f(-4f, 4f); vy = w * rx * 0.45f + r.f(0f, 8f); vz = r.f(-9f, 9f); hot = 0.5f
            }
            o.put(x, y, z, loose, thick / nx / 2, fl / 2, hz / nz, 1, r.nextFloat(), vx, vy, vz, r.f(-1.1f, 1.1f), hot = hot, extra = style)
        }
        // plates and glass that rain off it while it goes
        for (i in 0 until 150) {
            val y = r.f(3f, h.len - 2f); val face = r.nextInt(3); val x = if (face == 0) -s * 0.15f else s * r.f(0f, thick); val z = if (face == 0) r.f(-hz, hz) else if (face == 1) -hz - 0.15f else hz + 0.15f; val t = if (r.nextFloat() < 0.35f) r.f(0f, 0.35f) else r.f(0.2f, h.at * 1.25f)
            val q = s * min(Hazard.REST, Hazard.CRIT * (cosh(k * t) - 1f) / C16); val w = s * speed(t); val ry = x * sin(q) + y * cos(q); val rx = x * cos(q) - y * sin(q); val g = r.nextFloat() < 0.6f
            o.put(x, y, z, t, if (face == 0) 0.12f else r.f(0.25f, 1.0f), r.f(0.3f, 1.3f), if (face == 0) r.f(0.25f, 1.0f) else 0.12f, if (g) 2 else 0, r.nextFloat(), -w * ry * 0.8f - s * r.f(0f, 7f), w * rx * 0.8f + r.f(-2f, 5f), r.f(-8f, 8f), r.f(-7f, 7f), hot = if (g) 0.7f else 1.2f)
        }
        // the charge at its foot
        val fx = s * (Tuning.STREET - 1f)
        for (i in 0 until 16) o.puff(fx + r.f(-1f, 3f) * s, r.f(1f, 9f), r.f(-hz, hz), r.f(0f, 0.12f), -s * r.f(4f, 20f), r.f(0f, 13f), r.f(-13f, 13f), r.f(3.5f, 7f), r.f(1.1f, 2.4f), 0f, r.f(1f, 4f), r.nextFloat())
        for (i in 0 until 9) o.puff(fx, r.f(0f, 5f), r.f(-hz, hz), r.f(0.1f, 0.6f), -s * r.f(5f, 22f), r.f(0f, 3f), r.f(-16f, 16f), r.f(4f, 8f), r.f(1.8f, 3.4f), 1f, 0.6f, r.nextFloat())
        // smoke that it drags along, and the cloud where it strikes
        for (i in 0 until 10) { val y = r.f(8f, h.len * 0.8f); val t = r.f(0.1f, h.at); val q = s * Hazard.CRIT * (cosh(k * t) - 1f) / C16; o.puff(s * Tuning.STREET - y * sin(q) + s * 2f, y * cos(q), r.f(-hz, hz), t, -s * 3f, 2f, r.f(-4f, 4f), r.f(2.5f, 5f), r.f(0.9f, 1.8f), if (i % 3 == 0) 0f else 1f, 1.5f, r.nextFloat()) }
        for (i in 0 until 16) { val x = -s * r.f(2f, Tuning.STREET); o.puff(x, r.f(1f, 14f) * (if (x * -s > 10f) 1f else 0.3f), r.f(-hz, hz), whenLean(h, 1.0f) + r.f(0f, 0.35f), r.f(-10f, 10f), r.f(1f, 10f), r.f(-16f, 16f), r.f(4f, 8f), r.f(1.2f, 2.6f), if (i % 3 == 0) 0f else 1f, 1.5f, r.nextFloat()) }
    }

    private fun bridge(h: Hazard, o: Pieces, r: Random) {
        val w = Tuning.STREET + 1f; val top = 40f; val nx = 8; val ny = 11; val cx = 2 * w / nx; val cy = top / ny; val style = r.nextFloat(); o.box[0] = 0f; o.box[1] = top / 2; o.box[2] = w; o.box[3] = h.half * 0.8f
        for (j in 0 until ny) for (i in 0 until nx) for (n in 0..1) {
            val x = -w + (i + 0.5f) * cx; val y = (j + 0.5f) * cy; val z = (n - 0.5f) * h.half * 0.8f; val far = hypot(x, y - Tuning.H)
            o.put(x, y, z, 0f, cx / 2, cy / 2, h.half * 0.4f, 1, r.nextFloat(), r.f(1.0f, 1.5f), 0f, (if (n == 0) -1 else 1) * r.f(0.1f, 0.8f), r.f(-1f, 1f), 1, 1.6f * max(0.25f, 1f - far / 26f), style)
        }
        for (i in 0 until 170) { val a = r.f(0f, 6.283f); val d = r.f(0.5f, 17f); val x = (cos(a) * d).coerceIn(-w, w); val y = max(0.5f, Tuning.H + sin(a) * d); o.put(x, y, r.f(-4f, 4f), 0f, r.f(0.15f, 0.8f), r.f(0.15f, 0.8f), r.f(0.15f, 0.7f), if (i % 3 == 0) 2 else 0, r.nextFloat(), r.f(1.05f, 2.4f), 0f, r.f(-1.6f, 1.6f), r.f(-6f, 6f), 1, 1.6f) }
        for (i in 0 until 22) { val a = i / 22f * 6.283f + r.f(-0.1f, 0.1f); val sp = r.f(20f, 44f); o.puff(cos(a) * 2f, max(1f, Tuning.H + sin(a) * 2f), r.f(-3f, 3f), h.a * 0.6f + r.f(0f, 0.08f), cos(a) * sp, sin(a) * sp, r.f(-8f, 8f), r.f(3f, 5.5f), r.f(0.8f, 1.8f), if (i % 4 == 3) 1f else 0f, 1f, r.nextFloat()) }
    }

    /** A hole in a front, with everything that flew out of it. */
    private fun burst(o: Pieces, r: Random, s: Float, y: Float, wide: Float, tall: Float, n: Int, sx: Float, sy: Float) {
        for (i in 0 until n) { val yy = y + r.f(-tall, tall); val z = r.f(-wide, wide); val g = i % 3 == 0; o.put(s * (Tuning.STREET - r.f(-0.2f, 1.5f)), yy, z, 0f, r.f(0.15f, 0.9f), r.f(0.15f, 0.9f), r.f(0.15f, 0.9f), if (g) 2 else 0, r.nextFloat(), -s * r.f(2f, sx), r.f(-3f, sy) + (yy - y), r.f(-9f, 9f), r.f(-6f, 6f), 3, 1.5f) }
    }

    private fun train(h: Hazard, o: Pieces, r: Random) {
        val cars = 3; val l = h.len / cars; val hy = h.thick / 2
        for (c in 0 until cars) { val x = (c - 1) * l; o.put(x, 0.2f, 0f, NEVER, l / 2 - 0.35f, hy - 0.3f, 2.6f, 5, r.nextFloat()); o.put(x, -hy + 0.3f, 0f, NEVER, l / 2 - 0.9f, 0.45f, 1.6f, 7, r.nextFloat()); o.put(x, hy - 0.05f, 0f, NEVER, l / 2 - 1.2f, 0.25f, 1.2f, 7, r.nextFloat()); if (c < 2) o.put(x + l / 2, 0f, 0f, NEVER, 0.5f, hy - 0.8f, 1.3f, 7, r.nextFloat()) }
        for (e in intArrayOf(-1, 1)) { o.put(e * (h.len / 2 - 0.25f), 0f, 0f, NEVER, 0.14f, hy - 0.7f, 2.4f, 3, r.nextFloat(), extra = 1f); o.put(0f, e * (hy - 0.35f), -2.62f, NEVER, h.len / 2 - 0.4f, 0.17f, 0.06f, 3, r.nextFloat(), extra = 0.8f) }
        // it tears chunks of the house with it
        for (i in 0 until 60) { val s = h.side.toFloat(); o.put(s * r.f(-h.len * 0.2f, h.len * 0.8f), r.f(-4f, 4f), r.f(-2.5f, 2.5f), r.f(0.05f, h.out), r.f(0.12f, 0.6f), r.f(0.12f, 0.6f), r.f(0.12f, 0.6f), if (i % 4 == 0) 2 else 0, r.nextFloat(), -s * h.b * r.f(0.3f, 0.8f), r.f(-3f, 7f), r.f(-6f, 6f), r.f(-6f, 6f), hot = 1.4f) }
        val s = h.side.toFloat(); burstPuffs(o, r, s, Tuning.H, h)
    }
    private fun burstPuffs(o: Pieces, r: Random, s: Float, y: Float, h: Hazard) {
        val t0 = max(0f, (h.a - h.len / 2 - Tuning.STREET) / h.b) * 0.75f
        for (i in 0 until 18) o.puff(s * Tuning.STREET, y + r.f(-3f, 3f), r.f(-3f, 3f), t0 + r.f(0f, 0.15f), -s * r.f(6f, 30f), r.f(-6f, 12f), r.f(-10f, 10f), r.f(2.5f, 5.5f), r.f(0.9f, 1.9f), if (i % 3 == 2) 1f else 0f, 1.5f, r.nextFloat())
        for (i in 0 until 12) { val t = t0 + i * 0.09f; val x = s * (h.a - h.b * t + h.len / 2); o.puff(x, y + r.f(-1f, 1.5f), r.f(-1.5f, 1.5f), t, -s * 6f, 1f, r.f(-2f, 2f), r.f(2f, 3.6f), r.f(0.6f, 1.3f), 0f, 2f, r.nextFloat()) }
    }

    private fun slab(h: Hazard, o: Pieces, r: Random) {
        val hx = h.len / 2; val hy = h.thick / 2; val n = 6; val land = sqrt(2 * (h.a - hy - 0.4f) / Tuning.G); val vy = Tuning.G * land; o.box[2] = -1f
        for (i in 0 until n) for (j in 0..1) for (k in 0..1) o.put(-hx + (i + 0.5f) * h.len / n, (j - 0.5f) * hy, (k - 0.5f) * h.half, land, h.len / n / 2, hy / 2, h.half / 2, if (j == 1) 1 else 0, r.nextFloat(), r.f(-6f, 6f), r.f(1f, 5f), r.f(-6f, 6f), r.f(-0.8f, 0.8f), hot = 0.8f, extra = 0.7f)
        // what stood on the roof: tanks, boxes, a sign
        for (i in 0 until 7) { val hh = r.f(0.6f, 1.9f); o.put(r.f(-hx + 1.5f, hx - 1.5f), hy + hh, r.f(-3f, 3f), land * r.f(0.9f, 1f), r.f(0.5f, 1.6f), hh, r.f(0.5f, 1.4f), 7, r.nextFloat(), r.f(-9f, 9f), r.f(3f, 10f), r.f(-9f, 9f), r.f(-3f, 3f)) }
        for (e in intArrayOf(-1, 1)) o.put(0f, -hy * 0.9f, e * (h.half - 0.1f), land, hx, 0.16f, 0.14f, 3, r.nextFloat(), extra = 0.8f); for (e in intArrayOf(-1, 1)) o.put(e * hx, 0f, 0f, land, 0.14f, hy, h.half * 0.9f, 3, r.nextFloat(), extra = 0.6f)
        for (i in 0 until 110) { val t = r.f(0f, land); o.put(r.f(-hx, hx), hy + r.f(-1f, 1f), r.f(-h.half, h.half), t, r.f(0.12f, 0.7f), r.f(0.12f, 0.7f), r.f(0.12f, 0.7f), if (i % 3 == 0) 2 else 0, r.nextFloat(), r.f(-7f, 7f), -Tuning.G * t * r.f(0.2f, 0.7f), r.f(-6f, 6f), r.f(-6f, 6f), hot = 1.3f) }
        for (i in 0 until 14) { val t = i / 14f * land; o.puff(r.f(-hx, hx), h.a - 0.5f * Tuning.G * t * t + hy, r.f(-4f, 4f), t, 0f, -3f, 0f, r.f(2.5f, 5f), r.f(0.8f, 1.5f), if (i % 3 == 0) 1f else 0f, 2f, r.nextFloat()) }
        for (i in 0 until 18) { val a = r.f(0f, 6.283f); o.puff(cos(a) * hx * 0.7f, r.f(0f, 2f), sin(a) * 5f, land + r.f(0f, 0.08f), cos(a) * r.f(10f, 26f), r.f(1f, 6f), sin(a) * r.f(10f, 24f), r.f(3f, 6f), r.f(1f, 2.2f), if (i % 4 == 0) 0f else 1f, 0.8f, r.nextFloat()) }
    }

    private fun geyser(h: Hazard, o: Pieces, r: Random) {
        val hx = h.len / 2; val hy = h.thick / 2; val n = 5; val land = 2 * h.b / Tuning.G; o.box[2] = -1f
        for (i in 0 until n) for (k in 0..1) { o.put(-hx + (i + 0.5f) * h.len / n, hy * 0.5f, (k - 0.5f) * h.half, land, h.len / n / 2, hy * 0.5f, h.half / 2, 6, r.nextFloat(), hot = 0.6f); o.put(-hx + (i + 0.5f) * h.len / n + r.f(-0.4f, 0.4f), -hy * 0.45f, (k - 0.5f) * h.half * 0.9f, land, h.len / n / 2 * r.f(0.7f, 1f), hy * 0.55f, h.half / 2 * r.f(0.7f, 1f), 0, r.nextFloat(), hot = 0.6f) }
        for (e in intArrayOf(-1, 1)) o.put(e * hx * 0.72f, hy + 2.6f, 0f, land, 0.10f, 2.8f, 0.10f, 7, r.nextFloat()); for (e in intArrayOf(-1, 1)) o.put(e * hx * 0.72f, hy + 5.4f, 0f, land, 0.5f, 0.16f, 0.4f, 3, r.nextFloat(), extra = 1f)
        // its edges say what happens if you let go now, as with everything that can hit you
        for (e in intArrayOf(-1, 1)) { o.put(0f, -hy + 0.02f, e * (h.half - 0.05f), land, hx, 0.14f, 0.16f, 3, r.nextFloat(), extra = 0.8f); o.put(0f, hy - 0.05f, e * (h.half - 0.02f), land, hx, 0.09f, 0.10f, 3, r.nextFloat(), extra = 0.5f); o.put(e * (hx - 0.05f), -hy + 0.02f, 0f, land, 0.14f, 0.14f, h.half, 3, r.nextFloat(), extra = 0.8f) }
        // earth and pipes under it never climb higher than it does
        for (i in 0 until 130) o.put(r.f(-hx, hx) * 0.9f, r.f(-3f, 0f) - hy, r.f(-h.half, h.half), 0f, r.f(0.15f, 0.9f), r.f(0.15f, 0.8f), r.f(0.15f, 0.9f), if (i % 6 == 0) 7 else 0, r.nextFloat(), r.f(-5f, 5f), h.b * r.f(0.2f, 0.86f), r.f(-5f, 5f), r.f(-5f, 5f), hot = 1.6f)
        for (i in 0 until 24) o.puff(r.f(-hx, hx) * 0.7f, r.f(0f, 2f), r.f(-4f, 4f), r.f(0f, 0.25f), r.f(-6f, 6f), h.b * r.f(0.4f, 1.9f), r.f(-6f, 6f), r.f(2.5f, 5.5f), r.f(0.9f, 2f), if (i % 3 == 0) 1f else 0f, 1f, r.nextFloat())
    }

    /** What stands round the core and the void: two masts, and the gate you fly through. What burns in it is one smooth shape of its own, not made of pieces. */
    private fun core(h: Hazard, o: Pieces, r: Random) {
        o.box[2] = -1f
        fun put(x: Float, y: Float, z: Float, hx: Float, hy: Float, hz: Float, mat: Int, light: Float = 0f) = o.put(x, y, z, NEVER, hx, hy, hz, mat, 0.5f, mode = 3, extra = light)
        for (e in intArrayOf(-1, 1)) { val x = e * (Tuning.STREET - 0.7f); put(x, 31f, 0f, 1.0f, 31f, 1.5f, 7); for (z in intArrayOf(-1, 1)) put(x - e * 1.02f, 31f, z * 0.9f, 0.05f, 30f, 0.10f, 3, 0.35f); for (j in 0..3) { put(x - e * 0.5f, 14f + j * 13f, 0f, 1.7f, 0.9f, 2.1f, 7); put(x - e * 2.22f, 14f + j * 13f, 0f, 0.05f, 0.22f, 1.5f, 3, 0.8f) } }
        // three ribs with their lights on the inside: what may come down to their lintel is what may come down to you
        val top = Tuning.H + Tuning.R + 0.35f
        for (z in intArrayOf(-1, 0, 1)) { val d = z * h.half; put(0f, top + 0.42f, d, 9.0f, 0.28f, 0.55f, 7); put(0f, top, d, 7.0f, 0.13f, 0.30f, 3, 1.3f)
            for (e in intArrayOf(-1, 1)) { put(e * 8.0f, top / 2, d, 0.78f, top / 2 + 0.3f, 0.85f, 7); put(e * 8.75f, 2.2f, d, 0.75f, 2.2f, 1.2f, 7); put(e * 7.14f, top / 2, d, 0.08f, top / 2, 0.26f, 3, 1.0f); put(e * 8.4f, top + 0.55f, d, 0.9f, 0.55f, 0.95f, 7) } }
        for (e in intArrayOf(-1, 1)) { put(e * 7.35f, top + 0.35f, 0f, 0.35f, 0.35f, h.half, 7); put(e * 7.05f, top, 0f, 0.07f, 0.07f, h.half, 3, 0.8f) }
        for (i in 0 until 12) { val a = r.f(0f, 6.283f); o.puff(cos(a) * 8f, Tuning.CORE_Y + sin(a) * 8f, 0f, r.f(0f, 0.3f), cos(a) * 24f, sin(a) * 24f, r.f(-14f, 14f), r.f(4f, 7f), r.f(1.2f, 2f), 0f, 1f, r.nextFloat()) }
    }

    /** Two rows of crystals that grow out of the fronts. They point at your line, and they meet when you hold. */
    private fun teeth(h: Hazard, o: Pieces, r: Random) {
        o.box[2] = -1f; val step = 3.3f
        for (s in intArrayOf(-1, 1)) {
            for (i in 0 until 6) { val y = 1.2f + (i + (if (s > 0) 0.5f else 0f)) * step; for (k in 0..2) { val l = 7.6f + r.f(0f, 0.6f); val th = r.f(1.45f, 1.95f) * (if (k == 0) 1f else r.f(0.35f, 0.65f)); o.put(s * (l + (if (k == 0) 0f else r.f(0.8f, 2.6f))), y + (if (k == 0) 0f else step * r.f(0.3f, 0.7f)), (if (k == 0) r.f(-0.5f, 0.5f) else r.f(-2.2f, 2.2f)), NEVER, l, th, th * r.f(0.8f, 1.2f), 8, r.nextFloat()) } }
            // the seam in the front they come out of
            o.put(s * (Tuning.STREET - 0.1f), 11f, 0f, NEVER, 0.9f, 11.4f, 3.2f, 7, r.nextFloat(), mode = 3); for (e in intArrayOf(-1, 1)) o.put(s * (Tuning.STREET - 1.05f), 11f, e * 3.0f, NEVER, 0.10f, 11.4f, 0.16f, 3, r.nextFloat(), mode = 3, extra = 0.7f)
        }
    }

    /** A piece of time: a star of light that turns, with splinters of glass around it. */
    private fun shard(o: Pieces, r: Random) {
        o.box[2] = -1f; for (k in 0..2) { val l = if (k == 0) 1.7f else 0.85f; o.put(0f, 0f, 0f, NEVER, if (k == 1) l else 0.06f, if (k == 0) l else 0.06f, if (k == 2) l else 0.06f, 3, r.nextFloat(), extra = 1f) }
        for (i in 0 until 7) { val a = i / 7f * 6.283f; val d = r.f(1.0f, 1.6f); o.put(cos(a) * d, sin(a) * d, r.f(-0.7f, 0.7f), NEVER, r.f(0.03f, 0.08f), r.f(0.03f, 0.08f), r.f(0.03f, 0.08f), if (i % 2 == 0) 3 else 2, r.nextFloat(), extra = 0.7f) }
    }

    /** A turbine that broke loose: four blades on a hub over the road. */
    private fun fan(h: Hazard, o: Pieces, r: Random) {
        o.box[2] = -1f; val w = Tuning.WIDE; val l = Tuning.BLADE
        for (q in 0..3) { val cx = if (q == 0) 1f else if (q == 2) -1f else 0f; val cy = if (q == 1) 1f else if (q == 3) -1f else 0f
            fun box(d: Float, side: Float, z: Float, along: Float, across: Float, deep: Float, m: Int, ex: Float = 0f) = o.put(cx * d - cy * side, cy * d + cx * side, z, NEVER, if (cx != 0f) along else across, if (cx != 0f) across else along, deep, m, r.nextFloat(), extra = ex)
            box(l * 0.36f, 0f, 0f, l * 0.36f - 0.8f, w * 0.62f, 0.95f, 9); box(l * 0.60f, 0f, 0.1f, l * 0.40f - 0.05f, w, 0.55f, 9); for (e in intArrayOf(-1, 1)) box(l * 0.56f, e * (w - 0.08f), -0.5f, l * 0.42f, 0.10f, 0.16f, 3, 0.9f); box(l - 0.14f, 0f, 0f, 0.14f, w, 0.62f, 3, 1f)
        }
        o.put(0f, 0f, 0.1f, NEVER, 1.5f, 1.5f, 1.0f, 9, 0.5f)
        // the frame it hung in, torn on one side
        for (e in intArrayOf(-1, 1)) { for (j in 0 until 9) o.put(e * (Tuning.STREET - 0.4f), 2.5f + j * 5f, 2.6f, NEVER, 0.9f, 2.45f, 0.9f, 7, r.nextFloat(), mode = 3); o.put(e * 7.4f, Tuning.HUB, 2.6f, NEVER, 6.4f, 0.55f, 0.5f, 7, r.nextFloat(), mode = 3); o.put(e * 7.4f, Tuning.HUB + 0.62f, 2.0f, NEVER, 6.2f, 0.07f, 0.07f, 3, r.nextFloat(), mode = 3, extra = 0.5f) }
        for (i in 0 until 60) { val a = r.f(0f, 6.283f); val d = r.f(1f, 13f); o.put(cos(a) * d, Tuning.HUB + sin(a) * d, r.f(-1f, 3f), r.f(0f, 0.2f), r.f(0.1f, 0.5f), r.f(0.1f, 0.5f), r.f(0.1f, 0.5f), if (i % 3 == 0) 2 else 7, r.nextFloat(), cos(a) * r.f(3f, 16f), sin(a) * r.f(3f, 16f), r.f(-10f, 10f), r.f(-7f, 7f), 3, 1.5f) }
        for (i in 0 until 16) { val a = r.f(0f, 6.283f); o.puff(cos(a) * 2f, Tuning.HUB + sin(a) * 2f, 1f, r.f(0f, 0.12f), cos(a) * r.f(6f, 26f), sin(a) * r.f(6f, 26f), r.f(-10f, 10f), r.f(3f, 6f), r.f(0.9f, 1.8f), if (i % 3 == 2) 1f else 0f, 2f, r.nextFloat()) }
    }

    /** Harmless: somewhere up a house front something blows out. It makes the whole street part of it. */
    fun scene(o: Pieces, seed: Int, s: Float, y: Float) {
        o.clear(); val r = Random(seed.toLong()); burst(o, r, s, y, 6f, 4f, 64, 6.5f, 6f)
        for (i in 0 until 12) o.puff(s * Tuning.STREET, y + r.f(-3f, 3f), r.f(-5f, 5f), r.f(0f, 0.2f), -s * r.f(3f, 13f), r.f(-3f, 9f), r.f(-9f, 9f), r.f(3.5f, 7f), r.f(1.2f, 2.6f), if (i % 3 == 2) 1f else 0f, 3f, r.nextFloat())
    }

    /** You, in pieces. It can be put together again like everything else. */
    fun wreck(o: Pieces, x: Float, y: Float) {
        o.clear(); val r = Random(11); for (i in 0 until 46) o.put(x + r.f(-2f, 2f), y + r.f(-0.3f, 0.4f), r.f(-2f, 1.5f), 0f, r.f(0.08f, 0.55f), r.f(0.04f, 0.16f), r.f(0.10f, 0.6f), if (i % 3 == 0) 2 else 7, r.nextFloat(), r.f(-13f, 13f), r.f(-3f, 13f), r.f(6f, 34f), r.f(-9f, 9f), 3, 2f)
        for (i in 0 until 14) o.puff(x, y, 0f, r.f(0f, 0.08f), r.f(-13f, 13f), r.f(-6f, 14f), r.f(4f, 30f), r.f(1.5f, 3.6f), r.f(0.8f, 1.8f), if (i % 4 == 3) 1f else 0f, 2f, r.nextFloat())
    }

    /** The houses on both sides of 48 metres of street, with a gap wherever a tower of the rules stands. */
    fun houses(o: Pieces, r: Random, len: Float, gaps: List<FloatArray>) {
        o.clear(); o.box[2] = -1f
        for (s in intArrayOf(-1, 1)) {
            var z = 0f
            while (z < len - 0.5f) {
                var d = min(len - z, r.f(11f, 19f)); if (len - z - d < 5f) d = len - z; val g = gaps.firstOrNull { it[0].toInt() == s && z < it[2] && z + d > it[1] }
                if (g != null) { if (z >= g[1] - 2.5f) { z = max(z + 0.1f, g[2]); continue }; d = g[1] - z }
                val hh = r.f(26f, 58f) * (if (r.nextFloat() < 0.22f) 1.6f else 1f); val w = r.f(13f, 18f); val style = r.nextFloat(); val seed = r.nextFloat(); val m = z + d / 2; val x = s * (Tuning.STREET + w / 2)
                o.put(x, hh / 2, m, NEVER, w / 2, hh / 2, d / 2 - 0.06f, 1, seed, extra = style)
                // ledges, a crown and what stands on it, so no house is just a box
                if (r.nextFloat() < 0.75f) { var y = r.f(4.5f, 8f); while (y < hh) { o.put(s * (Tuning.STREET - 0.25f), y, m, NEVER, 0.45f, 0.22f, d / 2 - 0.02f, 0, seed); y += r.f(9f, 19f) } }
                if (r.nextFloat() < 0.6f) { val k = r.f(0.45f, 0.8f); val h2 = r.f(5f, 16f); o.put(x + s * 1f, hh + h2 / 2, m, NEVER, w / 2 * k, h2 / 2, d / 2 * k, 1, seed, extra = style); if (r.nextFloat() < 0.5f) o.put(x, hh + h2 + 5f, m, NEVER, 0.16f, 5f, 0.16f, 7, seed) }
                o.put(s * (Tuning.STREET + 0.3f), hh + 0.5f, m, NEVER, 0.5f, 0.55f, d / 2, 0, seed)
                // signs stand out over the pavement
                if (r.nextFloat() < 0.45f) { val y = r.f(7f, 24f); val th = r.f(2f, 5.5f); val zz = m + r.f(-d / 3, d / 3); o.put(s * (Tuning.STREET - 1.25f), y, zz, NEVER, 0.95f, th, 0.18f, 7, seed); o.put(s * (Tuning.STREET - 1.25f), y, zz - 0.22f, NEVER, 0.75f, th - 0.2f, 0.05f, 3, seed, extra = r.nextFloat()) }
                if (r.nextFloat() < 0.35f) o.put(s * (Tuning.STREET - 0.08f), r.f(5f, 12f), m, NEVER, 0.1f, 0.16f, d / 2 - 0.5f, 3, seed, extra = r.nextFloat() * 0.6f)
                z += d
            }
            var l = r.f(0f, 8f); while (l < len) { o.put(s * 9.6f, 3.2f, l, NEVER, 0.09f, 3.2f, 0.09f, 7, 0.5f); o.put(s * 8.9f, 6.4f, l, NEVER, 0.8f, 0.08f, 0.14f, 7, 0.5f); o.put(s * 8.4f, 6.28f, l, NEVER, 0.32f, 0.05f, 0.12f, 3, 0.5f, extra = 0.9f); l += 24f }
        }
    }
}
