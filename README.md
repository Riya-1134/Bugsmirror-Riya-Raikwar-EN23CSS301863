# Device Risk Checker (Android_Riya_Raikwar)

An Android library (`riskchecker`) that checks a phone for security risks, and a small sample
app (`samplehost`) that uses it.

## How to run

Needs JDK 17 or newer and the Android SDK (platform 36). Android Studio installs both.

Easiest on a new Windows PC: run the setup script. It finds the Android SDK, writes
`local.properties` and builds both modules.

```
setup.bat
```

Or build both modules yourself (Windows):

```
gradlew.bat assembleDebug
```

Build both modules (macOS / Linux):

```
./gradlew assembleDebug
```

Outputs:

- Library AAR: `riskchecker/build/outputs/aar/riskchecker-debug.aar`
- Sample app APK: `samplehost/build/outputs/apk/debug/samplehost-debug.apk`

Install the sample app on a connected phone or emulator:

```
gradlew.bat :samplehost:installDebug
```

Run the unit tests:

```
gradlew.bat :riskchecker:testDebugUnitTest
```

Or open the folder in Android Studio, wait for the Gradle sync, pick `samplehost` and press Run.

## Project structure

- `settings.gradle.kts` - names the project and lists the two modules.
- `build.gradle.kts` - plugin versions (Android Gradle Plugin, Kotlin) shared by both modules.
- `gradle.properties` - Gradle settings (AndroidX on, memory for the build).
- `gradlew`, `gradlew.bat`, `gradle/wrapper/` - the Gradle wrapper, so no separate Gradle install is needed.
- `setup.bat` - one-step setup on a new Windows PC: finds the SDK, writes `local.properties`, builds.
- `github-upload.bat` - commits the project and pushes it to a (private) GitHub repository.
- `riskchecker/` - the library module. Builds the AAR. No screens.
  - `build.gradle.kts` - library build settings (minSdk 26, compileSdk 36).
  - `consumer-rules.pro` - keep rules so the library still works when the host app uses R8.
  - `src/main/AndroidManifest.xml` - the `<queries>` block that lets the library see other apps.
  - `src/main/java/com/example/riskchecker/RiskChecker.kt` - public class: `scan`, `getAppsByPermissions`, `openAppSettings`, and every check.
  - `.../Models.kt` - data classes (`RiskReport`, `Finding`, `AppInfo`, `PermissionResult`), `toJson()`, severity and id constants.
  - `.../PermissionMapper.kt` - turns friendly names ("Camera") into Android permissions.
  - `.../ScoreCalculator.kt` - the score formula.
  - `src/test/.../PermissionMapperTest.kt` - unit tests for the friendly-name mapping.
  - `src/test/.../ScoreCalculatorTest.kt` - unit tests for the score formula.
- `samplehost/` - the app module. All UI is here.
  - `build.gradle.kts` - app build settings (minSdk 26, targetSdk 36) and the dependency on `:riskchecker`.
  - `src/main/AndroidManifest.xml` - only declares the one activity. Nothing for the library.
  - `src/main/java/com/example/androidriyaraikwar/MainActivity.kt` - the screen: Scan button, score, findings, search box, results.
  - `.../AppAdapter.kt` - RecyclerView adapter for the list of matching apps.
  - `src/main/res/layout/activity_main.xml` - layout of the screen.
  - `src/main/res/layout/item_finding.xml` - layout of one finding row.
  - `src/main/res/layout/item_app.xml` - layout of one app row.
  - `src/main/res/values/` - strings, theme and padding size.
  - `src/main/res/drawable/ic_launcher.xml` - app icon.

Flow:

1. **Scan**: `MainActivity` calls `RiskChecker.scan { report -> ... }`. The library runs each
   check on a background thread, builds a `RiskReport`, and posts it back to the main thread.
   The activity shows the score and one coloured row per finding.
2. **Search**: `MainActivity` splits the text by commas and calls
   `getAppsByPermissions(labels)` on its own background thread. `PermissionMapper` turns the
   names into permissions, the library goes through the installed apps and returns the ones
   that request any of them. The activity shows the apps and the "Not recognised" message.
3. **Tap an app**: the adapter calls `openAppSettings(packageName)`, which opens App info.

## What works and what does not

Works:

- Part A: search by friendly name or full permission name, case and spaces ignored, unknown names returned in `unknownLabels`.
- Part B: all five checks, `CHECK_FAILED` per failed check, score formula, `toJson()` with the exact keys.
- R1 to R8 (no `QUERY_ALL_PACKAGES`, host manifest has nothing for the library, nothing thrown into the host app, scan on a background thread with callback on the main thread).
- Bonus: unit tests, `consumer-rules.pro`, granted vs requested shown per matched name, rooted and emulator checks (LOW).

Does not work / not done:

- Bonus "start a scan automatically with a ContentProvider" is not implemented.
- Apps with no launcher icon and no accessibility service are not visible on Android 11+ (see Question 1).
- TODO (Riya): note here anything you see misbehaving when you test on your phone.

## How AI helped

- Tools I used: Claude Code (Claude desktop app).
- Two prompts I used (paste them as you typed them):
  1. `build the project on this pc and i will run it on another` (with the question paper PDF attached)
  2. `one small change add raikwar as surname after riya`
- One thing the AI got wrong, and how I found and fixed it: TODO (Riya) - fill this in honestly after you build, test and read the code.
- One part I wrote or changed myself without AI: TODO (Riya) - fill this in after you make your own change.

## Questions

1. **Which apps can your library NOT see on Android 11 and newer, and why?**
   Android 11 added package visibility: an app only sees other apps it declares in `<queries>`.
   My library declares two intents: apps with a launcher icon (MAIN + LAUNCHER) and apps with
   an accessibility service. So it cannot see apps that have neither, for example background
   services, plug-ins, some pre-installed system components, and apps that hide their launcher
   icon. Seeing everything would need `QUERY_ALL_PACKAGES`, which the task does not allow.

2. **Which of your checks could give a false alarm on a normal person's phone? Why?**
   - `OVERLAY_APPS`: many normal apps (chat bubbles, caller ID apps, screen recorders) request
     `SYSTEM_ALERT_WINDOW`. The check looks at "requested", not "granted and used badly".
   - `ACCESSIBILITY_APPS`: password managers and screen readers that the user installed from
     the store are real accessibility tools, not attacks.
   - `DEVELOPER_OPTIONS_ON` / `USB_DEBUGGING_ON`: always on for developers and testers.
   - `EMULATOR` and `DEVICE_ROOTED` (bonus): guesses based on build names and file paths.

3. **If one check throws an exception, what happens in your code? Point to the lines.**
   Every check is called through `runCheck(...)` in
   `riskchecker/src/main/java/com/example/riskchecker/RiskChecker.kt`, lines 111-126. The
   `try` on line 112 runs the check; the `catch` on line 115 adds one `CHECK_FAILED` (LOW)
   finding whose details name the check that failed. The loop of calls on lines 90-97 then
   carries on with the next check, so the scan still finishes and the host app never sees the
   exception.

## Video

TODO (Riya): paste the link to your screen recording here.
