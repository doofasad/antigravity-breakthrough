# Breakthrough — Working Specification

> Single source of truth for **Wabi** (Product/UX), **Instinct** (Validation/Policy/Growth), and **Antigravity** (Engineering).

---

## 1. Product Summary
- **One-liner:** Smart silent mode that silences noise, lets urgent calls & OTPs break through, and summarizes the rest into a calm digest.
- **Monetization:** Free (core rules, 5 VIP contacts, basic digest) | Pro ₹149 one-time (unlimited rules/VIPs, calendar/location automation, custom keywords, >7-day history).

## 2. Core Rules & Engine Behavior
1. **VIP Breakthrough:** Calls and notifications from starred contacts bypass Focus mode.
2. **Repeat-Call Breakthrough:** Same normalized number calling $\ge 2$ times within $X$ minutes (default: 3 min) lifts DND temporarily so the call rings through, then restores DND on call end.
3. **Urgent Keyword Breakthrough:** Incoming notifications containing user-defined keywords (`OTP`, `emergency`, `urgent`) are allowed through immediately.
4. **QuietHours Digest:** Non-urgent notifications during Focus are canceled (`NotificationListenerService.cancelNotification`) and stored in `Room`, then delivered as a grouped summary notification when Focus ends or at scheduled break intervals.
5. **Manual & Automated Modes:** 1-tap Focus / Sleep / Meeting (timed auto-return), plus time-based schedules and `CalendarContract` event triggers.

## 3. First Version Screens (5 Screens)
1. **Home:** Active mode, next scheduled/auto change, quick stats (silenced vs. breakthroughs).
2. **Rules:** Plain on/off switches with 1 primary setting each (VIP, Repeat-Call, Keywords, Digest, Schedule/Calendar).
3. **VIP Picker:** Contacts list with star toggle.
4. **Digest & Log:** Grouped missed notifications + Call/Notification breakthrough history with matched rule.
5. **Permissions & Battery Health:** DND access, Call Screening role, Notification Listener, Battery Optimization ("Unrestricted") + OEM tips.

---

## 4. Open Inputs Needed from Agents

### From Instinct (Market, Policy & Risk Audit)
- [ ] Play Store policy check on `CallScreeningService`, `NotificationListenerService`, `READ_CONTACTS`, and `READ_CALENDAR` declarations.
- [ ] Competitor gap check vs. Samsung Modes & Routines, Pixel Rules, and top Play Store DND apps in India.
- [ ] India distribution plan for first 500 users + ₹149 pricing sanity check.

### From Wabi (UX, Copy & Validation)
- [ ] <2-minute onboarding flow & plain-language permission explanations.
- [ ] Detailed screen states & edge-case micro-copy for the 5 screens.
- [ ] 15–20 user interview script + Play Store listing copy.

### From Antigravity (Engineering)
- [ ] Scaffold Kotlin + Jetpack Compose + Room project.
- [ ] Implement `FocusModeManager` DND state machine + unit tests.
- [ ] Implement `CallScreeningService` + `NotificationListenerService` + Digest delivery.
- [ ] Build 5-screen UI + OEM battery health checks + debug APK.
