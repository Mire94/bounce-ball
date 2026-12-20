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

[Fantasy HUD and cinematic main menu](docs/fantasy-cinematic.jpg) · [Short animated menu preview](docs/cinematic-menu.webp). The HUD uses matching gold-edged relic plaques, a centered level indicator, an aligned ring count, a continuous progress track (green when complete), and compact circular movement controls. The Pause touch target shares the HUD layout; all movement hit targets and accessibility settings are preserved.

The main menu keeps the approved Style B navigation with smaller painted buttons, the original moonlit forest art, slowly drifting camera, a bounded canopy mesh that simulates wind blowing through the trees, drifting motes, and a rotating, floating equipped ball with a matching aura. Low graphics uses simpler camera motion and fewer particles instead of deforming the trees. All level, skin, progress and saved-preference behavior remains unchanged.

[Previous Style B menus](docs/style-b-menus.jpg) · [Previous Style B HUD and pause](docs/style-b-gameplay.jpg). These are source-based design illustrations using the existing game assets, not Android screenshots or recorded gameplay. Regenerate the current illustrations with `python scripts/render_fantasy_previews.py`; the previous Style B mockups remain reproducible with `python scripts/render_menu_previews.py`.

## Build

Open the project in Android Studio, sync Gradle and build the APK. You can also use the included GitHub Actions APK build workflow.

Made by Mire.
