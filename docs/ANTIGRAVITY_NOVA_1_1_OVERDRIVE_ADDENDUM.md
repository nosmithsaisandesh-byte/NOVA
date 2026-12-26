# NOVA 1.1 // OVERDRIVE — Follow-up Acceptance Addendum

This addendum extends the main Antigravity directive. Treat these as release-blocking requirements.

## P0: The missing circular voice animation

The current build does not contain the requested circular voice animation. Implement it in the actual home screen, not a Figma/mockup-only screen or a separate unused composable.

- A large, unmistakable circular voice orb is the primary home voice control.
- Give it concentric rings, a luminous core, subtle scan arcs and a restrained signal-red glow.
- Animate standby, listening, processing, speaking and error as distinct states.
- Listening animation must respond to actual microphone amplitude/RMS, not random decorative movement.
- The orb itself must start/stop voice capture. Add clear state text and accessibility semantics.
- Verify it appears on the real dashboard at common phone sizes and after process recreation.

## P0: Time extraction must not ask for a time already spoken

Reproduce this exact case:

Input: "I need milk packet at 7."
Expected: create a reminder with task "Get milk packet" and time 7:00, using the app's configured locale/time conventions. If AM/PM is genuinely ambiguous, ask only "7 AM or 7 PM?" Do not ask "When?" because a time was supplied.

Support:
- "milk packet at 7"
- "need a milk packet by 7"
- "remind me milk packet 7"
- "milk packet at 7 pm"
- "milk packet tomorrow at 7"
- "milk packet in 20 minutes"

Parser requirements:
- Detect time expressions before deciding that time is missing.
- Normalize colloquial task fragments into short imperative titles without changing meaning.
- Distinguish clock times, relative durations, dates, and weekdays.
- Never invent AM/PM. If the context/device setting resolves it, use that; otherwise ask a narrow AM/PM clarification.
- Add parameterized tests for 1–12, AM/PM, tomorrow, weekdays, relative durations, punctuation and mixed-language phrases.
- A failed parse must show the transcript and ask a targeted question. Do not silently discard recognized time entities.

## P0: Automatic language detection must actually detect language

The current Auto mode is not reliably identifying the spoken language. Implement a real language strategy, not a label that simply passes the system default locale.

- In Auto mode, use supported recognizer language detection / language-switching extras only when the recognizer reports support. Query available recognition details where possible.
- For engines without reliable language identification, use a transparent fallback strategy: detect script/language from the recognized transcript using robust local language identification, then optionally retry recognition in likely supported locales.
- Support Telugu script, Hindi/Devanagari, English, and mixed Telugu-English / Hindi-English where available.
- Do not pretend a short English phrase uniquely identifies a user's preferred language. Keep Auto and explicit language choices separate.
- Show the detected language in the voice UI so the user can see what NOVA heard.
- Preserve the original transcript and task wording. Do not auto-translate.
- Add tests with Telugu, Hindi, English, and mixed-language transcripts, including short ambiguous utterances.
- Gracefully handle unavailable language packs and recognizer providers.

## P0: Wake phrase robustness — "Hey NOVA", not "Innova"

The speech recognizer sometimes hears "Hey NOVA" as "Innova". Fix wake phrase recognition without destructive global text replacement.

- Add configured wake phrase as a speech-context hint via `RecognizerIntent.EXTRA_BIASING_STRINGS` where supported, and use any provider-supported phrase biasing safely.
- Normalize punctuation, spacing, case and common ASR variants around the wake phrase. Include "hey nova", "hey, nova", "okay nova", and the common fused transcription "innova" ONLY when it occurs as the utterance's invocation prefix and confidence/context supports it.
- Never rewrite "Innova" inside a genuine reminder task or normal sentence.
- Prefer a dedicated wake-word detector for continuous wake mode rather than relying on full sentence ASR to recognize the wake phrase. Keep tap-to-talk as reliable fallback.
- If confidence is low, do not create a reminder. Ask the user to repeat the wake phrase or tap the orb.
- Add regression tests: "Hey Nova, remind me..." invokes NOVA and strips only the prefix; "remind me to research Innova" preserves Innova as task content.
- Add an optional wake sensitivity setting with safe defaults, and avoid excessive false activations.

## P1: Actual themes and dynamic color customization

Add a real Themes / Appearance section in Settings, persist preferences and apply immediately across the entire app.

- Presets: NOSMITH Red (default), Crimson, Cyber Violet, Ice Blue, Toxic Green, Amber, Monochrome.
- Let users customize accent color using a color picker or a well-designed preset palette.
- Theme controls accent, orb glow, active controls, progress indicators, selection states, waveform, charts and relevant surfaces. Maintain readable contrast.
- Keep the base background true black by default, with an optional dark graphite surface mode.
- Add a live preview and reset-to-default. Persist across app restart.
- Do not hardcode red in individual screens; route colors through a central Material 3 theme/token system.
- Respect Android system font scaling, contrast and accessibility.

## Required verification before calling this done

- Capture screenshots of the actual home dashboard showing the orb in standby and listening states.
- Demonstrate the "milk packet at 7" case creating the reminder without asking "When?".
- Demonstrate Auto language detection on English, Telugu and Hindi utterances and show the detected locale.
- Demonstrate "Hey NOVA" invocation and ensure "Innova" as task text is preserved.
- Demonstrate theme switching and persistence after force-stop/relaunch.
- Run unit tests, lint, debug build and release build.
- Push source code and test changes to this branch and update the existing PR. A documentation-only commit is not a completed app update.
