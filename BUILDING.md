# Building & Testing NOVA

## Prerequisites

- **JDK 21** (Temurin / OpenJDK 21)
- **Android SDK** with:
  - `platforms;android-36`
  - `build-tools;36.0.0`
  - `platform-tools` (`adb`)
- For X280 Linux Companion: **Rust** (`cargo`) or **Python 3.11+**

## Build Android App

```bash
# Set SDK path if not using local.properties
export ANDROID_HOME="$HOME/Android/Sdk"

# Run unit tests
./gradlew testDebugUnitTest

# Run Android Lint
./gradlew lintDebug

# Build Debug APK
./gradlew assembleDebug

# Build Release APK (unsigned unless signing config is provided)
./gradlew assembleRelease
```

## Install on Redmi Note 13 Pro+ 5G (via ADB)

```bash
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Post-Install Setup on HyperOS 3

1. Grant **Notifications**, **Microphone**, and **Alarms & reminders** permissions when prompted.
2. Set **NOVA** as Default Digital Assistant: *Settings -> Apps -> Default apps -> Digital assistant app -> NOVA*.
3. Enable **Autostart** and set **Battery saver** to *No restrictions* for NOVA in HyperOS App Info to ensure 2-minute repeats and reboot recovery are never throttled.
