# Privacy Policy — NOVA

NOVA is built on a strict **local-first privacy architecture**:

- **Zero mandatory cloud accounts**: No login, telemetry, analytics, or advertising SDKs.
- **Local storage only**: Reminders are stored locally in an on-device Room/SQLite database (`allowBackup="false"`).
- **No raw voice recording persistence**: Speech recognition is processed locally where supported by the OS and transcripts are never written to disk or uploaded to NOVA servers.
- **User-controlled listening**: Microphone access (`RECORD_AUDIO`) is only active during explicit tap-to-speak or when the user manually enables the Wake-Word foreground service (with a persistent OS indicator).
- **Data deletion**: Users can purge completed history or wipe all local preferences and reminder data from Settings.
