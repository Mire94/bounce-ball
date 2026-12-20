# Bounce Spirit

A simple 2D platformer for Android, written in Kotlin. Roll, jump and bounce through 30 individually designed compact courses across six themed worlds to reach the finish flag. Collect 675 rings, explore caves and branching paths, and cross long floating platforms with precisely timed jumps. The redesigned maps use sharper collision-matched curves, deep bowls, tiered climbs, soft tunnel-backdrop transitions, and themed solid-face details.

## How to play

Use the left and right buttons to roll, and the jump button to jump. Hold jump for a higher leap. Springs launch the ball automatically. Jump low debris traps and roll below hanging loads. Avoid hazards, collect rings and reach the flag to complete a level. Replay stages to collect any rings you missed. Unique rings collected on completed attempts are saved; restarting a stage resets its live ring counter.

## Level layouts

[View the complete source-layout atlas](docs/level-layout-atlas.png) (schematic, not in-game screenshots). All 30 maps were rebuilt and renamed. The original scenic assets, themed order and saved progression are retained.

Regenerate maps with `python scripts/design_levels.py` and verify them with `python tests/validate_levels.py --routes`.

## World ball skins

[Preview all six ball designs](docs/ball-skins.jpg). The original Blue Spirit is available from the beginning. Each of the other five skins unlocks by collecting every unique ring in its own five-level world and finishing the relevant levels.

| Skin | World | Required unique rings |
| --- | --- | ---: |
| Blue Spirit | Forest / default | 0 (always available) |
| Tide Pearl | Island Coast (6–10) | 90 |
| Lantern Heart | Lantern Village (11–15) | 105 |
| Frost Quartz | Mountain Peaks (16–20) | 120 |
| Foundry Core | Steel City (21–25) | 135 |
| Skyline Pulse | Skyline Rooftops (26–30) | 150 |

Open **Skins** on the main menu to preview every design, inspect your world progress and equip an unlocked skin. Existing saved ring masks count automatically; duplicate pickups do not count twice. Ring progress is saved at the finish flag, so completed replays can collect missed rings. The selected skin is saved and changes the rolling ball, trail, menu hero and life icons only. Unlock All Levels and Unlock All Skins are independent, optional Settings switches. They provide access without awarding rings. Turning the skin switch off returns a temporarily equipped, unearned skin to Blue Spirit. Reset Progress clears ring rewards and both switches. The Android application ID and saved-preferences keys are retained.

The skins are original offline-generated sprite assets (reproduce with `python scripts/generate_ball_skins.py`) with no gameplay-stat changes. The 256px WebP files are only decoded on demand.

## Menus and HUD

[Style B: main menu, settings, worlds and skins](docs/style-b-menus.jpg) · [Style B: HUD, controls and pause menu](docs/style-b-gameplay.jpg). The chosen sharp, open-line design uses a cyan slanted Continue ribbon, italic navigation, angled switches and chamfered cards. Shared path primitives reuse existing paint/path objects; gameplay, room generation, all six skins, progression, saved preferences and touch behavior are unchanged. These are source-based design previews using the existing art, not Android screenshots. The earlier rounded-interface previews remain in the docs folder for comparison. Recreate the current mockups with `python scripts/render_menu_previews.py`.

## Build

Open the project in Android Studio, sync Gradle and build the APK. You can also use the included GitHub Actions APK build workflow.

Made by Mire.
