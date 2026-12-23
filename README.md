# Breakthrough

**Smart Silent Mode & Notification Digest for Android** *(Merged with QuietHours)*

Breakthrough sits between silent and loud. It keeps your phone quiet during Focus, Sleep, or Meeting blocks—while letting urgent calls (VIPs, repeat callers) and urgent notifications (OTPs, emergencies) break through, and summarizing everything else into a calm digest when you're ready.

## Core Capabilities (v1)
- **VIP Breakthrough:** Chosen contacts always ring/notify, even in Focus mode.
- **Repeat-Call Breakthrough:** Repeated calls from the same number within a configurable window (e.g., 2 calls in 3 minutes) ring through.
- **Urgent Keyword Breakthrough:** Notifications matching urgent keywords (`OTP`, `emergency`, `delivery`, etc.) break through immediately.
- **QuietHours Digest:** Non-urgent notifications are silently intercepted and delivered as a grouped summary at scheduled break times or when Focus ends.
- **Schedule, Calendar & Manual Modes:** One-tap Focus, Sleep, or Meeting modes with auto-return, plus schedule/calendar automation.
- **Breakthrough & Digest Log:** Transparent history of what broke through (and why) vs. what was silenced.

## Tech Stack
- **Language & UI:** Kotlin + Jetpack Compose (Material 3)
- **Storage:** Room + Preferences DataStore (100% offline, no server, no account)
- **Background & Scheduling:** `CallScreeningService`, `NotificationListenerService`, `NotificationManager` (DND), `AlarmManager`, `WorkManager`

## Agent Division of Labor
- **Wabi:** Product specs, <2-min onboarding & micro-copy, 5-screen UX, user interview script, Play Store listing.
- **Instinct:** Competitor audit, Play Store policy & OEM risk check, India distribution strategy, pricing critique.
- **Antigravity:** Architecture, Kotlin/Compose implementation, unit tests, APK builds, GitHub sync.

See [SPEC.md](SPEC.md) for the working specification.
