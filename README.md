# Unexplode

You fly head-on through a city that is blowing up. Hold, and time runs backwards for everything but you: towers stand up again, fire goes back into its spark, even the sound turns round. Let go, and it all goes off again.

Rewinding burns fuel, and only close calls give it back. Playing safe slowly kills you.

- `core` the rules (`sim`), the picture (`gfx`), sound (`audio`), screens
- `desktop` play it on a computer, plus the tools that test it: `Balance` (bots), `Tour` (every screen and button), `Soak`, `Shots`, `Cost`
- `android` the app. Every push builds it and plays it on emulators

Every explosion is a formula of its own clock, so nothing is recorded to run it backwards. All sounds are made by `tools/make_audio.py`. Fonts: Unbounded and Chakra Petch (SIL Open Font License, see `assets/fonts/OFL.txt`).

Play on a computer: `gradle :desktop:run`, then hold the mouse button or the space bar.
