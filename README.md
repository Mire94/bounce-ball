# Bounce Ball 1.3 — redesigned campaign

Native Android game written in Kotlin with a custom Canvas renderer.
This update preserves the original menus, controls, audio, package name
(`com.mire.bounce`), unlock settings, score and checkpoint system.

## What's new

- All 30 levels have new, individually authored layouts with six existing themes.
  They are deliberately more compact (32–103 tiles wide) to make each encounter distinct.
- Connected sloping hills, valleys, stepped ascents and descents.
- Water-filled holes and dark pits with real gaps in the ground.
- Floor spikes, isolated and grouped for progressively timed jumps.
- Automatic springs that launch at full height even if the Jump button is released.
- Thin floating ledges: jump through from underneath and land on their top.
- Staggered high/low and low/high floating ledges, longer spring crossings, and high goals.
- A checkpoint in every course.
- Updated ramp and wall collision; ramps are traversable in both directions.

Levels 1–10 introduce the mechanics; 11–20 mix terrain with longer
crossings; 21–30 combine multiple hazards, springs and platform sequences.
The final course is **Grand Traverse**.

## How to play the new levels

Roll onto a spring; it automatically sends the ball upward. Steer right while airborne
to land on a floating deck. Some decks require a normal jump to the next deck.
Hold Jump for maximum ordinary jump height; releasing Jump gives a shorter jump.
Water and dark pits are lethal. Slow down before spikes or gaps and time your jump.
To try any level without unlocking each one, turn on **All levels: Unlocked** in Settings.

## Build the APK

### Android Studio
Extract the ZIP, open the enclosed `BounceBall` folder (the folder containing
`settings.gradle.kts`), let the project sync, then select **Build > Build APK(s)**.
The project uses JDK 17 and Android SDK 34.
The debug APK will be in `app/build/outputs/apk/debug/app-debug.apk`.

### GitHub Actions
Upload the project, including its `.github` directory, to a GitHub repository.
Open **Actions**, run **Build APK**, and download the `bounce-ball-apk` artifact.

### Command line
With Android SDK 34 and Gradle 8.7 installed, run:

```text
gradle assembleDebug
```

No Gradle wrapper or compiled APK is included (the original source archive did not
contain a wrapper).

## Editing levels

Level maps live in `app/src/main/java/com/mire/bounce/Levels.kt` as
rectangular 12-row text grids. Map names and the original six theme indices
are defined there as well.

| Tile | Meaning |
|---|---|
| space | Empty air |
| `#` | Solid ground |
| `/` | Ramp rising left to right |
| `\\` | Ramp falling left to right (escaped in Kotlin strings) |
| `=` | One-way floating deck |
| `^` | Ground spike |
| `v` | Ceiling spike |
| `~` | Lethal water |
| `x` | Lethal pit |
| `o` | Optional score ring |
| `b` | Automatic spring |
| `C` | Checkpoint |
| `S` | Start |
| `G` | Goal |

Use diagonal tiles with ground beneath them to make connected slopes. Position
spikes, springs and checkpoints on supporting tiles. Make water and pit tiles below
the gap between banks rather than on top of ordinary walkable ground. A spring
normally reaches decks 3–5 tiles above the launch surface. Keep the map rows the
same width and include exactly one start, checkpoint and goal.

## Validation

The Android SDK and Gradle were unavailable in the editing environment, so no APK
was built or device/emulator playtest performed. The project includes an independent
headless model of the Kotlin movement and tile collision logic, not a substitute for
running the actual Android app.

With Python 3:
```text
python tests/validate_levels.py
```

With Python 3 and a C++17 compiler (g++), run:
```text
python tests/validate_levels.py --routes
```

The latter checks a route from each start and checkpoint to the goal. It also checks
rolling both ways over ramps, death in water and from floor spikes, and completing
the first spring course without pressing Jump. All 60 routes and 5 smoke checks
passed in the headless model. Detailed results are in `tests/route_results.txt`.

Recommended Android smoke test: launch Levels 1 and 4, check touchscreen controls,
slide both directions over slopes, roll onto the spring without Jump, and verify the
ball lands on the high floating deck. Then test Level 20 and Level 30 for staggered
platforms, checkpoint respawns, pause/resume, and completing the course.
