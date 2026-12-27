package com.uruj.unexplode.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.uruj.unexplode.gfx.Gl
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Text, panels and buttons. Whatever can be pressed is a plate with two cut corners and a bright edge, and nothing else on the screen looks like that. */
class Ui : Disposable {
    var w = 1f; var h = 1f; var u = 1f; var top = 0f; var bottom = 0f
    lateinit var title: BitmapFont; lateinit var huge: BitmapFont; lateinit var big: BitmapFont; lateinit var mid: BitmapFont; lateinit var small: BitmapFont
    /** For dark words on bright buttons: no edge, or it looks smudged. */
    lateinit var ink: BitmapFont; lateinit var note: BitmapFont
    private val shader = Gl.shader("sprite", "sprite")
    val batch = SpriteBatch(600, shader)
    private val panels = Gl.shader("panel", "panel")
    private val F = 18; private val MAX = 420
    private val v = FloatArray(MAX * 4 * F); private var n = 0
    private val mesh = Mesh(false, MAX * 4, MAX * 6, Gl.attr(2, "a_pos"), Gl.attr(4, "a_box"), Gl.attr(4, "a_fill"), Gl.attr(4, "a_line"), Gl.attr(4, "a_style")).apply {
        val ix = ShortArray(MAX * 6); for (i in 0 until MAX) { val q = i * 4; intArrayOf(q, q + 1, q + 2, q + 2, q + 3, q).forEachIndexed { k, j -> ix[i * 6 + k] = j.toShort() } }; setIndices(ix)
    }
    private class Label(var text: String, var font: BitmapFont, var x: Float, var y: Float, var width: Float, var align: Int, val c: Color, var scale: Float) { var wrap = false }
    private val labels = ArrayList<Label>(); private var used = 0
    private val layout = GlyphLayout()

    // touches this frame
    var downX = -1f; var downY = -1f; var tapX = -1f; var tapY = -1f; private var pressX = -1f; private var pressY = -1f
    private class Hit(val x: Float, val y: Float, val w: Float, val h: Float, val name: String)
    private val hits = ArrayList<Hit>(); private var lastHits = ArrayList<Hit>()

    fun resize(width: Int, height: Int, insetTop: Int, insetBottom: Int) {
        w = width.toFloat(); h = height.toFloat(); u = min(w / 1080f, h / 1900f)
        top = h - insetTop - 34f * u; bottom = insetBottom + 34f * u
        if (this::title.isInitialized) listOf(title, huge, big, mid, small, ink, note).forEach { it.dispose() }
        val g = FreeTypeFontGenerator(Gdx.files.internal("fonts/words.ttf")); val big0 = FreeTypeFontGenerator(Gdx.files.internal("fonts/title.ttf"))
        fun f(from: FreeTypeFontGenerator, size: Float, shade: Float) = from.generateFont(FreeTypeFontGenerator.FreeTypeFontParameter().apply {
            this.size = (size * u).toInt().coerceAtLeast(8); characters = " !\"#%&'()*+,-./0123456789:;<=>?ABCDEFGHIJKLMNOPQRSTUVWXYZ[]abcdefghijklmnopqrstuvwxyz"
            minFilter = Texture.TextureFilter.Linear; magFilter = Texture.TextureFilter.Linear; if (shade > 0f) { borderWidth = shade * u; borderColor = Color(0f, 0f, 0f, 0.55f) }
        }).apply { setUseIntegerPositions(false) }
        title = f(big0, 190f, 0f); huge = f(g, 156f, 3f); big = f(g, 84f, 3f); mid = f(g, 54f, 2.5f); small = f(g, 40f, 2f); ink = f(g, 86f, 0f); note = f(g, 48f, 0f); big0.dispose()
        g.dispose()
    }

    /** For tests: where every word and every part of the screen is, to see whether any two get into each other's way. */
    class Box(val name: String, val x: Float, val y: Float, val w: Float, val h: Float, val word: Boolean) { fun hits(o: Box, by: Float) = min(x + w, o.x + o.w) - kotlin.math.max(x, o.x) > by && min(y + h, o.y + o.h) - kotlin.math.max(y, o.y) > by; fun holds(o: Box, by: Float) = o.x >= x - by && o.y >= y - by && o.x + o.w <= x + w + by && o.y + o.h <= y + h + by }
    var audit = false; val boxes = ArrayList<Box>()
    fun part(name: String, x: Float, y: Float, w: Float, h: Float) { if (audit) boxes += Box(name, x, y, w, h, false) }
    fun clashes(hole: Box?): List<String> {
        val all = boxes + hits.map { Box("[" + it.name + "]", it.x + 8f * u, it.y + 8f * u, it.w - 16f * u, it.h - 16f * u, false) }; val out = ArrayList<String>(); val by = 3f * u
        for (i in all.indices) { val a = all[i]; if (hole != null && a.hits(hole, 0f)) out += "${a.name} under the camera"; if (a.word && (a.x < 0f || a.x + a.w > w + 1f || a.y < 0f || a.y + a.h > h)) out += "${a.name} leaves the screen"
            for (j in i + 1 until all.size) { val b = all[j]; if (!a.hits(b, if (a.word && b.word && a.name.length > 1 && b.name.length > 1) -8f * u else by) || !a.word && !b.word) continue /* two words also need air between them */; if (a.word && !b.word && b.holds(a, by) || b.word && !a.word && a.holds(b, by)) continue; out += "${a.name} on ${b.name}" } }
        return out
    }

    fun begin() { n = 0; boxes.clear(); used = 0; lastHits = ArrayList(hits); hits.clear() }

    /** True if a finger landing here belongs to a button and not to the game. */
    /** The button under a finger, if there is one. */
    fun nameAt(x: Float, y: Float): String? = hits.lastOrNull { x in it.x..(it.x + it.w) && y in it.y..(it.y + it.h) }?.name
    /** Hears the name of every button that was pressed. */
    var heard: ((String) -> Unit)? = null
    fun covers(x: Float, y: Float) = hits.any { x in it.x..(it.x + it.w) && y in it.y..(it.y + it.h) }
    /** Middle of the button whose name starts with [word], if it is on screen. For tests. */
    fun find(word: String): Pair<Float, Float>? = hits.lastOrNull { it.name.startsWith(word) }?.let { it.x + it.w / 2 to it.y + it.h / 2 }
    private var mapped = 0
    /** Where every button is, once after each change. Lets a test on a phone press them by name. */
    fun map(): String? {
        var k = hits.size; for (i in hits.indices) k = k * 31 + hits[i].name.hashCode() + hits[i].y.toInt()
        if (k == mapped) return null
        mapped = k; return hits.joinToString(";") { "${it.name.replace(' ', '_')}=${(it.x + it.w / 2).toInt()},${(h - it.y - it.h / 2).toInt()}" }
    }
    fun touchDown(x: Float, y: Float) { pressX = x; pressY = y; downX = x; downY = y }
    fun touchUp(x: Float, y: Float) { tapX = x; tapY = y; downX = -1f }
    fun endTouches() { tapX = -1f; tapY = -1f }

    fun panel(x: Float, y: Float, pw: Float, ph: Float, corner: Float, fr: Float, fg: Float, fb: Float, fa: Float,
              lr: Float = 0f, lg: Float = 0f, lb: Float = 0f, la: Float = 0f, line: Float = 0f, glow: Float = 0f, shine: Float = 0f, rot: Float = 0f) {
        if (n + 4 * F > v.size) return
        val hw = pw / 2; val hh = ph / 2; val cx = x + hw; val cy = y + hh; val m = 2f + glow
        val c = cos(rot); val s = sin(rot)
        for (k in 0 until 4) {
            val lx = (hw + m) * (if (k == 0 || k == 3) -1 else 1); val ly = (hh + m) * (if (k < 2) -1 else 1)
            v[n] = cx + lx * c - ly * s; v[n + 1] = cy + lx * s + ly * c; v[n + 2] = lx; v[n + 3] = ly; v[n + 4] = hw; v[n + 5] = hh
            v[n + 6] = fr; v[n + 7] = fg; v[n + 8] = fb; v[n + 9] = fa; v[n + 10] = lr; v[n + 11] = lg; v[n + 12] = lb; v[n + 13] = la
            v[n + 14] = min(corner, min(hw, hh)); v[n + 15] = line; v[n + 16] = glow; v[n + 17] = shine; n += F
        }
    }

    fun text(t: String, f: BitmapFont, x: Float, y: Float, width: Float, align: Int, r: Float, g: Float, b: Float, a: Float = 1f, scale: Float = 1f, wrap: Boolean = false) {
        if (a <= 0.01f) return
        val l = if (used < labels.size) labels[used] else Label("", f, 0f, 0f, 0f, 0, Color(), 1f).also { labels += it }
        used++
        l.text = t; l.font = f; l.x = x; l.y = y; l.width = width; l.align = align; l.c.set(r, g, b, a.coerceAtMost(1f)); l.scale = scale; l.wrap = wrap
    }
    fun center(t: String, f: BitmapFont, y: Float, r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f, scale: Float = 1f) = text(t, f, 0f, y, w, Align.center, r, g, b, a, scale)
    fun width(t: String, f: BitmapFont): Float { layout.setText(f, t); return layout.width }
    /** How tall a text gets when it is folded into [bw]. */
    fun tall(t: String, f: BitmapFont, bw: Float, scale: Float): Float { f.data.setScale(scale); layout.setText(f, t, Color.WHITE, bw, Align.left, true); f.data.setScale(1f); return layout.height }
    /** Folded text, a little smaller when it would not fit into [bh]. */
    fun para(t: String, f: BitmapFont, x: Float, y: Float, bw: Float, bh: Float, r: Float, g: Float, b: Float, a: Float = 1f, scale: Float = 1f, align: Int = Align.left) {
        var k = scale; while (k > scale * 0.68f && tall(t, f, bw, k) > bh) k *= 0.95f
        text(t, f, x, y, bw, align, r, g, b, a, k, true)
    }
    /** A piece of a texture, drawn at once, over what was queued before. */
    fun picture(t: Texture, x: Float, y: Float, pw: Float, ph: Float, u0: Float, v0: Float, u1: Float, v1: Float, k: Float = 1f) {
        flush(); Gl.premultiplied()
        batch.projectionMatrix.setToOrtho2D(0f, 0f, w, h); batch.begin(); batch.setColor(k, k, k, 1f); batch.draw(t, x, y, pw, ph, u0, v0, u1, v1); batch.setColor(1f, 1f, 1f, 1f); batch.end()
    }
    fun hit(name: String, x: Float, y: Float, bw: Float, bh: Float, pad: Float = 14f * u): Boolean {
        val a = x - pad; val b = y - pad; val c = bw + pad * 2; val d = bh + pad * 2
        hits += Hit(a, b, c, d, name)
        fun inside(px: Float, py: Float) = px in a..(a + c) && py in b..(b + d)
        val yes = tapX >= 0 && inside(tapX, tapY) && inside(pressX, pressY)
        if (yes) heard?.invoke(name)
        return yes
    }
    fun pressed(x: Float, y: Float, bw: Float, bh: Float) = downX >= 0 && downX in x..(x + bw) && downY in y..(y + bh)

    private fun r(c: Int) = ((c shr 16) and 255) / 255f
    private fun g(c: Int) = ((c shr 8) and 255) / 255f
    private fun b(c: Int) = (c and 255) / 255f
    /** A plate with two cut corners. A negative corner tells the shader to cut and not to round. */
    fun plate(x: Float, y: Float, bw: Float, bh: Float, face: Int, fa: Float, edge: Int, ea: Float, line: Float = 4f * u, glow: Float = 0f, shine: Float = 0f) = panel(x, y, bw, bh, -min(bw, bh) * 0.24f, r(face), g(face), b(face), fa, r(edge), g(edge), b(edge), ea, line, glow, shine)
    /** The one big action on a screen: burning. */
    fun primary(t: String, x: Float, y: Float, bw: Float, bh: Float, beat: Float = 0f): Boolean {
        val p = pressed(x, y, bw, bh); val k = (if (p) -7f else 5f * beat) * u; plate(x - k, y - k * 0.5f, bw + 2 * k, bh + k, if (p) 0x2FB9FF else 0xFF5A14, 1f, if (p) 0xD8F6FF else 0xFFD9A0, 1f, 5f * u, (26f + 22f * beat) * u, 1f)
        val s = min(1.25f, (bw - 80f * u) / (width(t, ink) + 1f)) * (1f + 0.02f * beat); text(t, ink, x, y + bh / 2 + ink.capHeight * s / 2, bw, Align.center, 0.10f, 0.02f, 0.02f, 1f, s); return hit(t, x, y, bw, bh)
    }
    /** Everything else you can press. */
    fun secondary(t: String, x: Float, y: Float, bw: Float, bh: Float, name: String = t): Boolean {
        val p = pressed(x, y, bw, bh); plate(x, y, bw, bh, if (p) 0x2FB9FF else 0x0B1020, if (p) 0.9f else 0.80f, 0xFFB26B, 1f, 4f * u, 8f * u)
        val s = min(1.1f, (bw - 44f * u) / (width(t, note) + 1f)); text(t, note, x, y + bh / 2 + note.capHeight * s / 2, bw, Align.center, 1f, 0.93f, 0.84f, 1f, s); return hit(name, x, y, bw, bh, 6f * u)
    }
    fun forgetTouch() { pressX = -1f; pressY = -1f; downX = -1f; tapX = -1f }
    /** A square button with a sign on it: 0 pause, 1 settings, 2 back, 3 on. */
    fun square(x: Float, y: Float, d: Float, icon: Int, on: Boolean = true): Boolean {
        val p = pressed(x, y, d, d); val a = if (on) 1f else 0.3f; plate(x, y, d, d, if (p) 0x2FB9FF else 0x0B1020, 0.80f * a, 0xFFB26B, a, 4f * u, 6f * u); val cx = x + d / 2; val cy = y + d / 2
        fun bar(bx: Float, by: Float, bw: Float, bh: Float, rot: Float = 0f) = panel(cx + bx * d - bw * d / 2, cy + by * d - bh * d / 2, bw * d, bh * d, 3f * u, 1f, 0.93f, 0.84f, a, rot = rot)
        when (icon) {
            0 -> { bar(-0.12f, 0f, 0.12f, 0.42f); bar(0.12f, 0f, 0.12f, 0.42f) }
            2 -> { bar(-0.03f, 0.095f, 0.34f, 0.10f, 0.785f); bar(-0.03f, -0.095f, 0.34f, 0.10f, -0.785f) }
            3 -> { bar(0.03f, 0.095f, 0.34f, 0.10f, -0.785f); bar(0.03f, -0.095f, 0.34f, 0.10f, 0.785f) }
            1 -> for (i in -1..1) { bar(0f, i * 0.18f, 0.54f, 0.05f); bar(if (i == 0) 0.12f else -0.11f, i * 0.18f, 0.13f, 0.14f) }
        }
        return hit(when (icon) { 0 -> "pause"; 1 -> "settings"; 2 -> "previous"; else -> "next" }, x, y, d, d) && on
    }
    fun toggle(t: String, sub: String, on: Boolean, x: Float, y: Float, bw: Float, bh: Float): Boolean {
        val p = pressed(x, y, bw, bh); plate(x, y, bw, bh, if (p) 0x1C5E86 else 0x0B1020, 0.84f, 0xFFB26B, 0.85f, 3f * u)
        text(t, note, x + 44f * u, y + bh / 2 + (if (sub.isEmpty()) note.capHeight / 2 else note.capHeight + 6f * u), bw, Align.left, 1f, 0.93f, 0.84f, 1f, 1f)
        if (sub.isNotEmpty()) text(sub, note, x + 44f * u, y + bh / 2 - 12f * u, bw, Align.left, 0.75f, 0.68f, 0.70f, 1f, 0.70f)
        val sw = 132f * u; val sh = 66f * u; val sx = x + bw - sw - 34f * u; val sy = y + (bh - sh) / 2; val k = sh - 18f * u
        if (on) plate(sx, sy, sw, sh, 0xFF5A14, 1f, 0xFFD9A0, 1f, 3f * u, 8f * u) else plate(sx, sy, sw, sh, 0x20263A, 1f, 0x6C7390, 1f, 3f * u)
        plate(if (on) sx + sw - k - 9f * u else sx + 9f * u, sy + 9f * u, k, k, if (on) 0xFFF3DF else 0x8A90AC, 1f, 0xFFFFFF, 0f, 0f); return hit(t, x, y, bw, bh, 2f * u)
    }

    /** Draws what is queued so far. Call again to put a new layer on top. */
    fun flush(toW: Float = w, toH: Float = h) {
        Gl.premultiplied()
        if (n > 0) {
            mesh.setVertices(v, 0, n)
            panels.bind(); panels.setUniformf("u_screen", toW, toH)
            mesh.render(panels, GL20.GL_TRIANGLES, 0, n / F / 4 * 6)
            n = 0
        }
        if (used > 0) {
            batch.projectionMatrix.setToOrtho2D(0f, 0f, toW, toH)
            batch.begin()
            for (i in 0 until used) {
                val l = labels[i]
                if (audit && l.c.a > 0.02f && (l.text.length > 1 || l.font === title)) { l.font.data.setScale(l.scale); layout.setText(l.font, l.text, Color.WHITE, l.width, l.align, l.wrap); val tw = layout.width; val th = if (l.wrap) layout.height else l.font.capHeight; val bx = if (l.align and Align.left != 0) l.x else if (l.align and Align.right != 0) l.x + l.width - tw else l.x + (l.width - tw) / 2; boxes += Box(l.text, bx, l.y - th, tw, th, true) }
                l.font.data.setScale(l.scale)
                l.font.color = l.c
                val lift = l.font.capHeight * 0f
                l.font.draw(batch, l.text, l.x, l.y + lift, l.width, l.align, l.wrap)
                l.font.data.setScale(1f)
            }
            batch.end()
            used = 0
        }
        Gdx.gl.glDisable(GL20.GL_BLEND)
    }

    override fun dispose() { listOf(title, huge, big, mid, small, ink, note).forEach { it.dispose() }; batch.dispose(); shader.dispose(); panels.dispose(); mesh.dispose() }
}
