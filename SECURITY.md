# Security & Privacy Policy — NOVA

## Core Privacy Guarantees

NOVA is engineered as a **local-first, zero-cloud** reminder and system assistant utility:

1. **Local SQLite Storage**: All reminders, schedules, and repeat states are stored locally on-device using Room/SQLite.
2. **No Mandatory Cloud Account**: NOVA does not require sign-in, telemetry, analytics, or external servers.
3. **No Conversation Logging**: NOVA does not maintain chat transcripts or conversational history.
4. **Local-First Voice Processing**:
   - Wake-word detection runs on-device via `AudioRecord` PCM energy + spectral/template verification when explicitly enabled by the user.
   - Speech recognition requests Android's on-device recognizer (`SpeechRecognizer.createOnDeviceSpeechRecognizer`) first, falling back to platform speech recognition only if unavailable on the device.
   - Microphone recordings are never uploaded, saved to disk, or transmitted over the network.
5. **Minimal Permissions**:
   - `RECORD_AUDIO`: Used strictly for user-initiated voice capture or user-enabled wake-word standby, with an explicit system/HUD microphone indicator.
   - `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`: Used exclusively for deterministic reminder pre-alerts, main alerts, and 2-minute repeat cycles.
   - `POST_NOTIFICATIONS` & `USE_FULL_SCREEN_INTENT`: Used to render high-priority reminder alerts.
   - `RECEIVE_BOOT_COMPLETED`: Used to reconcile and restore pending reminder alarms after device reboot.
   - `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MICROPHONE`: Used only when the user explicitly toggles wake-word standby ON.

## Reporting a Vulnerability

If you discover a security or privacy issue in NOVA, please open a private security advisory on GitHub at `https://github.com/nosmithsaisandesh-byte/NOVA/security/advisories` or contact the maintainer (`nosmithsaisandesh-byte`) before public disclosure.
