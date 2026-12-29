# Unexplode

You fly head-on through a city that is blowing up. Hold, and time runs backwards for everything but you: towers stand up again, fire goes back into its spark, even the sound turns round. Let go, and it all goes off again.

Rewinding burns fuel, and only close calls give it back. Playing safe slowly kills you. The edge of every danger tells you what happens if you let go now: red hits you, gold passes so close that it pays, pale misses you and pays nothing.

Violet crystals don't obey you: they close while you hold. A chain of close calls makes you unstoppable for a few seconds, and then your finger can rest. The guide in the game explains every single thing in it, topic by topic, and any danger can be practised alone from its page. Every district ends in its own way, and it gets harder for as long as you last.

- `core` the rules (`sim`), the picture (`gfx`), sound (`audio`), screens
- `desktop` play it on a computer, plus the tools that test it: `Balance` (bots), `Tour` (every screen and button), `Asks` (walks whole runs and fails when a lesson asks for something the finger can't do), `Flick` (nothing may blink), `Soak`, `Shots`, `Cost`
- `android` the app. Every push builds it and plays it on emulators

Every explosion is a formula of its own clock, so nothing is recorded to run it backwards. All sounds are made by `tools/make_audio.py`. Fonts: Unbounded and Chakra Petch (SIL Open Font License, see `assets/fonts/OFL.txt`).

Play on a computer: `gradle :desktop:run`, then hold the mouse button or the space bar.

## What pays

Only what you did yourself. A danger that would have missed you anyway passes without a word. Whatever you held for pays by how close it came, and time slows only then, with a spark to the thing you escaped. Letting go in the moment the ring closes is a **snap**. **Time shards** cross your line too early: hold to pull them back into it.

Made by URUJ Labs. The app id is `com.urujlabs.unexplode`; builds 1 to 4 were `com.uruj.unexplode`, and their best score can be brought over in the settings.
