# NOVA 1.1 // REVIEW BLOCKERS — Source Review 2026-12-26

This review was performed against the current `nova-1.1-overdrive` branch after source files appeared. The presence of a component or preference is not proof that a feature is wired into the running application.

## Confirmed gaps requiring correction

### 1. Orb component exists but is not on the dashboard
- `NovaVoiceOrb.kt` exists and draws a circular orb with standby/listening/processing/speaking/error states.
- The current `NovaDashboardScreen.kt` does not reference or render `NovaVoiceOrb`.
- Therefore the user's complaint that the circular animation is missing is valid.
- Integrate the orb into the actual dashboard's primary voice area. Wire it to the actual speech state, assistant name, start/stop actions and real microphone RMS. Remove/replace the old primary voice affordance so the orb is unmistakable. Verify on a real screen, not only by compiling the composable.

### 2. Auto language mode currently falls back to device locale
- `NovaLanguage.AUTO.tag` is null.
- `NovaSpeechEngine` currently computes `effectiveLang = languageTag ?: Locale.getDefault().toLanguageTag()`.
- This is a system-locale fallback, not automatic spoken-language identification.
- Implement recognizer-supported language detection when available, and a clearly defined transcript-language fallback for Telugu script, Devanagari, and Latin English. Show detected language. Do not label system-locale fallback as detection. Preserve original task text. Keep explicit language selection deterministic.

### 3. The reported "I need milk packet at 7" path is not covered
- Existing explicit time regex recognizes `at 7`, but the command-prefix regex does not explicitly recognize the user's natural opening `I need <task>`.
- Add an intent route for `I need <task> at <time>` that does not interpret it as a missing-time request.
- Add exact tests for:
  - `I need milk packet at 7`
  - `I need a milk packet by 7 PM`
  - `Need milk packet 7`
  - `Hey NOVA, I need milk packet at 7`
- Expected canonical title: `Get milk packet` (or another natural equivalent consistently chosen by the product).
- Expected: a parsed time and no generic "When?" prompt. If AM/PM cannot be inferred safely, ask only "7 AM or 7 PM?".
- Inspect the downstream command router too: a valid parsed `scheduledTime` must not be overwritten by a later missing-time check.

### 4. Wake phrase "Innova" handling is too broad
- The current parser alias list includes `innova` in a regex alongside the assistant name.
- Keep that alias only as a prefix invocation recovery when it is clearly a wake phrase, not a general content substitution.
- Add tests for "Hey Nova, ..." and "Remind me to research Innova at 7 PM" preserving Innova.

### 5. Themes / accent customization are not implemented as requested
- The current settings screen uses static `NovaColors` throughout; no persisted theme palette or central dynamic accent selection is wired into the app.
- Implement the actual theme feature, not merely theme-related words or color usage.
- Add persisted presets: NOSMITH Red, Crimson, Cyber Violet, Ice Blue, Toxic Green, Amber, Monochrome.
- Add a user-selectable accent color, live preview, reset, and immediate application across dashboard, orb, settings, active controls, waveform, progress and alert UI.
- Centralize dynamic colors in the app theme/token system. Avoid screen-level hardcoded red. Verify selection survives process death/relaunch.

## Test/build proof required
- Add the tests above to the existing suite.
- Run `./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease`.
- If no CI workflow exists, configure one or provide actual local build logs. A green PR badge must not be implied without a completed workflow.
- Capture screenshots proving the orb is visible on the actual dashboard in standby and listening states, and each theme is actually applied.
- Provide an end-to-end recording or reproducible test transcript for the milk packet request and Auto language detection.
- Update this review document with resolved status only after each blocker is actually verified.

**Do not merge while any confirmed gap above remains.**
