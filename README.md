# Bounce Ball (Android)

An Android game project written in Kotlin with a custom Canvas renderer.

## Build the APK

### GitHub Actions
Upload the project to a GitHub repository, open **Actions**, run **Build APK**, then download the `bounce-ball-apk` artifact.

### Android Studio
Open the project folder, wait for Gradle sync, then choose **Build > Build APK(s)**.

### Command line
With Android SDK and Gradle 8.7 installed, run:

```text
gradle assembleDebug
```

## Editing levels

Level maps are in `app/src/main/java/com/mire/bounce/Levels.kt` as 12-row text grids:

- `#`: solid ground
- `/`: ramp rising from left to right
- `\`: ramp falling from left to right
- `^`: ground spike
- `~`: water gap
- `x`: lethal pit
- `o`: ring
- `b`: spring
- `C`: checkpoint
- `S`: start
- `G`: goal

Place water and pit gaps in low, flat valleys. Spikes and safe markers should sit directly above supporting terrain.
