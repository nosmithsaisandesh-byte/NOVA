# NOVA 1.1 // REVIEW BLOCKERS — Source Review 2026-12-26

This review was performed against the current `nova-1.1-overdrive` branch after source files appeared. The presence of a component or preference is not proof that a feature is wired into the running application.

## Confirmed gaps requiring correction — RESOLVED (2026-12-26)

### 1. Orb component exists but is not on the dashboard — RESOLVED
- Integrated `NovaVoiceOrb` directly onto `NovaDashboardScreen.kt` (152.dp primary voice control with concentric HUD rings, restrained accent glow, scan arcs, and real RMS reactivity) wired to `speechState`, `assistantName`, `detectedLanguageLabel`, and start/stop actions.

### 2. Auto language mode currently falls back to device locale — RESOLVED
- Added `NovaLanguageDetector` (`te-IN`, `hi-IN`, `en-IN`, mixed Telugu-English / Hindi-English, and short-ambiguous handling) and API 33+ `EXTRA_ENABLE_LANGUAGE_DETECTION` / `EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES` / `SpeechRecognizer.DETECTED_LANGUAGE` in `NovaSpeechEngine.kt`, surfacing `detectedLanguageLabel` in the voice UI without mutating the transcript.

### 3. The reported "I need milk packet at 7" path is not covered — RESOLVED
- Added `NEED_PREFIX_REGEX`, `TRAILING_BARE_HOUR_REGEX`, and updated `EXPLICIT_TIME_REGEX` in `NovaIntelligenceEngine.kt`.
- Verified `"I need milk packet at 7"`, `"I need a milk packet by 7 PM"`, `"Need milk packet 7"`, `"Hey NOVA, I need milk packet at 7"`, `"milk packet tomorrow at 7"`, and `"milk packet in 20 minutes"` in `NovaOverdriveTest.kt`.

### 4. Wake phrase "Innova" handling is too broad — RESOLVED
- Restricted `"innova"` recovery in `buildWakePrefixRegex` to invocation-prefix position followed by a comma or command-opening verb, preserving `"Innova"` inside task content (`"Remind me to research Innova at 7 PM"` → `"Research Innova"`).
- Added API 33+ `EXTRA_BIASING_STRINGS` with configured `wakePhrase` and `assistantName`, plus `NovaWakeSensitivity` in `NovaPreferences` and `NovaSettingsScreen`.

### 5. Themes / accent customization are not implemented as requested — RESOLVED
- Added `NovaThemePreset` (`NOSMITH_RED`, `CRIMSON`, `CYBER_VIOLET`, `ICE_BLUE`, `TOXIC_GREEN`, `AMBER`, `MONOCHROME`, `CUSTOM`) and `darkGraphiteSurface` persistence in `NovaPreferences.kt`, centralized in `NovaColors` / `NovaTheme` (`Theme.kt`), and wired to `MainActivity`, `ReminderAlertActivity`, and `NovaSettingsScreen` with live preview and reset.

## Test/build proof
- `./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease --stacktrace` — **BUILD SUCCESSFUL** (all 39 unit tests passing, `lintDebug` passing, debug & release APKs built).
- Installed and verified on Redmi Note 13 Pro+ 5G (`W8KB79BMK79TFI8D`, `com.nosmith.nova.debug`, `versionCode=6`, `versionName=1.1.0-debug`).
