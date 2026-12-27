package com.uruj.unexplode.audio

import com.badlogic.gdx.Gdx
import com.uruj.unexplode.PcmOut
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Sound obeys the same clock as the city. Explosions and music are played along a needle that [flow] pushes forward or pulls back,
 * so while you hold, every blast is heard backwards into the silence before it, and goes off again when you let go. Your own sounds never turn round.
 */
class AudioEngine(private val out: PcmOut) {
    private class Clip(val rate: Int, val left: ShortArray, val right: ShortArray) { val frames get() = left.size }
    private class Voice { var clip: Clip? = null; var pos = 0.0; var step = 1.0; var gl = 0f; var gr = 0f; var world = false; var least = 0.0; var born = 0L }
    private class Order(val name: String, val gain: Float, val semis: Float, val pan: Float, val wait: Float, val world: Boolean)
    private val clips = ConcurrentHashMap<String, Clip>(); private val voices = Array(40) { Voice() }; private val queue = ConcurrentLinkedQueue<Order>()
    private var thread: Thread? = null; @Volatile private var alive = false; @Volatile private var asleep = false; private val lock = Object()

    @Volatile var musicOn = true; @Volatile var soundOn = true
    /** 1 forward, below 0 back, 0 stands still. */
    @Volatile var flow = 1f
    /** How much of the music plays, 0 to 1. It grows with your nerve. */
    @Volatile var heat = 0f
    /** The hum of time running back, 0 or 1, and how high it sings: higher when the fuel runs out. */
    @Volatile var hum = 0f; @Volatile var pitch = 1f
    @Volatile var wind = 0f; @Volatile var volume = 1f
    /** 1 is clear; lower puts everything behind a wall. */
    @Volatile var clear = 1f

    fun start() { if (alive) return; alive = true; thread = Thread({ loadAll(); run() }, "unexplode-audio").apply { isDaemon = true; priority = Thread.MAX_PRIORITY; start() } }
    fun sleep() { asleep = true }
    fun wake() { synchronized(lock) { asleep = false; lock.notifyAll() } }
    fun close() { alive = false; wake(); thread?.join(600); out.close() }
    /** Yours: a graze, a tap. [semis] shifts the pitch, [pan] -1 to 1. */
    fun play(name: String, gain: Float = 1f, semis: Float = 0f, pan: Float = 0f) { if (soundOn && !asleep) queue.add(Order(name, gain, semis, pan, 0f, false)) }
    /** Of the city: runs back with it. [wait] is counted on the city's clock. */
    fun blast(name: String, gain: Float = 1f, semis: Float = 0f, pan: Float = 0f, wait: Float = 0f) { if (soundOn && !asleep) queue.add(Order(name, gain, semis, pan, wait, true)) }
    /** The city falls silent. */
    fun hush() { queue.add(Order("", 0f, 0f, 0f, 0f, true)) }
    @Volatile private var again = false
    fun fromTheTop() { again = true }

    private fun loadAll() { for (n in LAYERS + FX) { try { clips[n] = read(n) } catch (e: Throwable) { Gdx.app.error("Unexplode", "sound $n: $e") }; if (!alive) return } }
    private fun read(n: String): Clip { val b = java.nio.ByteBuffer.wrap(Gdx.files.internal("audio/$n.sra").readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN); b.int; val ch = b.int; val rate = b.int; val frames = b.int; val c = Array(ch) { decode(b, frames) }; return Clip(rate, c[0], c[ch - 1]) }
    private fun decode(b: java.nio.ByteBuffer, frames: Int): ShortArray {
        val o = ShortArray(frames); var p = 0; var ix = 0; var i = 0
        while (i < frames) { val by = b.get().toInt(); for (k in 0..1) { if (i >= frames) break; val c = (by shr (4 * k)) and 15; val st = STEP[ix]; var v = st shr 3; if (c and 4 != 0) v += st; if (c and 2 != 0) v += st shr 1; if (c and 1 != 0) v += st shr 2; p = (if (c and 8 != 0) p - v else p + v).coerceIn(-32768, 32767); ix = (ix + IDX[c and 7]).coerceIn(0, 88); o[i++] = p.toShort() } }
        return o
    }

    private fun run() {
        val n = 384; val rate = out.rate.toFloat(); val buf = ShortArray(n * 2); val l = FloatArray(n); val r = FloatArray(n); val f = FloatArray(n)
        var fl = 0f; var at = 0.0; val lay = FloatArray(LAYERS.size); var humG = 0f; var humAt = 0.0; var humP = 1f; var windG = 0f; var lw = 0f; var lw2 = 0f; var seed = 12345; var vol = 0f; var master = 0f; var squeeze = 1f; var cut = 1f; var a1 = 0f; var a2 = 0f; var b1 = 0f; var b2 = 0f; var count = 0L
        while (alive) {
            if (asleep) { out.pause(); synchronized(lock) { while (asleep && alive) lock.wait() }; if (!alive) break; out.resume(); master = 0f }
            if (again) { again = false; at = 0.0 }
            while (true) {
                val q = queue.poll() ?: break; if (q.name.isEmpty()) { for (v in voices) if (v.world) v.clip = null; continue }
                val c = clips[q.name] ?: continue; var v = voices[0]; for (o in voices) { if (o.clip == null) { v = o; break }; if (o.born < v.born) v = o }
                v.clip = c; v.step = c.rate / rate * 2.0.pow(q.semis / 12.0); v.world = q.world; v.pos = -q.wait.toDouble() * c.rate * 2.0.pow(q.semis / 12.0); v.least = v.pos; v.born = count++
                v.gl = q.gain * cos((q.pan + 1) * PI.toFloat() / 4) * 1.2f; v.gr = q.gain * sin((q.pan + 1) * PI.toFloat() / 4) * 1.2f
            }
            val k = 1f - exp(-n / rate * 10f); val slowK = 1f - exp(-n / rate * 2.2f); humG += ((if (soundOn) hum else 0f) - humG) * (1f - exp(-n / rate * 22f)); humP += (pitch - humP) * k; windG += ((if (soundOn) wind else 0f) - windG) * k; vol += (volume - vol) * k
            for (i in lay.indices) { val w = if (!musicOn) 0f else MIX[i] * smooth((heat * (LAYERS.size) - i + 1f)); lay[i] += (w - lay[i]) * slowK }
            val to = flow; for (i in 0 until n) { fl += (to - fl) * 0.0011f; f[i] = fl }
            l.fill(0f); r.fill(0f)
            for (v in voices) {
                val c = v.clip ?: continue; val end = c.frames - 1; var p = v.pos; val L = c.left; val R = c.right
                for (i in 0 until n) { if (p >= 0 && p < end) { val a = p.toInt(); val q = (p - a).toFloat(); l[i] += (L[a] + (L[a + 1] - L[a]) * q) * v.gl; r[i] += (R[a] + (R[a + 1] - R[a]) * q) * v.gr }; p += if (v.world) v.step * f[i] else v.step; if (p < v.least) p = v.least }
                v.pos = p; if (p > end + (if (v.world) c.rate * 3.0 else 0.0)) v.clip = null          // what is over for the city can still be called back for a while
            }
            val first = clips[LAYERS[0]]
            if (first != null && lay.any { it > 0.001f }) {
                val len = first.frames; val st = first.rate / rate.toDouble(); val from = at
                for (j in lay.indices) { val g = lay[j]; if (g < 0.001f) continue; val c = clips[LAYERS[j]] ?: continue; val L = c.left; val R = c.right; var p = from; for (i in 0 until n) { val a = p.toInt().coerceIn(0, len - 1); val b = if (a + 1 < len) a + 1 else 0; val q = (p - a).toFloat(); l[i] += (L[a] + (L[b] - L[a]) * q) * g; r[i] += (R[a] + (R[b] - R[a]) * q) * g; p += st * f[i]; if (p >= len) p -= len; if (p < 0) p += len }; at = p }
            }
            clips["rewind"]?.let { c -> if (humG > 0.003f) { val len = c.frames; val st = c.rate / rate.toDouble() * humP; for (i in 0 until n) { val a = humAt.toInt().coerceIn(0, len - 1); val b = if (a + 1 < len) a + 1 else 0; val q = (humAt - a).toFloat(); val s = (c.left[a] + (c.left[b] - c.left[a]) * q) * humG * 0.55f; l[i] += s; r[i] += s; humAt += st; if (humAt >= len) humAt -= len } } }
            for (i in 0 until n) {
                cut += ((if (f[i] < 0f) 0.42f else clear) - cut) * 0.0010f; val g = cut * cut * 0.96f + 0.03f
                a1 += (l[i] - a1) * g; a2 += (a1 - a2) * g; b1 += (r[i] - b1) * g; b2 += (b1 - b2) * g
                seed = seed * 1103515245 + 12345; lw += ((seed shr 16).toShort() * 0.6f - lw) * 0.06f; lw2 += (lw - lw2) * 0.02f; val air = (lw - lw2) * windG * 0.30f
                var x = a2 + air; var y = b2 + air; val peak = max(abs(x), abs(y)) / 25000f; val want = if (peak > 1f) 1f / peak else 1f; squeeze += (want - squeeze) * (if (want < squeeze) 0.03f else 0.00008f); x *= squeeze; y *= squeeze
                if (master < 1f) master = min(1f, master + 1f / (rate * 0.4f)); val m = master * vol
                buf[i * 2] = (tanh(x * m / 28000f) * 31500f).toInt().toShort(); buf[i * 2 + 1] = (tanh(y * m / 28000f) * 31500f).toInt().toShort()
            }
            out.write(buf, n * 2)
        }
    }
    private fun smooth(x: Float): Float { val q = x.coerceIn(0f, 1f); return q * q * (3f - 2f * q) }

    companion object {
        val LAYERS = listOf("m0", "m1", "m2", "m3"); private val MIX = floatArrayOf(0.30f, 0.42f, 0.30f, 0.21f)
        val FX = listOf("rewind", "blow1", "blow2", "strike", "glass", "train", "land", "geyser", "core", "mega", "teeth", "fan", "void", "over", "smash", "full", "ahead", "graze0", "graze1", "graze2", "ting", "hold", "release", "dry", "low", "die", "tap", "go", "best", "wide")
        private val STEP = intArrayOf(7,8,9,10,11,12,13,14,16,17,19,21,23,25,28,31,34,37,41,45,50,55,60,66,73,80,88,97,107,118,130,143,157,173,190,209,230,253,279,307,337,371,408,449,494,544,598,658,724,796,876,963,1060,1166,1282,1411,1552,1707,1878,2066,2272,2499,2749,3024,3327,3660,4026,4428,4871,5358,5894,6484,7132,7845,8630,9493,10442,11487,12635,13899,15289,16818,18500,20350,22385,24623,27086,29794,32767)
        private val IDX = intArrayOf(-1, -1, -1, -1, 2, 4, 6, 8)
    }
}
