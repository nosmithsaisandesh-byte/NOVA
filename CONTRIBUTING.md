# Contributing to NOVA

NOVA (`NOSMITH.EXE | PROJECT 001`) has a strict scope: **capture reminders, schedule them, alert the user, and repeat alerts until the user explicitly completes the task.**

## Scope Rules

- **No feature creep**: NOVA is NOT a chatbot, general AI assistant, or multi-purpose productivity suite. Pull requests adding conversational AI, cloud accounts, or unrelated widgets will be rejected.
- **No fake functionality**: Every UI control must be backed by real persistence, real scheduling, or real system integration.
- **Design fidelity**: All UI must adhere to the Nosmith.exe design system (`#050505` Void Black, `#FF263D` Signal Red, `#850D20` Deep Red, `#171717` Graphite, `#F2F2F2` White, `#777777` Muted; sharp angular geometry, monospaced typography, high contrast).

## Development Workflow

1. Fork or branch from `main`.
2. Ensure all unit tests pass:
   ```bash
   ./gradlew testDebugUnitTest
   ```
3. Ensure Android lint and release/debug builds succeed:
   ```bash
   ./gradlew lintDebug assembleDebug
   ```
4. Never commit `local.properties`, keystores, secrets, or generated `build/` artifacts.
5. Write concise, imperative commit messages (e.g., `scheduler: prevent duplicate alarms via generation token`).
