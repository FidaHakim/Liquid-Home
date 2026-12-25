# Contributing to Liquid Home

Thank you for your interest in contributing to **Liquid Home**! Whether you are fixing an OEM lock-screen quirk, refining clock depth rendering, improving notification/media compatibility, or reducing RAM and battery usage, your contributions are appreciated.

## Before You Start

- **Proposals First:** For substantial new features, architectural changes, or major UI redesigns, please open a GitHub issue to discuss your proposal before writing code.
- **Direct Fixes:** Bug fixes, unit tests, OEM compatibility tweaks (e.g., ColorOS, One UI, HyperOS, XOS), performance improvements, and documentation updates can be submitted directly via a pull request.
- **Branching Workflow:** Branch off `main` using a descriptive branch name (e.g., `fix/media-session-rebind` or `perf/wallpaper-rgb565-cache`).

## Development Environment

To build and test the Android project locally, you will need:

- **JDK:** Java 17 or higher (Eclipse Temurin 17 recommended)
- **Android SDK:** `compileSdk 37` and `targetSdk 37` (`minSdk 24`)
- **Build System:** Bundled Gradle Wrapper (`./gradlew`)

## Building & Testing

Run these checks from the repository root before submitting a pull request:

```bash
# Compile the debug APK
./gradlew assembleDebug

# Run all JVM and Robolectric tests
./gradlew :app:testDebugUnitTest
```

## Coding & UI Standards

- **Kotlin & Jetpack Compose:** Use Material Design 3 components, centralized theming (`Theme.kt`), and `StateFlow` / `ViewModel` state management.
- **Performance & Battery:** Prefer downsampled `RGB_565` bitmaps, bounded `LruCache` instances, draw-phase `graphicsLayer` updates, and lifecycle-gated listeners/animations.
- **Accessibility & Testing:** Ensure interactive controls reserve at least `48.dp` touch targets, provide meaningful `contentDescription` values, and attach `Modifier.testTag("snake_case_name")` to primary interactive controls.
- **No Mock Fallbacks:** Use real Android system APIs and handle missing permissions or unsupported hardware gracefully.
- **Secrets & Privacy:** Never commit `.env` files, keystores, or hardcoded API keys. Follow `.env.example` conventions for any configuration placeholders.
