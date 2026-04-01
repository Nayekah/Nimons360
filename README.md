# Nimons360-NGS

Android application built with Kotlin, Jetpack Compose, and Material 3 adaptive navigation.

## Overview

This repository contains a single-module Android app (`:app`) named `Nimons360-NGS`.

The current app includes:
- A `MainActivity` entry point
- A Compose-based UI
- Adaptive navigation using `NavigationSuiteScaffold`
- Three placeholder destinations: `Home`, `Favorites`, and `Profile`

## Tech Stack

- Kotlin `2.0.21`
- Android Gradle Plugin `8.13.2`
- Gradle `8.13`
- Jetpack Compose with Compose BOM `2024.09.00`
- Material 3
- Material 3 Adaptive Navigation Suite
- Minimum SDK `24`
- Target SDK `36`
- Compile SDK `36`
- Java compatibility `11`

## Project Structure

```text
.
├── app/
│   ├── src/main/
│   │   ├── java/com/example/nayakaghanasubrata/
│   │   ├── res/
│   │   └── AndroidManifest.xml
│   └── build.gradle.kts
├── gradle/
├── build.gradle.kts
├── settings.gradle.kts
└── gradlew
```

## Getting Started

### Prerequisites

- Android Studio with Android SDK installed
- JDK 11 or newer

### Run in Android Studio

1. Open the project root in Android Studio.
2. Let Gradle sync complete.
3. Run the `app` configuration on an emulator or Android device.

### Run from the command line

```bash
./gradlew assembleDebug
```

To install on a connected device or running emulator:

```bash
./gradlew installDebug
```

## Testing

Run local unit tests:

```bash
./gradlew testDebugUnitTest
```

Run instrumentation tests:

```bash
./gradlew connectedDebugAndroidTest
```

## Current Status

The app is currently a starter Compose project with basic adaptive navigation scaffolding and placeholder screen content (`Hello Android!`). It is a foundation for further feature development rather than a finished product.
