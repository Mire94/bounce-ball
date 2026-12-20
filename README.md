# Bounce Ball

A simple 2D platformer for Android, written in Kotlin. Roll, jump and bounce through 30 individually designed compact courses across six themed worlds to reach the finish flag. Collect 675 rings, explore caves and branching paths, and cross long floating platforms with precisely timed jumps. The redesigned maps use sharper collision-matched curves, deep bowls, tiered climbs, soft tunnel-backdrop transitions, and themed solid-face details.

## How to play

Use the left and right buttons to roll, and the jump button to jump. Hold jump for a higher leap. Springs launch the ball automatically. Jump low debris traps and roll below hanging loads. Avoid hazards, collect rings and reach the flag to complete a level. Replay stages to collect any rings you missed. Unique rings collected on completed attempts are saved; restarting a stage resets its live ring counter.

## Level layouts

[View the complete source-layout atlas](docs/level-layout-atlas.png) (schematic, not in-game screenshots). All 30 maps were rebuilt and renamed. The original scenic assets, themed order and saved progression are retained.

Regenerate maps with `python scripts/design_levels.py` and verify them with `python tests/validate_levels.py --routes`.

## Build

Open the project in Android Studio, sync Gradle and build the APK. You can also use the included GitHub Actions APK build workflow.

Made by Mire.
