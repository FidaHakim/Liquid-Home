<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" width="112" alt="Liquid Home app icon" />

# Liquid Home

**A modern, lightweight Android Liquid Glass lock screen studio featuring custom stretchable clocks, on-device depth effects, live music & notification capsules, system widgets, and minimal background RAM & battery usage.**

[![Developer](https://img.shields.io/badge/Developer-FidaHakim-7F52FF?style=for-the-badge&logo=github&logoColor=white)](https://github.com/FidaHakim)
[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024%2B)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](app/build.gradle.kts)
[![Target SDK](https://img.shields.io/badge/Target%20SDK-37-2E7D32?style=for-the-badge)](app/build.gradle.kts)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](gradle/libs.versions.toml)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20M3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](app/build.gradle.kts)
[![License](https://img.shields.io/badge/License-GPL--3.0-blue?style=for-the-badge)](LICENSE)

[About](#about-the-app) · [Features](#core-features) · [Tech Stack](#tech-stack) · [Project Structure](#project-structure) · [Building](#building-from-source) · [Contributing](CONTRIBUTING.md) · [Security](SECURITY.md)

</div>

---

## Developer

Developed with care by **[FidaHakim](https://github.com/FidaHakim)**. Contributions, bug reports, and OEM compatibility feedback are always welcome!

---

## About the App

**Liquid Home** (`com.sufer.liquidhome`) is a native Android lock screen customization app built with **Kotlin** and **Jetpack Compose (Material 3)**. It brings optical liquid-glass typography, crisp high-resolution wallpapers, live media controls, notifications, and real Android system widgets to your lock screen — engineered specifically for ultra-low background RAM usage and minimal battery drain.

---

## Core Features

### 1. Liquid Glass Lock Screen & Typography Studio
- **Optical Glass & Solid Clocks**: Choose between real wallpaper-refracting glass clocks and crisp solid styles with adjustable opacity, clarity, weight, tilt, and double-color gradients.
- **Multiple Clock Layouts**: Supports centered hero, stacked, compact, and left-aligned split clocks with free 2D drag positioning and expandable customization borders.
- **Multi-Script Numerals & Date Styles**: Customize numeral scripts and date header formatting directly inside the editor.
- **Curated Theme Gallery & Custom Photos**: Includes 15 high-resolution preset themes plus full support for importing photos (JPEG, PNG, WebP, HEIC/HEIF, AVIF) via the zero-permission Android Photo Picker.

### 2. Optional Depth Effect & 3D Spatial Parallax
- **On-Device Depth Masking**: Generates feathered foreground subject masks locally on-device with no cloud upload required (disabled by default across themes for clean first impressions).
- **Battery-Safe 3D Parallax**: Uses batched gravity/accelerometer readings gated strictly to the resumed foreground state, pauses automatically in Power Saver mode, and updates exclusively in the GPU draw phase with zero Compose recompositions.

### 3. Live Music Player, Mini Capsule & Notifications
- **Real MediaSession Integration**: Displays live track title, artist, album art, seek bar, playback controls, and the active source music app icon directly on the lock screen.
- **Interactive Mini Capsule**: Smoothly morphs between the minimized song menu and live notifications between the flashlight and camera shortcuts with swipe gestures and circular concentric icons.
- **Reliable Notification Listener**: Uses `NotificationListenerService` with automatic rebind recovery and debounced updates to catch notifications across music, messaging, and system apps without polling.

### 4. Real Device Controls, Widgets & Lock Experience
- **Hosted Android System Widgets**: Discover and pin real installed app widgets via `AppWidgetHost` alongside built-in quick tiles (battery, calendar, alarm, network, audio, storage, calculator, camera).
- **Hardware Shortcuts & Unlock Flow**: Real camera torch control, camera launch, biometric/passcode unlock integration, and a post-unlock relaunch guard.
- **Double-Tap to Screen Off**: Optional Accessibility Service (`ScreenOffAccessibilityService`) lets you double-tap an empty area of the lock screen to turn the screen off while keeping fingerprint and face unlock ready.
- **Hide from Home Screen**: Toggle launcher icon visibility anytime from settings while reopening effortlessly from the lock screen or service notification.

### 5. Minimum RAM & Battery Architecture
- **Downsampled `RGB_565` Imaging**: Loads wallpapers, preview cards, and theme thumbnails using appropriately sized `RGB_565` hardware bitmaps instead of full-resolution `ARGB_8888` buffers.
- **Bounded & Self-Trimming Caches**: Uses strict `LruCache` limits for notification icons, labels, and refraction backdrops, automatically trimming or clearing caches on `onStop()` and `onTrimMemory()`.
- **Screen-Off Idle Pause**: Stops telemetry broadcasts, `StatFs` storage checks, system widget listening, and equalizer animations whenever the screen turns off, the app is backgrounded, or Power Saver mode is enabled.
- **Self-Stopping Service**: `LockScreenService` shuts itself down immediately when the lock-screen overlay is disabled.

---

## Tech Stack

| Component | Technology |
| :--- | :--- |
| **Language & Concurrency** | Kotlin 2.4, Kotlin Coroutines, `StateFlow`, MVVM |
| **User Interface** | Jetpack Compose (BOM `2026.06.01`), Material Design 3, Edge-to-Edge |
| **Image Loading & Rendering** | Coil Compose (`2.7.0`), `RGB_565` Hardware Bitmaps, Custom Graphics & Shaders |
| **System Integrations** | `NotificationListenerService`, `MediaSessionManager`, `AppWidgetHost`, `AccessibilityService`, `BiometricPrompt`, `CameraManager` |
| **Persistence** | Jetpack DataStore Preferences (`1.1.7`), App-Private Wallpaper & Mask Storage |
| **Testing Suite** | JUnit 4 (`4.13.2`), Robolectric (`4.16.1`), Coroutines Test |

---

## Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt              # Edge-to-edge host, lock-state receivers, lifecycle & memory trimming
├── data/                        # DataStore repository, state mirror, wallpaper store & depth mask generator
├── model/                       # Immutable UI state, clock styles, widgets & theme preset models
├── system/                      # LockScreenService, notification/media hub, parallax sensor, telemetry, widgets & screen-off service
├── ui/
│   ├── components/              # Optical Liquid Glass chrome, clocks, music card, mini capsule & sheets
│   ├── screens/                 # CollectionsScreen, CreateThemeScreen & LockScreenView
│   └── theme/                   # Material 3 colors, typography & shapes
└── viewmodel/                   # LockScreenViewModel managing state, permissions & lifecycle-gated telemetry
```

---

## Building from Source

### Prerequisites
- **JDK**: Java 17 or higher (Eclipse Temurin 17 recommended)
- **Android SDK**: `compileSdk 37` / `targetSdk 37` (`minSdk 24`)
- **Gradle**: Bundled Gradle wrapper (`./gradlew`)

### Build Commands

```bash
# Clone repository
git clone https://github.com/FidaHakim/Liquid-Home.git
cd Liquid-Home

# Compile debug APK
./gradlew assembleDebug

# Run JVM & Robolectric unit tests
./gradlew :app:testDebugUnitTest
```

> **Note:** No proprietary API keys are required to build or run **Liquid Home**.

---

## Contributing

Contributions, bug reports, and OEM compatibility improvements are warmly welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.

## Security

To report a security issue or vulnerability privately, please review [SECURITY.md](SECURITY.md).

## License

This project is licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE) for details.
