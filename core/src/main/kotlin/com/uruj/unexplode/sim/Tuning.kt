package com.uruj.unexplode.sim

/** Every number that decides how the game feels. Metres, seconds, radians. */
object Tuning {
    const val DT = 1f / 120f
    /** You: a small craft on a straight line above the middle of the road. */
    const val H = 9f; const val R = 1.0f
    /** The road between the fronts of the houses is twice this wide. */
    const val STREET = 14f
    /** How fast the world runs backwards while you hold, and how quickly it turns round. */
    const val BACK = 1.15f; const val TURN = 0.045f
    /** Fuel per second of rewinding. */
    const val BURN = 0.42f
    /** How near counts, in metres of free air, and what it gives back. */
    const val INSANE = 1.4f; const val CLOSE = 3.4f; const val NEAR = 6.2f
    val REFILL = floatArrayOf(0.44f, 0.27f, 0.11f)
    val PAY = intArrayOf(60, 25, 10)
    const val MOST_NERVE = 20
    /** Falling things fall slowly: they are as big as houses. */
    const val G = 14f
    /** Flying speed in the first district, what each new one adds, and the most. */
    const val V0 = 46f; const val VUP = 5f; const val VMAX = 86f
    /** Fuel a full core asks for, roughly. The gauge shows a mark there. */
    const val CORE_NEED = 0.60f
    const val CORE_Y = 36f
}
