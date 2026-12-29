package com.uruj.unexplode

import org.junit.Assert.*
import org.junit.Test

class FrameGuardTest {
    /** A phone that needs [cost] milliseconds for a picture at the designed sharpness, on a screen that shows one every 1/[hz] second. */
    private fun play(g: FrameGuard, hz: Float, cost: Float, secs: Float) { val r = java.util.Random(4); var t = 0f; while (t < secs) { val need = cost * (0.34f + 0.66f * g.scale * g.scale) / (0.34f + 0.66f * 0.64f) * (0.85f + 0.3f * r.nextFloat()) / 1000f; val f = kotlin.math.ceil(need * hz - 0.02f).coerceAtLeast(1f) / hz; g.frame(f, hz, true); t += f } }
    /** What his phone did: 86 to 115 pictures a second on a screen of 120. */
    @Test fun aPhoneBetweenTwoSpeedsIsFoundOut() { val g = FrameGuard(0.8f); play(g, 120f, 8.6f, 40f); assertTrue(g.uneven) }
    @Test fun aFastPhoneKeepsItsSpeed() { val g = FrameGuard(0.8f); play(g, 120f, 5.5f, 60f); assertFalse(g.uneven); assertTrue(g.scale >= 0.8f) }
    @Test fun atNinetyTheSamePhoneIsEven() { val g = FrameGuard(0.8f); play(g, 90f, 8.6f, 60f); assertTrue("${g.fps}", g.fps > 88f); assertTrue(g.scale >= 0.74f) }
    /** His three runs of 67: a screen of 90 where every other picture needs two beats, and no sharpness helps. An even 60 looks better. */
    @Test fun ninetyThatCannotBeHeldBecomesAnEvenSixty() { val g = FrameGuard(0.8f); var t = 0f; var i = 0; while (t < 90f) { val beats = if (g.capped) 1 else if (i++ % 2 == 0) 1 else 2; val f = if (g.capped) 1f / 60f else beats / 90f; g.frame(f, 90f, true); t += f }; assertTrue(g.capped); assertTrue("${g.scale}", g.scale >= 0.79f); assertTrue("${g.fps}", g.fps < 61f) }
}
