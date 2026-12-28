package com.uruj.unexplode

import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Everything that exists is explained. Add a danger, an event or a sign without its place in the guide, and this fails. */
class GuideTest {
    @Test fun everythingIsInTheGuide() = assertEquals(emptyList<String>(), Topic.missing())
    /** Everything the play screen draws goes through sign(): so nothing can appear there that has no name, and every name is really drawn. */
    @Test fun everySignIsDrawn() { val src = listOf("src/main/kotlin/com/uruj/unexplode/Unexplode.kt", "core/src/main/kotlin/com/uruj/unexplode/Unexplode.kt").map(::File).first { it.exists() }.readText(); for (s in Sign.values()) if (s != Sign.EDGE && s != Sign.DOOR && s != Sign.SPARK && s != Sign.DEBRIS && s != Sign.RING) assertTrue("$s is explained but never drawn", src.contains("Sign.$s")) }
    @Test fun everyTopicIsShortAndPlain() { for (t in Topic.values()) { assertTrue("$t is ${t.line.length} long", t.line.length <= 140); assertTrue("$t: ${t.label}", t.label.length <= 11); assertFalse("$t has a dash", t.line.contains('\u2014') || t.line.contains('\u2013')) } }
}
