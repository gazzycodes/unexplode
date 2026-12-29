package com.uruj.unexplode

import org.junit.Assert.*
import org.junit.Test

/** The records come over from another copy of the game by its test report. */
class BringTest {
    private fun save(): Save { val m = HashMap<String, Any?>(); val p = java.lang.reflect.Proxy.newProxyInstance(javaClass.classLoader, arrayOf(com.badlogic.gdx.Preferences::class.java)) { q, f, a -> when { f.name.startsWith("put") -> { m[a[0] as String] = a[1]; q }; f.name.startsWith("get") && a != null && a.size == 2 -> m[a[0]] ?: a[1]; else -> null } } as com.badlogic.gdx.Preferences
        com.badlogic.gdx.Gdx.app = java.lang.reflect.Proxy.newProxyInstance(javaClass.classLoader, arrayOf(com.badlogic.gdx.Application::class.java)) { _, f, _ -> if (f.name == "getPreferences") p else null } as com.badlogic.gdx.Application; return Save() }
    private val text = "Unexplode 0.1.3\nsome phone, 1080x2400, screen 60 90 120 Hz, steady 90\nbest 9866, runs 25, farthest 4757 m, cores 3, nerve 8, lessons 487, skill 138\n80s 4757m score 9866"
    @Test fun theBestComesOver() { val s = save(); assertEquals(9866L, s.bring(text)); assertEquals(9866L, s.best); assertEquals(25, s.runs); assertEquals(4757, s.far); assertEquals(3, s.cores); assertEquals(8, s.nerve); assertEquals(487, s.known); assertEquals(138, s.skill) }
    @Test fun nothingGetsWorse() { val s = save(); s.best = 20000; s.far = 9000; s.known = 8; s.bring(text); assertEquals(20000L, s.best); assertEquals(9000, s.far); assertEquals(495, s.known) }
    @Test fun otherTextsDoNothing() { val s = save(); for (t in listOf("", "hello", "best 5, runs 1", "Unexplode is fun", "Unexplode\nbest 99999999999999999999, runs 1, farthest 1 m, cores 1, nerve 1, lessons 1, skill 1")) assertNull(t, s.bring(t)); assertEquals(0L, s.best) }
}
