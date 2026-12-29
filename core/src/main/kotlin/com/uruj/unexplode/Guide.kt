package com.uruj.unexplode

import com.uruj.unexplode.sim.Ev
import com.uruj.unexplode.sim.Kind
import com.uruj.unexplode.sim.Street

/** What the play screen can show you. Everything drawn there by the game has a name here, and the guide explains each. */
enum class Sign { SCORE, CHAIN, PAUSE, WAY, GRADE, FUEL, CORE_MARK, DRIVE, EDGE, DOOR, PRACTICE, RING, SPARK, DEBRIS }

/**
 * The guide, topic by topic. Whatever is added to the game gets its place here in the same build: GuideTest fails when a danger, an event or a sign is in none of them.
 */
enum class Topic(val group: Int, /** On its button. */ val label: String, val title: String, val line: String, /** What flies past while you read. */ val kinds: List<Kind>, /** How closely it is passed, in turn. */ val marks: IntArray = intArrayOf(1),
                 val signs: Set<Sign> = emptySet(), val tells: Set<Ev> = emptySet(), val about: Kind? = null, /** What its PRACTISE button plays. */ val trains: Kind? = about) {
    HOLD(0, "Hold", "HOLD", "Hold and the blast runs backwards. Let go and it blows up again. You fly straight on either way.", listOf(Kind.TOWER, Kind.TRAIN), tells = setOf(Ev.HOLD, Ev.LET, Ev.GO, Ev.BLOW, Ev.DIE)),
    FUEL(0, "Fuel", "FUEL", "Holding burns it. Close calls refill it, and a new district fills it up. When it is empty you can't hold any more.", listOf(Kind.TOWER), intArrayOf(1, 1, 0), setOf(Sign.FUEL), setOf(Ev.DRY, Ev.LOW)),
    EDGES(0, "Edges", "EDGES", "They show what happens if you let go now. Red hits you, so hold. Gold passes close and pays. Pale misses you. Leave it alone.", listOf(Kind.TOWER), intArrayOf(1, 3), setOf(Sign.EDGE)),
    DEBRIS(0, "Debris", "DEBRIS", "Small pieces never hurt you. They stream round you and can't touch you. Only big things with bright edges can end your run.", listOf(Kind.TOWER), intArrayOf(1, 2), setOf(Sign.DEBRIS)),
    GRADES(0, "Close calls", "CLOSE CALLS", "Hold to save yourself, and pass close. Time slows, and a spark jumps to what you escaped. What passes without your doing pays nothing.", listOf(Kind.TOWER), intArrayOf(2, 1, 0, 3), setOf(Sign.GRADE, Sign.SPARK), setOf(Ev.GRAZE, Ev.PAST)),
    SNAP(0, "Snap", "SNAP", "A ring closes on you while you hold. Let go right as it closes: a burst of speed, points and fuel. Sooner kills you, later pays less.", listOf(Kind.TOWER), intArrayOf(4), setOf(Sign.RING), setOf(Ev.SNAP), trains = Kind.TOWER),
    CHAIN(0, "Chain", "CHAIN", "CLOSE, a snap and a shard add 1, INSANE adds 2. It multiplies your points. Hold too long, pass too far away, and half of it is gone.", listOf(Kind.TOWER), intArrayOf(1, 0, 1, 0, 1, 3), setOf(Sign.SCORE, Sign.CHAIN), setOf(Ev.WIDE)),
    SCORE(0, "Score", "SCORE", "Points come from how far you fly, from close calls, snaps and shards times your chain, and from each district you finish.", listOf(Kind.TOWER, Kind.TRAIN), intArrayOf(1, 0), setOf(Sign.SCORE, Sign.CHAIN)),
    DISTRICT(0, "Districts", "DISTRICTS", "The line shows how far it is to the end of this one. Get past what waits there, and the next one is faster and tighter.", listOf(Kind.CORE), signs = setOf(Sign.WAY), tells = setOf(Ev.CORE, Ev.BOOM, Ev.NEXT)),
    OVER(0, "Overdrive", "OVERDRIVE", "Close calls, snaps and shards fill the gold line. When full, you smash through everything for a few seconds, no holding, and fuel refills.", listOf(Kind.TOWER), intArrayOf(1, 0), setOf(Sign.DRIVE), setOf(Ev.READY, Ev.OVER, Ev.SMASH, Ev.CALM)),
    SCREEN(0, "Screen", "THE SCREEN", "Blue bar: your fuel. The white mark on it: what the core will take. Gold line: overdrive.", listOf(Kind.TOWER, Kind.TRAIN), intArrayOf(1, 0), setOf(Sign.SCORE, Sign.CHAIN, Sign.PAUSE, Sign.WAY, Sign.FUEL, Sign.CORE_MARK, Sign.DRIVE)),

    PRACTICE(0, "Practice", "PRACTICE", "Open any danger or end in this guide and press PRACTISE to play it alone. It starts easy, gets harder and never touches your best.", listOf(Kind.CORE), signs = setOf(Sign.PRACTICE)),

    TOWER(1, "Tower", "TOWER", "Hold until its edges turn gold. Then let go, and it comes down just behind you.", Kind.TOWER),
    WALL(1, "Wall", "WALL", "It has to blow open, so don't hold. Hold and it closes again. A blink just before you reach it makes the hole smaller, and that pays.", Kind.BRIDGE),
    TRAIN(1, "Train", "TRAIN", "Pass in front of it or behind it. Hold to pull it back. If it is already past you, don't touch, or it comes back into you.", Kind.TRAIN),
    CRYSTALS(1, "Crystals", "CRYSTALS", "They don't obey you. They close while you hold and open when you let go. Let go late and you slip through a narrow gap.", Kind.TEETH),
    ROOF(1, "Roof", "ROOF", "Fly under it before it lands, or over it once it lies there. Hold to lift it up again.", Kind.SLAB),
    ROAD(1, "Road", "ROAD", "Pass while the road hangs above you. Too early and it hits you going up, too late and it hits you coming down.", Kind.GEYSER),
    SHARD(1, "Shard", "TIME SHARD", "It can't hurt you. It crosses your way too early. Hold to pull it back until it turns gold, let go, and it fills your overdrive.", listOf(Kind.SHARD), tells = setOf(Ev.SHARD), about = Kind.SHARD),
    TURBINE(1, "Turbine", "TURBINE", "Pass between two blades. A short hold turns them back. Several in a row can also be the end of a district.", Kind.FAN),

    CORE(2, "Core", "CORE", "A star over a gate. Its fire kills you. Hold while the gate is red and it shrinks. Let go when the gate is gold, and it blows up behind you.", listOf(Kind.CORE), signs = setOf(Sign.DOOR), about = Kind.CORE),
    AVENUE(2, "Avenue", "AVENUE", "Every house falls at once. They run on the same clock, so one long hold before the first one lifts them all.", Kind.AVENUE),
    VOID(2, "Void", "VOID", "It grows while you hold and shrinks when you let go. Save your holds for what would hit you on the way.", Kind.VOID);

    constructor(group: Int, label: String, title: String, line: String, k: Kind) : this(group, label, title, line, listOf(k), intArrayOf(1), about = k)

    companion object {
        val GROUPS = listOf("How it works", "What comes at you", "How districts end")
        fun of(k: Kind) = values().first { it.about == k }
        /** What the guide says nothing about. Has to be empty. */
        fun missing() = Kind.values().filter { k -> values().none { it.about == k } }.map { "danger $it" } + Ev.values().filter { e -> values().none { e in it.tells } }.map { "event $it" } + Sign.values().filter { s -> values().none { s in it.signs } }.map { "sign $it" }
    }
}
