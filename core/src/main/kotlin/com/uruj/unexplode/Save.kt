package com.uruj.unexplode

import com.badlogic.gdx.Gdx
import com.uruj.unexplode.sim.Kind

/** Settings and records. Everything stays on the phone. */
class Save {
    private val p = Gdx.app.getPreferences("unexplode")
    /** On Android a value that was just written can't be read back before the next flush, so it is remembered here too. */
    private val now = HashMap<String, Any>()
    @Suppress("UNCHECKED_CAST") private inline fun <T : Any> read(k: String, from: () -> T): T = (now[k] as T?) ?: from()
    var best: Long by L("best"); var runs: Int by I("runs"); var far: Int by I("far"); var nerve: Int by I("nerve"); var cores: Int by I("cores")
    /** One bit for every kind of explosion you have learnt, and what else was explained. */
    var known: Int by I("known"); var told: Int by I("told")
    var music: Boolean by B("music", true); var sound: Boolean by B("sound", true); var buzz: Boolean by B("buzz", true); var shake: Boolean by B("shake", true); var fps: Boolean by B("fps", false)
    /** How often you let go right on time, up to 99: the first times are explained. */
    var snaps: Int by I("snaps")
    /** How far you usually get, in hundredths of a level: good players start a little further on. */
    var skill: Int by I("skill")
    /** 90 when the phone runs more evenly at 90 pictures a second than at 120; and how often the game was opened. */
    var pace: Int by I("pace"); var opens: Int by I("opens")
    /** Where the frame guard ended last time, in hundredths. */
    var sharp: Int by I("sharp")
    /** The last runs, one line each, for the test report. */
    var log: String by S("log")
    /** How often each kind was passed, up to 9, and how often in a row it has ended a run since. Help comes and goes with these. */
    fun won(k: Kind) = read("won_$k") { p.getInteger("won_$k", 0) }; fun lost(k: Kind) = read("lost_$k") { p.getInteger("lost_$k", 0) }
    fun tally(k: Kind, passed: Boolean) { val a = if (passed) minOf(9, won(k) + 1) else won(k); val b = if (passed) 0 else minOf(9, lost(k) + 1); if (a != won(k)) { now["won_$k"] = a; p.putInteger("won_$k", a) }; if (b != lost(k)) { now["lost_$k"] = b; p.putInteger("lost_$k", b) } }
    fun flush() = p.flush()
    private inner class L(val k: String) { operator fun getValue(t: Any?, q: Any?) = read(k) { p.getLong(k, 0L) }; operator fun setValue(t: Any?, q: Any?, v: Long) { now[k] = v; p.putLong(k, v) } }
    private inner class I(val k: String) { operator fun getValue(t: Any?, q: Any?) = read(k) { p.getInteger(k, 0) }; operator fun setValue(t: Any?, q: Any?, v: Int) { now[k] = v; p.putInteger(k, v) } }
    private inner class B(val k: String, val d: Boolean) { operator fun getValue(t: Any?, q: Any?) = read(k) { p.getBoolean(k, d) }; operator fun setValue(t: Any?, q: Any?, v: Boolean) { now[k] = v; p.putBoolean(k, v) } }
    private inner class S(val k: String) { operator fun getValue(t: Any?, q: Any?) = read(k) { p.getString(k, "") }; operator fun setValue(t: Any?, q: Any?, v: String) { now[k] = v; p.putString(k, v) } }
}
