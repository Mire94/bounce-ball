# Bounce Ball (Android)

Nokia-Bounce-style platformer. 3 lives, 8 levels, spikes, water, springs, rings.
Controls: LEFT / RIGHT buttons bottom-left, JUMP button bottom-right (hold = high jump, tap = short hop).

## Get the APK

### Option A: GitHub (no installs)
1. Create a new GitHub repo and upload this whole folder (keep the `.github` folder).
2. Open the repo's **Actions** tab, run **Build APK** (it also runs on every push).
3. When it finishes, download the `bounce-ball-apk` artifact, unzip it, and install `app-debug.apk` on your phone.

### Option B: Android Studio
Open this folder, wait for Gradle sync, then **Build > Build APK(s)**.
APK ends up in `app/build/outputs/apk/debug/app-debug.apk`.

### Option C: command line
With the Android SDK and Gradle 8.7 installed: `gradle assembleDebug`

Allow "install unknown apps" on the phone when installing a sideloaded APK.

## Editing levels
Levels live in `app/src/main/java/com/mire/bounce/Levels.kt` as text grids:
`#` solid, `^` spike, `v` ceiling spike, `~` water, `o` ring, `b` spring, `S` start, `G` goal.
