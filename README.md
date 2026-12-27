# Cmee

Cmee is a location-based Android game that turns real-world exploration into a capture-point challenge. Players explore a Google Maps view, move toward generated points, and earn points by reaching them with their device's GPS location.

The app is written in Java for Android. Its application ID and namespace are `be.javerage.cmee`.

## Features

- Map-based gameplay with randomly generated capture points around the starting location.
- GPS-based capture detection and location-accuracy checks.
- Configurable game settings, including the radius and number of capture points.
- Save and resume an unfinished game on the same device.
- Score tracking, high scores, and Google Play Games integration for achievements and leaderboards.

## Getting started

### Prerequisites

- Android Studio with Android SDK Platform 37 and Build Tools 37.0.0.
- JDK 21. The Gradle daemon configuration specifies JetBrains JDK 21.
- A Google Maps Platform API key with the Maps SDK for Android enabled.
- An Android device or emulator with Google Play services and location support.

### Configure the project

1. Open the project root in Android Studio and allow Gradle to sync.
2. Create or update `local.properties` in the project root with your Android SDK path and Maps keys.

   ```properties
   sdk.dir=/path/to/android/sdk
   MAPS_API_KEY_DEBUG=your_debug_maps_api_key
   MAPS_API_KEY=your_release_maps_api_key
   ```

3. Restrict each key in Google Cloud to the Android application package and the corresponding signing certificate SHA-1 fingerprint. Use the debug key for local debug builds.
4. Run the `app` configuration on a device or emulator. Grant location permission when prompted.

Keep `local.properties` and signing credentials out of version control. Google Play Games features require a matching Play Games Services configuration and a registered signing certificate.

## Build and test

From the project root on Windows

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
```

On macOS or Linux, use `./gradlew` with the same tasks. The debug APK is written under `app/build/outputs/apk/debug/`.

## Project structure

| Path | Purpose |
| --- | --- |
| `app/src/main/java/be/javerage/cmee/` | Activities, game logic, state persistence and service integration |
| `app/src/main/java/be/javerage/cmee/Maps/` | Map-related helper code |
| `app/src/main/res/` | Android layouts, strings, styles and other resources |
| `app/src/main/AndroidManifest.xml` | App components, permissions and service configuration |
| `app/src/test/` | JVM unit tests |
| `gradle/wrapper/` | Gradle wrapper configuration |

Core game rules live in `GameController`, session data in `GameState`, and local session persistence in `GameStateStorage`.

## Requirements and services

The minimum supported Android version is Android 6.0 (API 23). Maps, location, Google Play Games and advertising integrations use Google services. Internet access is needed for online services, and precise location improves capture detection.
