package com.uruj.unexplode.gfx

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import com.uruj.unexplode.sim.*
import java.util.Random
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Draws one frame: what the wet road mirrors, the street, the road, the sky, then fire, smoke and light, then glow and film. */
class Renderer : Disposable {
    private val full = FullScreen(); private val noise = Noise.fields(); private val white = Noise.white(); private val bloom = Bloom(full)
    private val sBlock = Gl.shader("block", "block"); private val sMirror = Gl.shader("block", "block", "MIRROR"); private val sThread = Gl.shader("thread", "thread"); private val sPuff = Gl.shader("puff", "puff"); private val sSky = Gl.shader("sky", "sky"); private val sRoad = Gl.shader("road", "road"); private val sShip = Gl.shader("ship", "ship"); private val sTrail = Gl.shader("trail", "trail"); private val sEmber = Gl.shader("ember", "ember"); private val sOrb = Gl.shader("orb", "orb"); private val sStar = Gl.shader("star", "star"); private val sCrown = Gl.shader("ring", "crown"); private val sWheel = Gl.shader("ring", "wheel"); private val sGate = Gl.shader("ring", "gate"); private val sRing = Gl.shader("ring", "ring"); private val sRays = Gl.shader("full", "rays"); private val sFinal = Gl.shader("full", "final")
    private val corner = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f); private val ribbon = floatArrayOf(-1f, 0f, 1f, 0f, -1f, 1f, 1f, 1f)
    private fun inst(m: Mesh, most: Int) = m.enableInstancedRendering(true, most, Gl.attr(4, "i_home"), Gl.attr(4, "i_size"), Gl.attr(4, "i_vel"), Gl.attr(4, "i_more"))

    /** One explosion on the graphics chip. It is written once, when it comes into sight. */
    private inner class Slot(val most: Int, val mostPuffs: Int, threads: Boolean) {
        val blocks = cube().apply { inst(this, most) }; val lines = if (threads) Mesh(true, 4, 0, Gl.attr(2, "a_corner")).apply { setVertices(ribbon); inst(this, most) } else null
        val puffs = if (mostPuffs > 0) Mesh(true, 4, 0, Gl.attr(2, "a_corner")).apply { setVertices(corner); enableInstancedRendering(true, mostPuffs, Gl.attr(4, "i_from"), Gl.attr(4, "i_go"), Gl.attr(4, "i_kind")) } else null
        var of: Any? = null; var n = 0; var m = 0; val box = FloatArray(4); var z = 0f
        fun load(key: Any, p: Pieces) { of = key; n = min(p.n, most); m = min(p.m, mostPuffs); p.box.copyInto(box); if (n > 0) { blocks.setInstanceData(p.v, 0, n * Pieces.N); lines?.setInstanceData(p.v, 0, n * Pieces.N) }; if (m > 0) puffs?.setInstanceData(p.p, 0, m * Pieces.M) }
        fun drop() { blocks.dispose(); lines?.dispose(); puffs?.dispose() }
    }
    private val work = Pieces(900, 80); private val haz = Array(12) { Slot(420, 60, true) }; private val scn = Array(18) { Slot(90, 14, true) }; private val own = Slot(60, 16, true); private val hou = Array(8) { Slot(330, 0, false) }
    private val near = haz.toMutableList(); private val rows = hou.toMutableList()
    private val road = strip(); private val dart = dart(); private val star = dome(); private val quad = Mesh(true, 4, 0, Gl.attr(2, "a_corner")).apply { setVertices(corner) }
    private val embers = Mesh(true, 4, 0, Gl.attr(2, "a_corner")).apply { setVertices(corner); enableInstancedRendering(true, EMBERS, Gl.attr(4, "i_seed")); val r = Random(3); setInstanceData(FloatArray(EMBERS * 4) { r.nextFloat() }) }
    private val trailV = FloatArray(Fx.TRAIL * 2 * 8); private val trail = Mesh(false, Fx.TRAIL * 2, 0, Gl.attr(3, "a_pos"), Gl.attr(4, "a_col"), Gl.attr(1, "a_x"))
    private val cam = PerspectiveCamera(); private val inv = Matrix4(); private val model = Matrix4(); private val right = Vector3(); private val up = Vector3(); private val v = Vector3(); private val tmp = Vector3()
    private var scene: FrameBuffer? = null; private var mirror: FrameBuffer? = null; private var rays: FrameBuffer? = null
    var outW = 0; private set; var outH = 0; private set; var scale = 1f; private set; var drawn = 0; private set
    var mark: ((String) -> Unit)? = null
    /** Set by tests, which have a clock of their own. */
    var step = 0f
    private var bendX = 0f; private var bendY = 0f; private val blasts = FloatArray(16); private val rings = FloatArray(16)

    private fun cube(): Mesh {
        val f = ArrayList<Float>(); val ix = ArrayList<Short>(); var n = 0
        for (a in 0..2) for (s in intArrayOf(-1, 1)) { val b = (a + 1) % 3; val c = (a + 2) % 3; for (k in 0..3) { val p = FloatArray(3); p[a] = s.toFloat(); p[b] = if (k == 0 || k == 3) -1f else 1f; p[c] = if (k < 2) -1f else 1f; f += p.toList(); val q = FloatArray(3); q[a] = s.toFloat(); f += q.toList() }; for (i in intArrayOf(0, 1, 2, 2, 3, 0)) ix += (n + i).toShort(); n += 4 }
        return Mesh(true, 24, 36, Gl.attr(3, "a_pos"), Gl.attr(3, "a_nor")).apply { setVertices(f.toFloatArray()); setIndices(ix.toShortArray()) }
    }
    private fun strip(): Mesh {
        val zs = ArrayList<Float>(); var z = -24f; while (z < 300f) { zs += z; z += if (z < 40f) 4f else 10f }; val f = ArrayList<Float>(); for (q in zs) for (x in floatArrayOf(-15f, 15f)) { f += x; f += q }
        return Mesh(true, f.size / 2, 0, Gl.attr(2, "a_cell")).apply { setVertices(f.toFloatArray()) }
    }
    /** A dome and a barrel behind it, as a net of cells: along the shape, and round it. */
    private fun dome(): Mesh {
        val n = 72; val along = floatArrayOf(0f, 0.05f, 0.11f, 0.17f, 0.23f, 0.29f, 0.35f, 0.41f, 0.46f, 0.51f, 0.55f, 0.58f, 0.6f, 0.6001f, 0.7f, 0.8f, 0.9f, 1f); val f = ArrayList<Float>(); val ix = ArrayList<Short>(); for (s in along) for (i in 0..n) { f += s; f += i / n.toFloat() }
        for (j in 0 until along.size - 1) for (i in 0 until n) { val a = j * (n + 1) + i; val b = a + n + 1; for (q in intArrayOf(a, a + 1, b, b, a + 1, b + 1)) ix += q.toShort() }
        return Mesh(true, f.size / 2, ix.size, Gl.attr(2, "a_cell")).apply { setVertices(f.toFloatArray()); setIndices(ix.toShortArray()) }
    }
    /** You: a white dart, folded from a few flat faces. */
    private fun dart(): Mesh {
        val f = ArrayList<Float>(); val a = Vector3(); val b = Vector3()
        fun tri(p: FloatArray, q: FloatArray, r: FloatArray, m: Float) { a.set(q[0] - p[0], q[1] - p[1], q[2] - p[2]); b.set(r[0] - p[0], r[1] - p[1], r[2] - p[2]); a.crs(b).nor(); for (t in arrayOf(p, q, r)) { f += t.toList(); f += a.x; f += a.y; f += a.z; f += m } }
        for (s in floatArrayOf(-1f, 1f)) {
            fun p(x: Float, y: Float, z: Float) = floatArrayOf(x * s, y, z)
            fun t(x: FloatArray, y: FloatArray, z: FloatArray, m: Float) = if (s > 0) tri(x, y, z, m) else tri(x, z, y, m)
            val nose = p(0f, -0.02f, -2.6f); val crest = p(0f, 0.44f, 0.1f); val tail = p(0f, 0.34f, 1.35f); val shoulder = p(0.42f, 0.14f, -0.5f); val hip = p(0.50f, 0.12f, 1.25f); val tip = p(2.15f, -0.10f, 1.55f); val lead = p(0.95f, 0.05f, 0.2f); val belly = p(0f, -0.30f, 0.6f); val notch = p(1.0f, 0.02f, 1.05f)
            t(nose, shoulder, crest, 0f); t(crest, shoulder, hip, 0f); t(crest, hip, tail, 0f); t(shoulder, lead, hip, 0f); t(lead, tip, notch, 0f); t(lead, notch, hip, 0f)
            t(nose, belly, shoulder, 1f); t(shoulder, belly, lead, 1f); t(lead, belly, tip, 1f); t(tip, belly, notch, 1f); t(notch, belly, hip, 1f)
            val fin = p(0.92f, 0.92f, 1.75f); t(p(0.44f, 0.16f, 0.45f), fin, hip, 0f); t(p(0.44f, 0.16f, 0.45f), hip, fin, 0f)
            t(p(0f, 0.28f, -0.95f), p(0.19f, 0.30f, -0.45f), p(0f, 0.445f, -0.05f), 1f)
            // engine, and light along the edge of the wing
            t(tail, hip, p(0f, 0.0f, 1.32f), 2f); t(p(1.02f, 0.075f, 0.24f), p(2.15f, -0.08f, 1.52f), p(1.95f, -0.055f, 1.45f), 2f)
        }
        return Mesh(true, f.size / 7, 0, Gl.attr(3, "a_pos"), Gl.attr(3, "a_nor"), Gl.attr(1, "a_mat")).apply { setVertices(f.toFloatArray()) }
    }

    fun resize(w: Int, h: Int, s: Float = scale) {
        outW = w; outH = h; scale = s; scene?.dispose(); mirror?.dispose(); rays?.dispose(); val sw = (w * s).toInt(); val sh = (h * s).toInt()
        scene = Gl.target(sw, sh, true); mirror = Gl.target((sw * 0.36f).toInt(), (sh * 0.36f).toInt(), true); rays = Gl.target(sw / 8, sh / 8); bloom.resize(sw, sh, if (min(sw, sh) > 500) 6 else 5)
    }
    private fun set3(p: ShaderProgram, n: String, c: FloatArray) = p.setUniformf(n, c[0], c[1], c[2])
    fun spot(x: Float, y: Float, ahead: Float, out: Vector3): Vector3 { v.set(x, y, -ahead).prj(cam.combined); return out.set(v.x * 0.5f + 0.5f, v.y * 0.5f + 0.5f, v.z) }

    private fun light(p: ShaderProgram, fx: Fx) { set3(p, "u_top", fx.top); set3(p, "u_low", fx.lowC); set3(p, "u_sun", fx.sun); set3(p, "u_amb", fx.amb); set3(p, "u_neon", fx.neon); p.setUniformf("u_tint", 0f); p.setUniformf("u_back", fx.back); p.setUniformf("u_time", fx.time % 512f); p.setUniform4fv("u_blast[0]", blasts, 0, 16); p.setUniformf("u_eye", cam.position) }
    private fun motion(p: ShaderProgram, h: Hazard?, t: Float, rel: Float, kind: Float) { p.setUniformf("u_t", t); p.setUniformf("u_rel", rel); p.setUniformf("u_kind", kind); if (h != null) { p.setUniformf("u_side", h.side.toFloat()); p.setUniformf("u_at", h.at); if (h.kind == Kind.VOID) p.setUniformf("u_p", 0f, 21f, 0f, 0f) else p.setUniformf("u_p", h.a, h.b, h.c, h.len); p.setUniformf("u_thick", h.thick) }; p.setUniformf("u_smash", if (h != null && h.smash >= 0f) h.smash + 0.001f else 0f) }
    /** Which way of moving a kind has on the chip. */
    private fun way(k: Kind) = when (k) { Kind.AVENUE -> 0f; Kind.VOID -> 5f; else -> k.ordinal.toFloat() }
    private fun tint(k: Kind) = if (k.defiant) 1f else 0f
    private val edge = FloatArray(3)
    /**
     * The edge of a danger says what happens if you let go now. Red: it hits you. Gold: you pass so close that it pays. Pale: you pass it, and it pays nothing.
     * What doesn't obey you is violet until one of the two is true.
     */
    private fun edge(h: Hazard, s: Sim, fx: Fx) {
        val g = if (s.over > 0f) 0.5f else if (!h.live || h.done) 99f else s.foresee(h, if (s.back) 0f else 9f, if (s.back) 0.02f else 9f); val beat = 0.75f + 0.25f * sin(fx.time * 16f)
        if (h.kind.prize) { if (g < 0f) { edge[0] = 1.7f; edge[1] = 1.15f; edge[2] = 0.12f } else { edge[0] = 0.25f; edge[1] = 1.15f; edge[2] = 1.6f } }
        else if (g < 0.15f) { edge[0] = 1.5f * beat; edge[1] = 0.03f; edge[2] = 0.02f } else if (g < Tuning.near(1, s.level) && (h.last || s.over > 0f || s.earned(h, g))) { edge[0] = 1.5f; edge[1] = 1.02f; edge[2] = 0.10f } else if (h.kind.defiant) { edge[0] = 0.62f; edge[1] = 0.03f; edge[2] = 1.25f } else { edge[0] = 0.46f; edge[1] = 0.42f; edge[2] = 0.44f }
    }

    private var seenFor: Any? = null
    /** Puts what comes into sight onto the chip, and forgets what is behind. */
    private fun gather(s: Sim, fx: Fx) {
        if (seenFor !== s) { seenFor = s; (haz + scn + hou).forEach { it.of = null }; own.of = null }
        if (fx.wreckT >= 0f && own.of == null) { Models.wreck(work, fx.shipX, fx.shipY); own.load(fx, work) } else if (fx.wreckT < 0f) own.of = null
        for (h in s.hazards) { val d = h.z - s.z; if (d < -60f || d > 250f) continue; if (haz.any { it.of === h }) continue; val o = haz.firstOrNull { it.of == null || (it.of as Hazard).z < s.z - 60f || !s.hazards.contains(it.of) } ?: continue; Models.build(h, work); o.load(h, work); o.z = h.z; if (step == 0f) break }
        for (q in fx.scenes) { if (!q.live || scn.any { it.of === q }) continue; val o = scn.firstOrNull { it.of == null || (it.of as Fx.Scene).z < s.z - 30f || !fx.scenes.contains(it.of) } ?: continue; Models.scene(work, q.seed, q.side.toFloat(), q.y); o.load(q, work); o.z = q.z }
        val i0 = floor((s.z - 30f) / CHUNK).toInt()
        for (i in i0..i0 + 5) { if (hou.any { it.of == i }) continue; val o = hou.firstOrNull { it.of == null || (it.of as Int) !in i0..i0 + 5 } ?: continue; val z = i * CHUNK; Models.houses(work, Random(s.seed * 31 + i), CHUNK, s.hazards.filter { it.kind.falls && it.z > z - 9f && it.z < z + CHUNK + 9f }.map { floatArrayOf(it.side.toFloat(), it.z - it.half - z, it.z + it.half - z) }); o.load(i, work); o.z = z; if (step == 0f) break }
    }

    private fun street(s: Sim, fx: Fx, flip: Float) {
        val p = if (flip < 0f) sMirror else sBlock; p.bind(); p.setUniformMatrix("u_vp", cam.combined); p.setUniformf("u_flip", flip); p.setUniformf("u_bend", bendX, bendY); light(p, fx); noise.bind(0); p.setUniformi("u_noise", 0); drawn = 0; p.setUniformf("u_live", 0f); p.setUniformf("u_tint", 0f)
        for (o in near) { val h = o.of as Hazard? ?: continue; val d = h.z - s.z; if (d < -26f || d > 250f || o.n == 0) continue; motion(p, h, h.t, d, way(h.kind)); edge(h, s, fx); set3(p, "u_edge", edge); p.setUniformf("u_tint", tint(h.kind)); p.setUniform4fv("u_box", o.box, 0, 4); p.setUniformf("u_live", if (h.live && (!h.done || h.smash >= 0f)) 1f else if (!h.live && d < h.trig + 60f) 0.25f + 0.25f * sin(fx.time * 14f) else 0f); o.blocks.render(p, GL20.GL_TRIANGLES); drawn += o.n }
        p.setUniformf("u_live", 0f); p.setUniformf("u_tint", 0f)
        for (o in rows) { if (o.of == null) continue; val d = o.z - s.z; if (d < -CHUNK - 20f) continue; motion(p, null, 0f, d, 99f); p.setUniform4fv("u_box", o.box, 0, 4); o.blocks.render(p, GL20.GL_TRIANGLES); drawn += o.n }
        if (own.of != null) { motion(p, null, fx.wreckT, fx.wreckZ - s.z, 98f); p.setUniform4fv("u_box", own.box, 0, 4); own.blocks.render(p, GL20.GL_TRIANGLES) }
        for (o in scn) { val q = o.of as Fx.Scene? ?: continue; if (q.z < s.z - 16f) continue; motion(p, null, q.t, q.z - s.z, 99f); p.setUniform4fv("u_box", o.box, 0, 4); o.blocks.render(p, GL20.GL_TRIANGLES); drawn += o.n }
    }

    fun draw(s: Sim, fx: Fx, dim: Float = 1f) {
        val scene = scene!!; val gl = Gdx.gl; val t = fx.time; gather(s, fx)
        fx.camera(s, if (step > 0f) step else Gdx.graphics.deltaTime.coerceAtMost(0.05f))
        cam.fieldOfView = fx.fov; cam.viewportWidth = outW.toFloat(); cam.viewportHeight = outH.toFloat(); cam.near = 0.8f; cam.far = 420f; cam.position.set(fx.ex, fx.ey, -fx.ez); cam.up.set(0f, 1f, 0f); cam.direction.set(fx.tx - fx.ex, fx.ty - fx.ey, -(30f - fx.ez)).nor(); if (fx.roll != 0f) cam.up.rotate(cam.direction, fx.roll); cam.update()
        inv.set(cam.combined).inv(); right.set(cam.direction).crs(cam.up).nor(); up.set(right).crs(cam.direction).nor(); bendX = 0.00010f * sin(s.z * 0.0031f); bendY = 0.00006f * sin(s.z * 0.0047f + 2f)
        // the lights of the four nearest blasts, and their rings on the road
        blasts.fill(0f); rings.fill(0f); var n = 0; var r = 0
        // near things first: then the chip need not paint what stands behind them
        near.sortBy { if (it.of == null) 9e9f else abs(it.z - s.z) }; rows.sortBy { if (it.of == null) 9e9f else abs(it.z + CHUNK / 2 - s.z) }
        for (h in s.hazards) { if (!h.live || h.kind == Kind.TEETH || h.kind.prize || h.smash > 0f) continue; val d = h.z - s.z; if (d < -20f) continue; val k = if (h.kind == Kind.CORE) 3.0f + 2f * min(1f, h.t) else 5.5f * exp(-h.t * 1.7f) * min(1f, h.t * 20f) + 0.25f; if (n < 4) { blasts[n * 4] = if (h.kind.falls || h.kind == Kind.TRAIN && h.t < 0.6f) h.side * 11f else 0f; blasts[n * 4 + 1] = if (h.kind == Kind.CORE) 34f else if (h.kind == Kind.SLAB) max(4f, h.cy(h.t)) else if (h.kind.falls) 5f else if (h.kind == Kind.FAN) Tuning.HUB else Tuning.H; blasts[n * 4 + 2] = -d; blasts[n * 4 + 3] = k; n++ }
            if (r < 4 && h.t > 0f && h.t < 1.6f && h.kind != Kind.CORE && !h.kind.defiant && !h.kind.prize) { rings[r * 4] = d; rings[r * 4 + 1] = h.t * 34f; rings[r * 4 + 2] = 0.9f * (1f - h.t / 1.6f); r++ } }
        if (fx.coreT >= 0f && n < 4) { blasts[n * 4 + 1] = 20f; blasts[n * 4 + 2] = s.z - fx.coreZ + 0f; blasts[n * 4 + 3] = 22f * exp(-fx.coreT * 1.6f) }

        gl.glEnable(GL20.GL_DEPTH_TEST); gl.glDepthFunc(GL20.GL_LEQUAL); gl.glDepthMask(true); gl.glDisable(GL20.GL_CULL_FACE); Gl.opaque()
        mirror!!.begin(); gl.glClearColor(fx.lowC[0], fx.lowC[1], fx.lowC[2], 1f); gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT); street(s, fx, -1f); stars(s, fx, -1f); heaven(fx, s, true); mirror!!.end(); mark?.invoke("mirror")
        scene.begin(); gl.glClearColor(0f, 0f, 0f, 1f); gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        if (fx.ship > 0f) craft(s, fx); street(s, fx, 1f); stars(s, fx, 1f); mark?.invoke("street")
        val p = sRoad; p.bind(); mirror!!.colorBufferTexture.bind(1); noise.bind(0); p.setUniformi("u_mirror", 1); p.setUniformi("u_noise", 0); p.setUniformMatrix("u_vp", cam.combined); p.setUniformf("u_bend", bendX, bendY); p.setUniformf("u_z", s.z % 9216f); light(p, fx); p.setUniform4fv("u_ring[0]", rings, 0, 16); road.render(p, GL20.GL_TRIANGLE_STRIP); mark?.invoke("road")
        heaven(fx, s, false); mark?.invoke("sky")

        gl.glDepthMask(false); Gl.premultiplied(); noise.bind(0)
        orb(s, fx); smoke(s, fx); mark?.invoke("smoke")
        Gl.additive(); threads(s, fx); val e = sEmber; e.bind(); e.setUniformMatrix("u_vp", cam.combined); e.setUniformf("u_right", right); e.setUniformf("u_up", up); e.setUniformf("u_world", s.world); e.setUniformf("u_z", s.z % 120f); e.setUniformf("u_streak", 0.12f + 0.5f * min(1f, s.ride) + 0.2f * fx.back); light(e, fx); embers.render(e, GL20.GL_TRIANGLE_STRIP, 0, 4); shards(s, fx); if (fx.ship > 0f) { tails(s, fx); if (fx.over > 0.02f) aura(s, fx); rings(fx); spark(s, fx) }; mark?.invoke("light")
        gl.glDisable(GL20.GL_DEPTH_TEST); gl.glDepthMask(true); scene.end()
        bloom.run(scene.colorBufferTexture); mark?.invoke("glow")
        spot(0f, cam.position.y + 0.105f * 300f, 300f, tmp); val sx = tmp.x; val sy = tmp.y
        val ra = rays!!; ra.begin(); Gl.fresh(); sRays.bind(); bloom.level(2).bind(0); sRays.setUniformi("u_tex", 0); sRays.setUniformf("u_sunAt", sx, sy); full.draw(sRays); ra.end(); mark?.invoke("rays")
        gl.glViewport(0, 0, Gdx.graphics.backBufferWidth, Gdx.graphics.backBufferHeight); Gl.fresh()
        val q = sFinal; q.bind(); ra.colorBufferTexture.bind(3); white.bind(2); bloom.result.bind(1); scene.colorBufferTexture.bind(0); q.setUniformi("u_tex", 0); q.setUniformi("u_bloom", 1); q.setUniformi("u_white", 2); q.setUniformi("u_rays", 3)
        q.setUniformf("u_bloomAmt", 0.030f); q.setUniformf("u_time", t % 64f); q.setUniformf("u_fringe", fx.fringe); q.setUniformf("u_flash", fx.flash); set3(q, "u_flashColor", fx.flashColor); q.setUniformf("u_back", fx.back); q.setUniformf("u_sweep", fx.sweep); q.setUniformf("u_low", fx.low); q.setUniformf("u_grey", fx.grey); q.setUniformf("u_aspect", outW.toFloat() / outH); q.setUniformf("u_dim", dim); q.setUniformf("u_over", max(fx.over, 0.8f * fx.rush))
        spot(fx.shipX, fx.shipY, 0f, tmp); q.setUniformf("u_mid", tmp.x, tmp.y)
        for (i in 0..2) { val w = fx.shocks[i]; if (w.k > 0f) { spot(w.x, w.y, max(0f, w.z - s.z), tmp); q.setUniformf(SHOCK[i], tmp.x, tmp.y, w.r, if (tmp.z < 1f) w.k else 0f) } else q.setUniformf(SHOCK[i], 0f, 0f, 9f, 0f) }
        full.draw(q); gl.glActiveTexture(GL20.GL_TEXTURE0); mark?.invoke("film")
    }

    private fun heaven(fx: Fx, s: Sim, mirrored: Boolean) { val p = sSky; Gdx.gl.glDepthMask(false); p.bind(); noise.bind(0); p.setUniformi("u_noise", 0); if (mirrored) { model.set(inv); model.mulLeft(FLIP); p.setUniformMatrix("u_inv", model) } else p.setUniformMatrix("u_inv", inv); light(p, fx); p.setUniformf("u_world", s.world); full.draw(p); Gdx.gl.glDepthMask(true) }

    private fun orb(s: Sim, fx: Fx) {
        wheels(s, fx); val p = sOrb; fun one(y: Float, ahead: Float, r: Float, age: Float, power: Float, tint: Float, rim: Float) { p.bind(); p.setUniformi("u_noise", 0); p.setUniformMatrix("u_vp", cam.combined); p.setUniformf("u_right", 1f, 0f, 0f); p.setUniformf("u_up", 0f, 1f, 0f); light(p, fx); p.setUniformf("u_tint", tint); p.setUniformf("u_hollow", 0f); p.setUniformf("u_rim", edge[0] * rim, edge[1] * rim, edge[2] * rim, 1f - 0.9f / r); p.setUniformf("u_at", 0f + bendX * max(0f, ahead).let { it * it }, y + bendY * max(0f, ahead).let { it * it }, -ahead, r); p.setUniformf("u_age", age); p.setUniformf("u_power", power); quad.render(p, GL20.GL_TRIANGLE_STRIP) }
        for (h in s.hazards) if (h.kind == Kind.CORE || h.kind == Kind.VOID) { val d = h.z - s.z; if (d > 250f || d < -h.half || h.done && s.armed == null) continue; val r = h.ball(h.t); edge(h, s, fx); val live = if (h.live) 1f else 0.25f; val ahead = d - h.half; val bx = bendX * max(0f, ahead) * max(0f, ahead); val by = bendY * max(0f, ahead) * max(0f, ahead)
            Gl.additive(); noise.bind(0)
            val c = sCrown; val wide = 2.1f; c.bind(); c.setUniformi("u_noise", 0); c.setUniformMatrix("u_vp", cam.combined); c.setUniformf("u_right", 1f, 0f, 0f); c.setUniformf("u_up", 0f, 1f, 0f); light(c, fx); c.setUniformf("u_tint", tint(h.kind)); c.setUniformf("u_at", bx, Tuning.CORE_Y + by, -ahead, r * wide); c.setUniformf("u_wide", wide); c.setUniformf("u_age", s.world); c.setUniformf("u_rim", edge[0] * live, edge[1] * live, edge[2] * live); c.setUniformf("u_power", ((ahead - fx.ez - 4f) / 14f).coerceIn(0f, 1f)); quad.render(c, GL20.GL_TRIANGLE_STRIP)
            // the curtain in the gate goes up and comes down smoothly
            val g = s.foresee(h, if (s.back) 0f else 9f, if (s.back) 0.02f else 9f); val to = if (h.live && g < 0.15f) 1f else 0f; shut += (to - shut) * (if (step > 0f) 0.18f else 1f - exp(-Gdx.graphics.deltaTime * 11f)); val q = sGate; val hx = 7.0f; val hy = (Tuning.H + Tuning.R + 0.35f) / 2; val seen = ((ahead + 1f) / 9f).coerceIn(0f, 1f) * (if (h.live) 1f else 0.4f)
            if (seen > 0.01f) { q.bind(); q.setUniformMatrix("u_vp", cam.combined); q.setUniformf("u_right", hx, 0f, 0f); q.setUniformf("u_up", 0f, hy, 0f); q.setUniformf("u_at", bx, hy + by, -ahead, 1f); q.setUniformf("u_size", hx, hy); q.setUniformf("u_color", edge[0], edge[1], edge[2]); q.setUniformf("u_shut", shut); q.setUniformf("u_time", s.world); q.setUniformf("u_power", seen); quad.render(q, GL20.GL_TRIANGLE_STRIP) }
            Gl.premultiplied() }
    }
    private var shut = 0f
    private fun wheels(s: Sim, fx: Fx) {
        var on = false
        for (h in s.hazards) if (h.kind == Kind.FAN && h.smash <= 0f) { val d = h.z - s.z; if (d > 210f || d < fx.ez * 0f - 4f) continue; if (!on) { on = true; Gl.premultiplied(); noise.bind(0); sWheel.bind(); sWheel.setUniformi("u_noise", 0); sWheel.setUniformMatrix("u_vp", cam.combined); light(sWheel, fx); sWheel.setUniformf("u_right", 15f, 0f, 0f); sWheel.setUniformf("u_up", 0f, 15f, 0f); sWheel.setUniformf("u_age", s.world) }
            edge(h, s, fx); val a = max(0f, d); val live = if (h.live) 1f else 0.35f; sWheel.setUniformf("u_at", bendX * a * a, Tuning.HUB + bendY * a * a, -d + 1.35f, 1f); sWheel.setUniformf("u_turn", h.turn(h.t)); sWheel.setUniformf("u_way", (if (h.b > 0f) 1f else -1f) * (if (s.back) -1f else 1f)); sWheel.setUniformf("u_color", edge[0], edge[1], edge[2]); sWheel.setUniformf("u_power", live * ((d + 4f) / 10f).coerceIn(0f, 1f) * ((210f - d) / 40f).coerceIn(0f, 1f)); quad.render(sWheel, GL20.GL_TRIANGLE_STRIP) }
    }
    /** The core and the void themselves, once in the street and once in the wet road. */
    private fun stars(s: Sim, fx: Fx, flip: Float) {
        for (h in s.hazards) if (h.kind == Kind.CORE || h.kind == Kind.VOID) { val d = h.z - s.z; if (d > 250f || d < -h.half - 6f || h.done && s.armed == null) continue; edge(h, s, fx); val p = sStar; p.bind(); noise.bind(0); p.setUniformi("u_noise", 0); p.setUniformMatrix("u_vp", cam.combined); light(p, fx); p.setUniformf("u_tint", tint(h.kind)); p.setUniformf("u_flip", flip); p.setUniformf("u_bend", bendX, bendY); p.setUniformf("u_rel", d); p.setUniformf("u_r", h.ball(h.t)); p.setUniformf("u_half", h.half); p.setUniformf("u_age", s.world); p.setUniformf("u_rim", edge[0], edge[1], edge[2]); p.setUniformf("u_live", if (h.live) 1f else 0.2f)
            Gdx.gl.glEnable(GL20.GL_CULL_FACE); Gdx.gl.glCullFace(if (flip < 0f) GL20.GL_BACK else GL20.GL_FRONT); star.render(p, GL20.GL_TRIANGLES); Gdx.gl.glDisable(GL20.GL_CULL_FACE) }
    }
    private fun smoke(s: Sim, fx: Fx) {
        val p = sPuff; p.bind(); p.setUniformi("u_noise", 0); p.setUniformMatrix("u_vp", cam.combined); p.setUniformf("u_right", right); p.setUniformf("u_up", up); p.setUniformf("u_bend", bendX, bendY); light(p, fx)
        val all = ArrayList<Pair<Float, () -> Unit>>()
        for (o in haz) { val h = o.of as Hazard? ?: continue; val d = h.z - s.z; if (!h.live || d < -14f || o.m == 0) continue; all += d to { p.setUniformf("u_tint", tint(h.kind)); p.setUniformf("u_t", h.t); p.setUniformf("u_rel", d); o.puffs!!.render(p, GL20.GL_TRIANGLE_STRIP, 0, 4) } }
        for (o in scn) { val q = o.of as Fx.Scene? ?: continue; val d = q.z - s.z; if (d < -14f) continue; all += d to { p.setUniformf("u_tint", 0f); p.setUniformf("u_t", q.t); p.setUniformf("u_rel", d); o.puffs!!.render(p, GL20.GL_TRIANGLE_STRIP, 0, 4) } }
        if (own.of != null) all += fx.wreckZ - s.z to { p.setUniformf("u_t", fx.wreckT); p.setUniformf("u_rel", fx.wreckZ - s.z); own.puffs!!.render(p, GL20.GL_TRIANGLE_STRIP, 0, 4) }
        all.sortByDescending { it.first }; for (a in all) a.second()
    }
    private fun threads(s: Sim, fx: Fx) {
        val p = sThread; p.bind(); p.setUniformMatrix("u_vp", cam.combined); p.setUniformf("u_flip", 1f); p.setUniformf("u_bend", bendX, bendY); light(p, fx); p.setUniformf("u_long", 0.09f + 0.30f * fx.back); p.setUniformf("u_wide", 0.10f + 0.03f * fx.back); p.setUniformf("u_amount", 0.40f + 0.55f * fx.back)
        for (o in haz) { val h = o.of as Hazard? ?: continue; val d = h.z - s.z; if (!h.live || d < -12f || h.t <= 0f || h.smash > 0f) continue; motion(p, h, h.t, d, way(h.kind)); p.setUniformf("u_tint", tint(h.kind)); o.lines!!.render(p, GL20.GL_TRIANGLE_STRIP, 0, 4) }
        p.setUniformf("u_tint", 0f)
        for (o in scn) { val q = o.of as Fx.Scene? ?: continue; if (q.z < s.z - 12f || q.t <= 0f) continue; motion(p, null, q.t, q.z - s.z, 99f); o.lines!!.render(p, GL20.GL_TRIANGLE_STRIP, 0, 4) }
    }
    private fun flat(x: Float, y: Float, z: Float, size: Float, r: Float, g: Float, b: Float, wide: Float, star: Boolean = false, spin: Float = 0f, soft: Float = 0f) { val p = sRing; p.bind(); p.setUniformMatrix("u_vp", cam.combined); p.setUniformf("u_right", right); p.setUniformf("u_up", up); p.setUniformf("u_at", x, y, z, size); p.setUniformf("u_color", r, g, b); p.setUniformf("u_wide", wide); p.setUniformf("u_star", if (star) 1f else 0f); p.setUniformf("u_spin", spin); p.setUniformf("u_soft", soft); quad.render(p, GL20.GL_TRIANGLE_STRIP) }
    /** While you hold: a ring that closes in on you. When it has closed, letting go is safe, and right then it is worth the most. */
    private fun rings(fx: Fx) {
        val k = fx.ringOn; if (k > 0.02f) { val gold = fx.ring < 0.012f; val size = 2.7f + 8.5f * min(1.2f, fx.ring); val hot = if (gold) 1f + 2.2f * exp(-fx.ringGold * 14f) else 1f
            if (!gold) flat(fx.shipX, fx.shipY + 0.2f, 0f, 2.7f, 0.5f * k, 0.5f * k, 0.55f * k, 0.022f)
            if (gold) flat(fx.shipX, fx.shipY + 0.2f, 0f, size, 1.7f * k * hot, 1.15f * k * hot, 0.15f * k * hot, 0.045f, soft = 0.5f) else if (fx.ringPrize) flat(fx.shipX, fx.shipY + 0.2f, 0f, size, 0.3f * k, 1.2f * k, 1.7f * k, 0.03f, spin = fx.time) else flat(fx.shipX, fx.shipY + 0.2f, 0f, size, 1.7f * k, 0.12f * k, 0.05f * k, 0.03f, spin = fx.time) }
        if (fx.burst >= 0f) { val q = fx.burst / 0.6f; val a = (1f - q) * (1f - q); flat(fx.shipX, fx.shipY + 0.2f, 0f, 2.7f + 22f * (1f - (1f - q) * (1f - q)), 2.6f * a, 1.7f * a, 0.4f * a, 0.05f, soft = 0.4f); flat(fx.shipX, fx.shipY + 0.2f, 0f, 9f * (1f - q) + 2f, 1.6f * a, 1.1f * a, 0.4f * a, 0f, true, 0.4f) }
        if (fx.won > 0.03f) flat(fx.shipX, fx.shipY + 0.2f, 0f, 3f + 9f * (1f - fx.won), 0.5f * fx.won, 1.7f * fx.won, 2.3f * fx.won, 0.06f, soft = 0.6f)
    }
    private fun strip(k: Int) { trail.setVertices(trailV, 0, k); trail.render(sTrail, GL20.GL_TRIANGLE_STRIP, 0, k / 8) }
    private fun point(k: Int, x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, a: Float, e: Float) { trailV[k] = x; trailV[k + 1] = y; trailV[k + 2] = z; trailV[k + 3] = r; trailV[k + 4] = g; trailV[k + 5] = b; trailV[k + 6] = a; trailV[k + 7] = e }
    /** Each shard shines like a star and draws the line it came along: that line goes right through your way. */
    private fun shards(s: Sim, fx: Fx) {
        for (h in s.hazards) { if (!h.kind.prize || !h.live || h.done || h.t <= 0.02f) continue; val d = h.z - s.z; if (d < -3f || d > 200f) continue; edge(h, s, fx); val x = h.cx(h.t) + bendX * d * d; val y = h.cy(h.t) + bendY * d * d; val big = 5.4f + 0.05f * d + 0.7f * sin(fx.time * 11f)
            sTrail.bind(); sTrail.setUniformMatrix("u_vp", cam.combined); var k = 0; for (i in 0..12) { val q = i / 12f; val t = h.t * (1f - q); val f = (1f - q) * 0.8f; for (e in intArrayOf(-1, 1)) { point(k, h.cx(t) + bendX * d * d, h.cy(t) + bendY * d * d + e * 0.22f * (1f - 0.7f * q), -d, edge[0], edge[1], edge[2], f * f, e.toFloat()); k += 8 } }; strip(k)
            flat(x, y, -d, big, edge[0], edge[1], edge[2], 0f, true, fx.time * 0.7f); flat(x, y, -d, big * 0.55f, edge[0] * 0.8f, edge[1] * 0.8f, edge[2] * 0.8f, 0f, true, 0.785f - fx.time * 1.1f); flat(x, y, -d, 1.9f + 0.012f * d, edge[0] * 0.5f, edge[1] * 0.5f, edge[2] * 0.5f, 0.10f, soft = 0.6f) }
    }
    private val at = FloatArray(2)
    /** The spark that jumps from you to the very thing you got away from. */
    private fun spark(s: Sim, fx: Fx) {
        val h = fx.sparkOf ?: return; if (fx.spark < 0.04f || h.smash >= 0f) return; h.spot(h.t, at); val dz = (h.z - s.z).coerceIn(-h.half, h.half) * 0.8f; if (h.z + h.half + 14f < s.z) return; val i0 = fx.sparkTier == 0; val r = if (i0) 0.7f else 1.9f; val g = if (i0) 1.8f else 1.25f; val b = if (i0) 2.2f else 0.35f
        sTrail.bind(); sTrail.setUniformMatrix("u_vp", cam.combined); val x0 = fx.shipX; val y0 = fx.shipY + 0.1f; val dx = at[0] - x0; val dy = at[1] - y0; val l = kotlin.math.hypot(dx, dy) + 0.01f; val nx = -dy / l; val ny = dx / l; val beat = floor(fx.time * 30f)
        for (c in 0..1) { var k = 0; for (i in 0..12) { val q = i / 12f; val j = if (i == 0 || i == 12) 0f else (kotlin.math.abs(sin((beat * 7.13f + i * 3.7f + c * 11.9f) * 12.9898f) * 43758.547f) % 1f - 0.5f) * (0.5f + 0.16f * l); val w = (if (c == 0) 0.17f else 0.07f) * (0.7f + 0.6f * fx.spark); for (e in intArrayOf(-1, 1)) { point(k, x0 + dx * q + nx * (j + e * w), y0 + dy * q + ny * (j + e * w), -dz * q, r, g, b, fx.spark * (if (c == 0) 1.1f else 0.7f), e.toFloat()); k += 8 } }; strip(k) }
        flat(at[0], at[1], -dz, 1.6f + 0.8f * fx.spark, r * fx.spark, g * fx.spark, b * fx.spark, 0f, true, fx.time * 3f)
    }
    /** The light around you: a shell of it while the overdrive burns. */
    private fun aura(s: Sim, fx: Fx) {
        val p = sOrb; p.bind(); p.setUniformi("u_noise", 0); noise.bind(0); p.setUniformMatrix("u_vp", cam.combined); p.setUniformf("u_right", right); p.setUniformf("u_up", up); light(p, fx); p.setUniformf("u_tint", 2f); p.setUniformf("u_hollow", 1f)
        val r = 2.6f + 0.9f * fx.over + 0.25f * sin(fx.time * 23f) * fx.over; p.setUniformf("u_at", fx.shipX, fx.shipY + 0.2f, 0f, r); p.setUniformf("u_age", fx.time * 9f); /* it flickers before it goes out, so you know when your finger counts again */ p.setUniformf("u_power", 0.34f * fx.over * (if (s.over > 0f && s.over < 1f) 0.45f + 0.55f * sin(s.over * 38f) * sin(s.over * 38f) else 1f)); quad.render(p, GL20.GL_TRIANGLE_STRIP)
    }
    private val glowC = FloatArray(3)
    private fun craft(s: Sim, fx: Fx) {
        // cold light by day, hot light when the world turns cold: you never drown in it
        val b = fx.back; glowC[0] = 0.25f + 2.2f * b + fx.glow; glowC[1] = 1.3f - 0.75f * b + fx.glow; glowC[2] = 2.2f - 1.9f * b + fx.glow; val o = max(fx.over, 0.92f * fx.full); glowC[0] += (2.4f - glowC[0]) * o; glowC[1] += (1.15f - glowC[1]) * o; glowC[2] += (0.16f - glowC[2]) * o
        model.idt().translate(fx.shipX, fx.shipY, 0f).rotateRad(0f, 0f, 1f, fx.shipRoll).rotateRad(1f, 0f, 0f, fx.shipPitch); val p = sShip; p.bind(); p.setUniformMatrix("u_vp", cam.combined); p.setUniformMatrix("u_model", model); light(p, fx); p.setUniformf("u_glow", glowC[0], glowC[1], glowC[2]); p.setUniformf("u_fuel", s.fuel); dart.render(p, GL20.GL_TRIANGLES)
    }
    private fun tails(s: Sim, fx: Fx) {
        val n = fx.trailN; if (n < 3) return; sTrail.bind(); sTrail.setUniformMatrix("u_vp", cam.combined)
        for (w in -1..1) { var k = 0; val wide = (if (w == 0) 0.30f else 0.06f) * (1f + 2.2f * fx.over); val x0 = w * 2.1f; val y0 = if (w == 0) 0.12f else -0.1f
            for (i in 0 until n) { val j = ((fx.trailAt - 1 - i + Fx.TRAIL) % Fx.TRAIL) * 6; val q = i / (n - 1f); val c = kotlin.math.cos(fx.trail[j + 3]); val d = sin(fx.trail[j + 3]); val x = fx.trail[j] + x0 * c - y0 * d; val y = fx.trail[j + 1] + x0 * d + y0 * c; val z = s.z - fx.trail[j + 2] + 1.4f; val f = (1f - q) * (if (w == 0) (0.55f + 0.9f * s.fuel) * (0.9f + 0.1f * sin(fx.time * 60f)) else 0.8f)
                for (e in intArrayOf(-1, 1)) { trailV[k] = x + e * wide * (if (w == 0) 1f - 0.7f * q else 1f); trailV[k + 1] = y; trailV[k + 2] = z; trailV[k + 3] = glowC[0]; trailV[k + 4] = glowC[1]; trailV[k + 5] = glowC[2]; trailV[k + 6] = f * f * 0.55f; trailV[k + 7] = e.toFloat(); k += 8 } }
            trail.setVertices(trailV, 0, k); trail.render(sTrail, GL20.GL_TRIANGLE_STRIP, 0, k / 8) }
    }

    override fun dispose() { scene?.dispose(); mirror?.dispose(); rays?.dispose(); bloom.dispose(); full.dispose(); noise.dispose(); white.dispose(); listOf(sBlock, sMirror, sThread, sPuff, sSky, sRoad, sShip, sTrail, sEmber, sOrb, sStar, sCrown, sGate, sWheel, sRing, sRays, sFinal).forEach { it.dispose() }; (haz + scn + hou + own).forEach { it.drop() }; road.dispose(); star.dispose(); dart.dispose(); quad.dispose(); embers.dispose(); trail.dispose() }
    private companion object { const val CHUNK = 48f; const val EMBERS = 260; val SHOCK = Array(3) { "u_shock[$it]" }; val FLIP: Matrix4 = Matrix4().setToScaling(1f, -1f, 1f) }
}
