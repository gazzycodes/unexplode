package com.uruj.unexplode

/** A place to write sound. Blocks while the device is busy, which paces the mixer. */
interface PcmOut {
    val rate: Int
    fun write(stereo: ShortArray, samples: Int)
    fun pause()
    fun resume()
    fun close()
}

/** What the game needs from the device it runs on. */
interface Platform {
    fun openAudio(): PcmOut?
    /** A tap of the vibration motor. [strength] 0 to 1. */
    fun buzz(millis: Int, strength: Float)
    /** Screen updates per second right now. */
    val refresh: Float
    /** While someone plays the screen must not go dark. In menus and pauses it may, as with any other app. */
    fun stayLit(on: Boolean) {}
    /** 0 asks for the fastest the screen can do. */
    fun wantFps(fps: Int)
    /** The speeds this screen has, and whether it can run at about [fps]. */
    val paces: String get() = ""
    fun has(fps: Int) = false
    val versionName: String
    /** The kind of phone and its system, for the test report. No names, no numbers that point to anyone. */
    val device: String get() = "computer"
    /** How hot the phone says it is: 0 is cool, 3 and up slows it down. -1 when it doesn't say. */
    val heat: Int get() = -1
    /** Puts a text where the player can paste it. */
    fun copy(text: String) {}
    /** What the player copied last. Only asked for when they press the button for it. */
    fun paste(): String = ""
    /** True when the first builds are still on this phone, under their old name. */
    val elder: Boolean get() = false
    /** How far opening the game has got. An empty string means it is open and drawing. */
    fun step(s: String) {}
    /** Changes when Android throws the graphics context away while the app is in the background. */
    fun graphicsId(): Long = 0L
}
