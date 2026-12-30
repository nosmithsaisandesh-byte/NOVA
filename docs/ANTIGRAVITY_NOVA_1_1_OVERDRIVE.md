# NOVA 1.1 // OVERDRIVE — Antigravity Engineering Directive

**Owner / identity:** NOSMITH.EXE  
**Project:** NOVA Android reminder assistant  
**Target branch:** `nova-1.1-overdrive`  
**Primary objective:** ship a reliable, tested Android reminder assistant. Do not stop at mockups, plans, or placeholder UI.

## Non-negotiable working rules

1. Work in this branch. Inspect the complete project before editing; preserve working features and existing Room data.
2. Implement the feature end-to-end: UI, persistence, runtime behavior, tests, documentation, version bump, debug/release builds.
3. Do not claim a fix is complete unless the relevant tests/build pass. Report exact commands, results, APK paths, and known limitations.
4. Keep the app local-first. No cloud dependency for core reminders, wake phrase settings, speech preferences, or snooze.
5. Maintain Android 8.0+ compatibility (minSdk 26), with special regression coverage for Android 11 / API 30. Guard every newer API by SDK level.
6. Do not add battery-heavy always-on microphone behavior without an explicit opt-in, visible foreground-service notification, and clear privacy explanation.
7. Never silently break Room migrations, alarm rescheduling, reboot recovery, or existing reminder records.

## P0 — Fix voice recognition and home voice entry

Audit `NovaSpeechEngine`, `MainActivity`, `NovaViewModel`, `WakeWordService`, and `WakeWordEngine`.

- Fix the home-screen voice button and overlay launch path, including permission denial/re-grant, activity recreation, rapid repeated taps, app background/foreground, recognizer-busy, and service restart.
- Keep every SpeechRecognizer call and listener lifecycle on the main thread. Make start/stop/reset/destroy idempotent. Do not leave `isSessionActive` stuck true after failures or a stop.
- Android 11 must use `SpeechRecognizer.createSpeechRecognizer(context)`; do not reference API-31-only on-device methods unless guarded by SDK checks. Standard recognizer should be the explicit fallback. Surface actionable errors instead of silently failing.
- Pass the selected recognition locale via `RecognizerIntent.EXTRA_LANGUAGE`; do not hardcode device locale once the user has selected a language. Use `EXTRA_LANGUAGE_PREFERENCE` where supported. Clearly distinguish unavailable language packs from microphone/recognizer errors.
- Add tests for state transitions and parser input; manually verify on API 30 and a current Android version.
- Do not claim true offline recognition unless the installed recognizer reports/actually supports it.

## P0 — Configurable assistant identity and custom wake call

Add persistent settings, independent of reminder content:

- **Assistant display name** (default: NOVA), editable by the user.
- **Wake phrase / wake call** (default: “Hey NOVA”), editable independently. Examples: “Hey Jarvis”, “Computer”, or a user-defined phrase.
- Validate and normalize whitespace/case; prevent blank values; provide reset-to-default.
- Use the chosen wake phrase consistently in voice UI, help text, parser, and wake-word matching. Keep a manual microphone button available regardless of wake-word setting.
- If wake phrase detection is implemented with a lightweight local model, make the model/threshold configurable and test false positives. Do not pretend a custom phrase works if the detector is only hard-coded to “Nova”.
- For continuous wake listening, require explicit opt-in, persistent foreground notification, microphone privacy indicator, and battery impact disclosure. If unsupported on a device, explain that and leave tap-to-talk working.

## P0 — Wake phrase must NEVER become reminder content

The assistant's name and wake phrase are invocation metadata, not task text.

- Strip the configured wake phrase only when it occurs as an invocation prefix (e.g. “Hey NOVA, remind me…”). Do not globally delete words that happen to match the assistant name from the middle of a legitimate task.
- Support variants such as “Hey Nova”, “Okay Nova”, punctuation, spacing, and configured custom wake phrases.
- If the transcript is only the wake phrase, return a wake-only state and keep listening / prompt for a command; do not create a reminder.
- Add parser tests for default NOVA and custom wake phrases, including punctuation and case variations.
- A reminder such as “Remind me to ask Nova about the project at 6” must preserve “Nova” as task content because it is not the invocation prefix.

## P0 — Fix reminder intent extraction and duplicate/repeated speech

Audit `VoiceCommandParser`, `NovaIntelligenceEngine`, `NovaOnnxNluEngine.buildPerspectiveTexts`, `NovaAnnouncer`, and the alert service.

Required examples and expected behavior:

| Spoken input | Stored reminder title | Spoken confirmation |
|---|---|---|
| “Hey Nova, remind me to call Amma at 7 PM” | “Call Amma” | “I’ll remind you to call Amma at 7 PM.” |
| “Remind my grandmother I love her at 6” | “Tell my grandmother I love her” (or ask a short clarification if intent is genuinely ambiguous) | One natural confirmation, not a literal “Reminder: remind…” |
| “Remind me to tell my grandmother I love her at 6” | “Tell my grandmother I love her” | “I’ll remind you to tell your grandmother you love her at 6.” |
| “Remind me about Nova at 5” | “Nova” / preserve the task meaning | A single confirmation |

- Distinguish the *reminder command* from the *task instruction*. Do not store command prefixes such as “remind me”, “set a reminder”, “please remind me” as part of the task title.
- For “remind my grandmother I love her”, understand the intended action as a reminder for the user to tell their grandmother they love her. If the parser cannot infer this confidently, ask a concise clarification instead of storing awkward text.
- Do not mechanically replace every “my” with “your” in the stored title. Keep a canonical user-perspective task title in the database; generate assistant-perspective wording only at speech-render time.
- Alarm announcement must be generated once from the canonical task title. Avoid nested prefixes such as “Reminder. Reminder…”, “Reminder: tell… Reminder: tell…”, or repeating the same title twice.
- Inspect all call sites and callbacks for duplicate TTS invocations. One alert event should produce one announcement per configured repeat cycle. Repeated alert cycles are intentional only when the user's repeat setting says so.
- Use stable utterance IDs and guard against duplicate callbacks / repeated receiver delivery. Do not suppress legitimate future repeat cycles.
- Add unit tests for imperative normalization, first/second-person perspective, wake-word removal, and duplicate announcement formatting.

## P1 — Snooze / “Remind me later”

- Add a clear “REMIND ME LATER” action to the active reminder alert.
- Offer only 5, 10, 15, 20, 25, and 30 minutes. Default selection: 10 minutes.
- Persist snooze state safely. Cancel the currently scheduled repeat alarm before scheduling one snoozed occurrence. Prevent duplicate PendingIntents/alarms.
- Keep the original reminder record and original task title. Snooze must not mark it completed or create a second reminder row.
- After snooze fires, resume the configured repeat behavior without multiplying alarms.
- Handle reboot, process death, timezone/time changes, and exact-alarm permission behavior. If exact alarms are unavailable, show a truthful status and use the best permitted fallback.
- Add repository/scheduler tests proving one active snoozed alarm and no duplicate reminders.

## P1 — NOVA voice orb and reactive UI

Replace/upgrade the home voice affordance with a distinct NOSMITH.EXE-styled orb, not a generic assistant clone.

- True black background, signal red, restrained metallic/graphite accents, angular N identity, compact technical typography.
- States: standby (slow breathing), listening (reactive to microphone RMS), processing (segmented rotating rings), speaking (reactive pulse), error (brief red glitch then recover).
- Keep animations smooth but battery-aware; respect reduced-motion setting and accessibility/reduced animation preferences.
- The orb must reflect actual engine state. Never animate “listening” while the recognizer is idle or failed.
- Maintain accessible labels, touch target, manual start/stop, and screen-reader descriptions.

## P1 — Multilingual recognition and TTS

Add a persistent language selector:

- System default / Auto
- English (India)
- తెలుగు (Telugu, India)
- हिन्दी (Hindi, India)

Requirements:
- Recognition locale and TTS locale must follow the selected language independently if necessary.
- Telugu is a first-class priority: test Telugu speech recognition, Telugu reminder parsing for common time phrases, and Telugu TTS voice availability.
- If a Telugu recognizer or TTS voice is not installed/supported, explain how to install the language data and offer a graceful fallback. Never silently read Telugu text with an unrelated English voice.
- Preserve mixed Telugu-English (Tanglish) input where supported; do not translate task content unless the user asks.
- Add localized UI strings for the language controls and voice status.

## P1 — Sound and haptics

Expand the existing synthesized SFX engine with distinct, short, non-fatiguing cues for activation, listening, processing, command recognized, success, snooze, reminder start, repeat, completion, cancellation, and error.

- Avoid overlapping SFX and TTS; stop/cancel stale effects on state changes.
- Respect sound toggle, volume, alarm stream, and haptics preferences.
- Do not use loud or startling sounds for routine UI interactions. Keep reminder alarm audibility configurable.

## P2 — QA, versioning, and delivery

- Add unit tests for all parser examples above and tests for reminder scheduling / snooze invariants.
- Run: `./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease`.
- Fix all new compile errors, test failures, and lint issues. Do not hide failures with broad suppressions.
- Bump versionCode/versionName for the next release (suggested 1.1.0, versionCode incremented from the current value).
- Update README with feature list, permissions, Android 11 notes, language pack limitations, privacy behavior, and known limitations.
- Provide a concise release report: changed files, test/build outcomes, API 30 test evidence, current-device test evidence if available, APK locations, and anything still blocked.

## Acceptance checklist

- [ ] Home voice button reliably starts and stops recognition.
- [ ] Android 11/API 30 uses only supported APIs and passes regression checks.
- [ ] Assistant display name is editable and persists after restart.
- [ ] Custom wake phrase is editable and actually used by the detector/parser.
- [ ] Invocation name never leaks into the stored reminder task.
- [ ] “Remind my grandmother I love her” becomes a natural task or asks clarification.
- [ ] Alarm announcement speaks once per alert cycle, with no duplicated “Reminder” prefix or repeated task phrase.
- [ ] Snooze offers 5–30 minutes in 5-minute increments and does not duplicate reminders/alarms.
- [ ] Telugu and English selection controls recognition and TTS, with honest language-pack fallback.
- [ ] Orb reflects real voice states and microphone RMS.
- [ ] SFX and haptics are distinct, configurable, and never mask speech.
- [ ] Unit tests, lint, debug build, and release build pass.

**Antigravity: implement the working product, not just this checklist. Start by reproducing the home voice failure and the grandmother reminder parsing/announcement bug. Fix those before visual polish.**
