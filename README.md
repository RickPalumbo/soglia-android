# Soglia 2.0 — Privacy-First Android Focus & Wellness App

[![CI](https://github.com/RickPalumbo/soglia-android/actions/workflows/ci.yml/badge.svg)](https://github.com/RickPalumbo/soglia-android/actions/workflows/ci.yml)
[![Platform](https://img.shields.io/badge/Android-API%2026--36-10B981?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-6366F1?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-06B6D4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Architecture](https://img.shields.io/badge/Architecture-Clean%20%2B%20MVVM-F59E0B?style=flat-square)](#architecture)
[![Privacy](https://img.shields.io/badge/Network-0%20INTERNET%20perm-10B981?style=flat-square)](#privacy--security-posture)

**Soglia** (*Italian for "threshold"*) is a native, **100% local, zero-backend** Android anti-distraction and mindful wellness app inspired by Opal and ScreenZen. It has **no login, no cloud sync, no analytics SDK, no paywall, and does not even declare the `INTERNET` permission.**

> *UI localization:* User-facing strings are written in natural **Italian** in `res/values/strings.xml` (ready for i18n), while all source code, architecture, comments, and unit tests are in clean **English**.

---

## Key Features (v2.0)

- **Unified Live Focus Timer & Orbital Hero (`FocusOrbHero`):** Single animated Compose `Canvas` hero tracking **both manual/Pomodoro sessions and active recurring schedules** (including overnight ranges like `23:00 → 07:30`), displaying live elapsed time, remaining countdown, orbiting progress dot, ambient aurora glow, and escalating Italian encouragement messages (*Starting → Flowing → Deep Flow → Master*).
- **One-Tap Presets & Beginner-Friendly UX:** Instant `15m Pausa`, `25m Pomodoro`, `45m Focus`, or custom sheet right below the orb; searchable app pickers with cached real app icons (`AppIconAvatar`) and human-readable category labels instead of raw package names; `±15m` and `±1h` schedule steppers.
- **Gentle Wellness Reminders (`WellnessScreen`):** Local hydration (*Water*), *20-20-20 Eye Rest*, *Posture*, *Breathing*, and custom reminders with quiet hours (`22:00 – 08:00`), optional focus-only gating, daily completion counters, and 1-tap **"Fatto"** actions.
- **3 Escalating Protection Levels:**
  - *Light (Mindful Pause):* 8-second breathing ring + intent check + 5-min unlock.
  - *Standard (Friction):* 30-second countdown + confirmation phrase (or 5-second press-and-hold).
  - *Hard Mode (Deep Focus):* Immutable session & overlapping rule lock until completion, optional pre-configured **Emergency Passes** (0–2 passes, 20s wait, 5 min each).
- **Calm Blocking Screen + Brain Dump:** Displays the blocked app icon, breathing ring, live countdown, *"Torna al focus"* CTA, and a 1-line **Brain Dump** capture box storing urges locally for post-session review.
- **Local Analytics & Transparency:** Deterministic **Focus Score (0–100)** with full formula breakdown, reclaimed minutes, daily streak, animated top apps list, and a native Compose `Canvas` 7-day bar chart.
- **System Integrations:** Quick Settings Tile (`TileService`), Home Widget (**Jetpack Glance**), optional **Do Not Disturb** integration, optional **Device Admin** anti-uninstall protection, and optional ADB-granted **Grayscale Mode**.

---

## Architecture

Clean Architecture with unidirectional MVVM (`ui` → `viewmodel` → `domain` → `data`):

```mermaid
flowchart TD
    UI["Jetpack Compose UI (Navigation 3 + Material 3)"] --> VM["ViewModels (StateFlow)"]
    VM --> UC["Domain Use Cases"]
    UC --> ENG["Pure Kotlin Engine\n(RuleEvaluator, FocusScoreCalculator,\nModularContentFilter, WellnessReminderCalculator)"]
    VM --> REPO["Repositories\n(Focus, Wellness, BrainDump, Analytics)"]
    SVC["SogliaAccessibilityService\n(Event-Driven Interceptor)"] --> SM["BlockingStateMachine"]
    SM --> ENG
    SM --> REPO
    REPO --> DB["Room DB v2\n(Explicit MIGRATION_1_2)"]
    REPO --> DS["DataStore Preferences"]
    REPO --> SYS["System Controllers\n(UsageStatsManager, AlarmManager, DND, Grayscale)"]
    RCV["BroadcastReceivers & WorkManager\n(Boot, Time/TZ, Session Expiry, Wellness)"] --> REPO
```

### Blocking Engine State Machine

```mermaid
flowchart LR
    EV["Window Event\n(STATE/WINDOWS_CHANGED)"] --> WL{"System Whitelist\nor Always-Allowed?"}
    WL -- Yes --> ALLOW["Allow"]
    WL -- No --> EVAL["RuleEvaluator.evaluate()"]
    EVAL --> PRIO["Conflict Resolution:\nMax Severity + Furthest End"]
    PRIO --> UNLOCK{"Valid TempUnlock?"}
    UNLOCK -- "Emergency Pass\nor non-HARD override" --> ALLOW
    UNLOCK -- "No / HARD active" --> BLOCK["Fallback Overlay Mask\n+ BlockOverlayActivity\n+ Home action for PiP"]
```

---

## Tech Stack

| Layer | Technologies |
| --- | --- |
| **Language & Async** | Kotlin `2.4.21`, Coroutines & Flow `1.11.0`, Kotlinx Serialization `1.13.0` |
| **UI & Motion** | Jetpack Compose (BOM `2026.06.01`), Material 3 `1.4.0`, custom `SogliaMotion` spring physics, Compose `Canvas`, Edge-to-Edge |
| **Navigation** | Jetpack Navigation 3 (`1.2.2`, `@Serializable NavKey` + `NavDisplay`) |
| **DI** | Hilt `2.61` + `androidx.hilt:hilt-work:1.3.0` |
| **Persistence** | Room `2.8.5` (schema export + `MIGRATION_1_2`), DataStore Preferences `1.3.0` |
| **Background & System** | `AccessibilityService`, `UsageStatsManager`, `AlarmManager`, `WorkManager` `2.12.0`, `TileService`, `DeviceAdminReceiver` |
| **Widgets** | Jetpack Glance `1.2.0` |
| **Build & Test** | AGP `9.5.3` (built-in Kotlin), Gradle `9.6.0`, KSP `2.3.16`, JUnit 4, Coroutines Test, Turbine |
| **SDK Targets** | `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36` |

---

## Engineering Decisions & Edge Cases (Interview Highlights)

1. **Battery-Conscious Event-Driven Accessibility:** The default XML config subscribes only to `TYPE_WINDOW_STATE_CHANGED` and `TYPE_WINDOWS_CHANGED` (`notificationTimeout="150"`). `TYPE_WINDOW_CONTENT_CHANGED` is added **dynamically at runtime via `setServiceInfo`** *only* when optional Shorts/Reels, browser domain blocking, or Hard Mode Settings Guard are active.
2. **Monotonic Clock Anti-Tampering:** Every active session anchors both `endEpochMs` and `startElapsedRealtimeMs`. Advancing the system wall clock does **not** terminate an active Hard Mode session prematurely while the device has not rebooted; post-reboot reconciliation safely falls back to persisted wall-clock boundaries via `BOOT_COMPLETED`.
3. **DST-Safe Overnight Schedules:** Same-day and midnight-spanning schedules (`23:00 → 07:30`) evaluate start/end bounds using `ZonedDateTime` (checking both today's bitmask and yesterday's bitmask after midnight), avoiding naive millisecond arithmetic bugs across Daylight Saving Time transitions.
4. **Unified Active State Engine:** `RuleEvaluator.computeUnifiedActiveBlock()` merges active manual sessions, Pomodoro phases, and active recurring schedules into one single source of truth — solving the common flaw where scheduled blocks fail to display a live timer or encouragement state.
5. **Defensive Modular Content Inspection:** Optional YouTube Shorts, Instagram Reels, and browser URL bar inspection are isolated inside `runCatching`, throttled (`350ms`), and strictly bounded by max depth/node count so third-party UI updates can never crash the core blocker.
6. **Zero-Polling Analytics:** `UsageStatsManager` is queried lazily with a 60-second in-memory cache (never on a 1-second loop), only when a `TIME_LIMIT` rule covers the foreground app or when the user opens Analytics.
7. **Graceful Alarm Fallbacks & Room Migration:** `AlarmScheduler` checks `canScheduleExactAlarms()` on API 31+ and falls back to `setAndAllowWhileIdle`. v2.0 introduces `MIGRATION_1_2` cleanly without destructive fallbacks.
8. **Hard-Mode Resilience & Safety Net:** System whitelist permanently excludes dialers/emergency, `SystemUI`, active IME, default launcher, and Soglia itself. Optional *Hard Mode Settings Guard* blocks *App Info*, *Accessibility*, and *Date & Time* during Hard Mode only.

---

## Automatic Updates (GitHub Releases + Obtainium)

Soglia keeps **zero `INTERNET` permission** inside the app. Play-Store-style updates are handled cleanly via signed **GitHub Releases** + [**Obtainium**](https://github.com/ImranR98/Obtainium):

1. Install **Obtainium** once on your Android device.
2. Tap **Add App**, paste `https://github.com/RickPalumbo/soglia-android`, and tap **Add**.
3. Obtainium automatically checks for new releases, notifies you when an update is published, and installs the consistently signed APK in-place without losing data.

> **Publishing a new release (maintainer workflow):**
> Bump `versionCode` and `versionName` in `app/build.gradle.kts`, commit, then push a `v*` tag:
> ```bash
> git tag -a v2.0.1 -m "Release Soglia 2.0.1"
> git push origin v2.0.1
> ```
> GitHub Actions (`.github/workflows/release.yml`) automatically runs JVM unit tests, decodes the encrypted release keystore from repository secrets, builds `soglia-v2.0.1.apk`, and publishes the GitHub Release.

> *Note:* Moving once from a locally debug-signed APK to the release-signed APK requires a one-time uninstall; all subsequent updates from `v2.0.0` onward preserve data automatically.

---

## Build, Install & Test

```powershell
# Run JVM unit tests (pure Kotlin engines: rules, scores, content filters, wellness)
.\gradlew.bat testDebugUnitTest --no-daemon

# Build debug APK
.\gradlew.bat assembleDebug --no-daemon

# Install via ADB
adb install -r app\build\outputs\apk\debug\app-debug.apk

# Optional: grant WRITE_SECURE_SETTINGS for Focus Grayscale mode
adb shell pm grant com.soglia.app android.permission.WRITE_SECURE_SETTINGS
```

### Unlocking "Restricted Settings" (Android 13–16+ Sideload)
When installing the debug APK manually, Android disables the Accessibility toggle by default:
1. Open **Settings → Apps → Soglia**.
2. Tap the **⋮** menu (top right) → **Allow restricted settings** and authenticate.
3. Return to Soglia → **Permissions & Privacy** → accept the prominent disclosure → enable **Soglia — Protezione Focus**.

---

## Play Store Compliance Notes
- Do **not** set `android:isAccessibilityTool="true"` (Soglia is a digital wellbeing / self-control tool, not an assistive disability tool).
- Retain the prominent disclosure dialog (already shown in Onboarding and `PermissionsScreen`) explaining exact local-only Accessibility usage.
- Data Safety Form: zero data collected or shared (no `INTERNET` permission).
- Consider stripping `WRITE_SECURE_SETTINGS` from a Play Store release flavor if optional ADB grayscale is excluded.

---

## Author
Built by **Rick Palumbo** ([@RickPalumbo](https://github.com/RickPalumbo)).
