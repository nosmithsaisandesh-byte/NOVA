# NOVA Live Orb, Hold-to-Invoke, Motion System & Personalisation

This is an implementation specification for NOVA 1.1 Overdrive. Read it together with:
- `ANTIGRAVITY_NOVA_1_1_OVERDRIVE.md`
- `ANTIGRAVITY_NOVA_1_1_OVERDRIVE_ADDENDUM.md`
- `ANTIGRAVITY_NOVA_1_1_REVIEW_BLOCKERS.md`

Do not merge the PR or claim completion until the app builds, tests pass, and the behaviour is verified on the target Redmi device.

## Product direction

NOVA should feel like a living assistant, not a static settings app. Create a distinctive NOSmith-style visual language: true-black surfaces, controlled crimson light, precise typography, restrained metallic highlights, deep depth, and fluid transitions. The central assistant orb is NOVA's signature identity. It may take inspiration from the interaction clarity of Siri's orb, but its geometry, motion, palette, and visual treatment must be original.

## 1. Hold-to-invoke / power-button entry

The user wants a hold-to-trigger experience similar to invoking Siri.

- Investigate the Android-supported assistant invocation path first. On supported Android versions, implement NOVA as an eligible/default assistant using the appropriate platform role/assistant integration, so the system's configured power-button assistant gesture can invoke NOVA where the OS/device supports it.
- Do NOT claim an ordinary app can globally intercept or override the hardware power key. Android/OEM restrictions apply, and the exact long-press behaviour is system-controlled.
- If NOVA cannot become the system assistant or the Redmi/OEM does not route the power-button gesture to third-party assistants, provide honest fallbacks: a configurable in-app hold gesture, quick-settings tile, launcher shortcut, and/or supported assistant gesture. Explain the limitation in settings rather than silently pretending it works.
- Never interfere with emergency actions, power menu, lock-screen security, or accessibility.
- Add a first-run setup explanation and a clear “Set NOVA as default assistant” action only when supported. Do not force the user or bypass system consent.
- Preserve Android 11 compatibility; gate newer APIs and provide graceful fallback.

Acceptance: on a compatible device configured to route the system assistant gesture to NOVA, the supported hold gesture opens NOVA reliably. On unsupported configurations, a fallback works and settings accurately explain why.

## 2. Signature centre-screen Live Orb

Build a prominent centre-screen sphere/orb as the hero interaction, not a tiny mic icon.

Visual direction:
- Deep near-black core with a dimensional glass/liquid surface.
- NOS crimson as the default energy colour, with subtle inner light, rim light, controlled bloom, and layered depth.
- Organic but deliberate shape deformation; no generic rainbow Siri clone.
- Small restrained particles or energy filaments only when they add meaning and remain performant.
- Orb must be legible on small phone screens and accessible against the background.

State-driven animation:
1. Idle/ready: slow breathing, low amplitude, almost still.
2. Summoning: fast, elegant scale/opacity transition from a compact point into the full orb.
3. Listening: responsive to real microphone amplitude/RMS, with smooth smoothing/attack/release. Do not fake audio reactivity when mic data is unavailable.
4. Processing: tighter internal rotation/pulse or orbiting light, distinct from listening.
5. Speaking: audio amplitude drives gentle expansion and surface ripples.
6. Success: short confirmation pulse, then settle.
7. Error/permission denied: restrained warning pulse and clear accessible status text.
8. Dismiss: reverse transition with a quick controlled collapse/fade.

The orb must be wired into the actual dashboard and the invocation/voice flow. A standalone unused composable is not implementation.

## 3. NOS-style fake motion blur and fast displacement

Apply a consistent motion language across the entire app, especially orb summon/dismiss, screen transitions, cards, panels, and settings navigation.

Implement a performant “fake motion blur” effect:
- Use a small number of translucent offset after-images/ghost layers, directional alpha trails, scale/translation smear, and/or gradient streaks during fast movement.
- Animate these layers only during transitions; remove or disable them at rest.
- Use velocity-aware directional displacement: elements briefly lead in the movement direction, then settle with a spring/easing curve.
- Add subtle parallax/depth on major surfaces where it helps hierarchy.
- Use consistent motion tokens (durations, easing, blur/trail intensity, displacement distance) rather than random per-screen animations.
- Avoid expensive real-time blur on every frame. Prefer Compose-friendly transforms, alpha, clipping, and lightweight draw operations; profile before adding RenderEffect or large offscreen layers.
- Do not reduce text legibility, cause ghosting during typing, or animate critical controls in a way that delays input.
- Keep transitions smooth at 60 Hz on the target Redmi; avoid unnecessary recompositions, allocations, and animation loops while idle.
- Respect Android animator duration scale and provide a Reduce Motion option. When reduced motion is enabled, replace large displacement/blur with short fades.

Acceptance: transitions feel quick, smooth, and intentional; motion blur appears only during movement and does not create persistent visual smearing or measurable jank.

## 4. Make the whole app feel alive

Audit every main screen, not just the home orb:
- Dashboard: animated hero orb, live voice state, subtle ambient background movement.
- Reminder cards: clean enter/exit, completion feedback, gentle depth response.
- Navigation: fast shared motion language and clear selected state.
- Settings: animated section transitions, live preview for visual settings, immediate feedback.
- Empty/loading/error states: designed motion and clear messaging, not static placeholder blocks.
- Voice transcript: subtle line/word arrival, but never animate in a way that hurts readability.
- Use motion to communicate state, not decorate every pixel. Avoid constant moving backgrounds that drain battery.

## 5. Expanded customisation centre

Create a dedicated NOVA Personalisation / Appearance area with live preview and persistence. Include:

### Visual themes
- NOS Crimson (default)
- Obsidian / Monochrome
- Cyber Violet
- Ice Blue
- Toxic Green
- Amber
- User Custom

Each theme must update app-wide design tokens: primary/accent, secondary accent, surface, elevated surface, text contrast, orb energy, glow/trail tint, and state colours. Avoid hardcoded red values in individual screens.

### Custom controls
- Accent colour picker with custom colour selection.
- Orb style presets (Liquid Core, Plasma, Glass, Minimal Pulse) while preserving the same NOVA interaction states.
- Orb size/intensity and glow strength.
- Motion intensity: Subtle / Balanced / Expressive.
- Motion blur/trail strength: Off / Low / Medium / High.
- Animation speed: Relaxed / Standard / Fast.
- Ambient background: Off / Subtle / Dynamic.
- Haptics: Off / Subtle / Strong.
- Sound effects: Off / Minimal / Full.
- Reduce Motion and battery-friendly mode.
- Optional compact vs immersive voice layout.

Requirements:
- Show an actual live preview before applying; apply instantly when chosen.
- Persist all settings through app restarts.
- Provide Reset to NOVA defaults.
- Validate custom colours for contrast and preserve readable text.
- Battery saver / reduce motion must override costly effects sensibly.
- Settings must be real controls wired to state and persistence, not decorative mock toggles.

## 6. Architecture and quality

- Reuse the existing orb component if sound, but refactor as needed. Ensure the dashboard and voice state machine actually drive it.
- Centralise theme tokens and motion tokens.
- Keep audio amplitude, recognition, orb state, and visual animation separated cleanly.
- Avoid adding heavyweight animation dependencies unless justified.
- Add unit tests for preference persistence and state mapping; add UI tests where practical.
- Add a manual QA checklist for system assistant invocation, fallback gestures, orb states, theme persistence, motion settings, reduce motion, and battery-friendly behaviour.
- Capture screenshots or short recordings for idle/listening/processing/speaking and at least two themes.
- Run the project's actual Gradle test, lint, and debug/release assemble tasks. Fix failures; report exact commands and results. Do not report a test as passed if it was not run.
- Install and verify on the Redmi Note 13 Pro+ 5G if ADB/device access is available. If not, clearly state that device verification remains outstanding.

## Definition of done

- Supported power-button assistant invocation works through Android's legitimate assistant integration, or a clearly explained fallback is provided.
- The centre orb is visible and truly connected to live assistant state and audio amplitude.
- Summon/dismiss and screen transitions use the NOS motion language with lightweight fake motion blur and fast displacement.
- Main app screens have coherent, purposeful motion rather than a static feel.
- Themes and custom options are functional, previewable, persisted, and accessible.
- Tests/build are run and results documented.
- PR remains unmerged until build and device verification are confirmed.
