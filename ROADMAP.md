# Pratinitya — Project Handoff & Roadmap

> **Single Source of Truth for New Chats (Linux or Windows):** Read this file first when starting a fresh conversation. It contains the full architecture baseline, build & emulator setup, every locked UI/UX guardrail, commercial/IP hygiene status, Play Store v1.0 launch checklist, and post-launch v1.1/v2 roadmap.

---

## 1. Current Baseline (v1.0 Feature-Complete — Commit `e147e33` on `origin/master`)
- **App Identity**: **Pratinitya** (Play Store title: **`Pratinitya: To-Do & Planner`**, launcher label: `Pratinitya`)
- **Package / Application ID**: `com.suhaas.pratinitya`
- **GitHub Repo**: `https://github.com/SuhaasN7/Pratinitya` (`origin/master`)
- **Stack**: Kotlin 2.1, Jetpack Compose + Material 3, Jetpack Glance 1.1.1, Room (schema `v8`, exported `app/schemas/com.suhaas.pratinitya.data.local.PratinityaDatabase/{3..8}.json`), Hilt 2.55, `minSdk = 26`, `targetSdk/compileSdk = 35`, AGP `8.13.2`, Gradle `9.4.1`.
- **Database & Prefs**: `pratinitya_db`, `pratinitya_preferences`.
- **Tests**: **92 / 92** unit tests passing (`testDebugUnitTest`), plus `assembleDebug`, `assembleRelease` (R8 minified), and `lintVitalRelease` passing with **0 warnings**.
- **Commercial / IP Hygiene (100% Verified)**:
  - Zero legacy/trademark words anywhere in `app/src/`, `app/build.gradle.kts`, `app/schemas/`, `settings.gradle.kts`, or compiled APK.
  - All sound cues (`PcmSoundSynthesizer.kt`) are 100% original pure Kotlin PCM math (zero bundled audio assets).
  - All icons (`PratinityaIcons.kt`) are original custom vector paths.
  - Bundled `google_sans_*.ttf` fonts are licensed under **SIL OFL 1.1**; all production dependencies are **Apache 2.0**; credited in Settings → **Open Source Licenses**.
- **Completed Features & Polish**:
  - **3-Stage Composer**: FAB → keyboard-synced Mini Floating Card (with Voice-to-Task mic + rapid-fire `+ Next`) → Full Task Details (unified for New & Edit). New tasks append to the **bottom** of lists (`sortOrder ASC, createdAt ASC`).
  - **Offline NLP & Live Autocomplete**: `TaskNaturalLanguageParser` supports dates, times (preserving pre-selected future dates on time-only input), deadlines, recurrence, reminders, priorities, `@Area/Project`, and `#tags`, plus floating `@` / `#` autocomplete cards (`ComposerTokenAutocomplete`).
  - **Typography & Icons**: Custom soft-rounded `PratinityaIcons` + offline-bundled **Google Sans**: **Bold (700)** screen titles, **SemiBold (600)** section/sheet headers, **Medium (500)** task titles/sidebar/timestamps, **Regular (400)** notes & hints.
  - **Organization**: Start/End date & time, Deadline date & time, Custom Reminder date & time, Recurrence (`Fixed Schedule` respecting `Start of Week` and catching up overdue daily tasks to **Today** without skipping today, plus `After Completion`), Subtasks, Attachments, **Projects** (10-color + emoji picker, Headings with continuous flat-stream drag-and-drop, Complete/Reopen archiving into Logbook), **Areas** (colorless, emoji-only, collapsible in the side drawer with persisted state), and **Tags** (colorless `#tag` pills, dedicated **Manage Tags** screen).
  - **Overnight-Reliable Reminders & Notifications**: `AlarmManager.setExactAndAllowWhileIdle` + `PARTIAL_WAKE_LOCK` + cold-start fallback in `ReminderReceiver` (works reliably on Google Pixel with default **Optimized** battery!), atomic `claimReminderIfUntriggered`, auto-dismissing notifications from the shade when completed/deleted/canceled/rescheduled in-app or via widget, snooze preservation across edits, `BootReceiver` recovery (12h catch-up cap), and Settings status rows for **Notifications** & **Exact Reminders**.
  - **Focus Timer**: Foreground service (`specialUse` FGS) + Daily Focus Stats in Logbook & Timer, ascending `5m · 15m · 25m · Custom (1–180m)` presets, fixed-height sheet with smooth Watch-Slide switch between **Ring** and theme-adaptive 3D **Split-Flap (Flip Clock)** (`Google Sans` + `tnum`), singing-bowl chime + 1-tap `Start 5m Break` / `Back to Focus`, background completion alerts. Tapping the clock icon on a task row opens the timer in **Ready** state (never auto-starts).
  - **Today `List ↔ Timeline` & Overdue Review**: Watch-Slide toggle between time-sorted **List** view and **Timeline** view (Minimal Pulse Spine, live `Up Now · Focus Xm` card, horizontal Now line, free-time gap `+ Plan` pills, collapsible `Unscheduled` tray, `‹ Today ›` day switcher + DatePicker) + Overdue Review banner & triage sheet.
  - **Gestures & Drag-and-Drop**: Smooth continuous flat-stream drag-and-drop across Project Headings, Drawer Areas/Projects (with `StandaloneDivider` and top-Area guard), and Upcoming Dates; custom strictly-left-only swipe-to-delete (RTL-aware) + passive slow right-swipe drawer opener with peak pull-back cancel.
  - **Bulk Multi-Select**: Trailing selection circle on the right (`SelectionCircleIndicator`), bulk **`When`** menu (`Today / Tomorrow / Someday / Pick Date…`), Assign Area/Project, Priority, and Delete with Undo.
  - **Home Screen Widgets (Jetpack Glance)**: Interactive **Today Checklist** widget (live checkboxes, Quick `+` deep link, task tap) and **Daily Focus & Streak** widget.
  - **Hybrid Onboarding & Big Display Size Support**: Slide 1 (Welcome) → Slide 2 (slow Add → Tick → Delete animation) → live in-app spotlights on Today (`List | Timeline`) & open Menu Drawer (`Inbox..Logbook`, `Areas & Projects`), plus just-in-time Focus Timer mini-guide. All tutorial/guide action buttons are pinned outside scrollable bodies with zero-recomposition subtle scrollbars (`ScrollbarModifiers.kt`).
  - **Settings & Offline Backup**: Theme, Sound & Haptics picker, Notifications & Exact Reminders status, 12h/24h, Start of Week, Compact Rows, Default Screen, NLP default, Confirm Delete, Focus Timer length, Guides, Open Source Licenses, and transactional local JSON Backup & Restore.

---

## 2. Environment & Workflow Rules
- **Windows Setup (current dev machine — Windows 11):**
  - `JAVA_HOME=C:\Program Files\Android\Android Studio\jbr` (Gradle daemon uses JDK 21 automatically via `gradle/gradle-daemon-jvm.properties`)
  - `ANDROID_HOME=C:\Users\saisu\AppData\Local\Android\Sdk`
  - AVD: `Pixel_9_Pro` (Android 15 / API 35, Windows Hypervisor Platform / WHPX enabled)
  - Project path: `D:\Android App Development\Pratinitya`
  - Exclude the project directory and `%USERPROFILE%\.gradle` from Windows Defender real-time scanning for fast builds.
  - Run Gradle with `.\gradlew.bat testDebugUnitTest assembleDebug --no-configuration-cache` (add `"-Djava.net.preferIPv4Stack=true"` — quoted in PowerShell — if IPv6 hangs).
  - `%USERPROFILE%\.android\debug.keystore` migrated from Linux so Windows-built debug APKs update your phone in-place.
  - Dismiss Android Studio's AGP 9 Upgrade Assistant during v1.0 feature freeze (keep pinned at AGP `8.13.2`, Gradle `9.4.1`, Kotlin `2.1.0`).
- **Linux Setup (previous dev laptop — Linux Mint, 16 GB RAM, RTX 3060, `/dev/kvm`):**
  - `JAVA_HOME=/home/sai/Apps/android-studio/jbr`
  - `ANDROID_HOME=/home/sai/Android/Sdk`
  - AVD: `Medium_Phone_API_37.0`
  - Always pass `--no-configuration-cache` and `JAVA_OPTS="-Djava.net.preferIPv4Stack=true"` to `./gradlew`.
- **Personal Workflow Guardrails:**
  - **Never commit, push, or export an APK** until the user explicitly asks.
  - **Versioning & Rollback:** Tag every milestone & Play Store upload (`v1.0.0-baseline`, `v1.0.0-beta.1`, `v1.0.0`, ...), strictly increment `versionCode` on every Play Console `.aab` upload, and branch off `master` for post-v1.0 feature work (`v1.1-cohesion`, `phase4-calendar`).
  - When exporting an APK, always include **date and time** in the filename: `app/build/outputs/apk/debug/Pratinitya_YYYY-MM-DD_HH-MM.apk`.
  - Verify UI/UX changes on the emulator when requested; exclude `.idea/misc.xml` from commits.
  - Be **direct, concise, and brutally honest** when giving design or engineering opinions; show visual previews first for major UI/animation changes.
  - Target **default `Optimized` Android battery** for reliable reminders (never ask users to set Unrestricted battery).

---

## 3. Locked UI / UX Guardrails (Do Not Regress!)
- **Color Hierarchy**:
  - **Projects ONLY** carry accent color (drives Project badge, checkbox ring, and Timeline spine dot).
  - **Areas** are colorless (emoji picker only; keep color picker hidden).
  - **`#Tags`** are colorless subtle neutral pills.
- **Check-off & Multi-Select**:
  - Checking off keeps the circle in its **own original color** (never forced green), fills with a tick + smooth left-to-right animated strike-through, with zero page blink.
  - Multi-select shows a **trailing selection circle on the right** (hollow blue ring → solid blue fill; dims left completion circle) and offers **`When` → Today / Tomorrow / Someday / Pick Date…** in the bulk bar.
- **Priority**: Shown as a tappable soft-tinted `High / Med / Low` pill on task cards (gray outline flag icon stays removed).
- **Top Bar & Menus**: Minimal top bar (title + `List | Timeline` toggle on Today + single `20.dp` rounded `⋯` overflow menu; no task count badge in top bar).
- **Sidebar Layout**:
  - Order: Inbox · Today · Upcoming · *(Phase 4: Calendar)* · Someday · Logbook · Trash · Focus Timer · **`Areas & Projects` with soft tonal `+ New` pill** (opens **New Area / New Project** dropdown — Big Display Size safe!) · collapsible Areas & Projects · single **`Manage Tags`** row · Settings.
  - Drawer items use `RoundedCornerShape(14.dp)` matching task cards.
- **Completed Tasks Behavior**:
  - **Today (Option A)**: Today's completed tasks remain visible on Today until midnight, then auto-clear to Logbook.
  - **Areas & Projects**: Active lists show open tasks only; completed & canceled tasks tuck into a **collapsed-by-default `Completed (N)` row** at the bottom.
- **Today View**:
  - **List view**: Open timed ascending → open untimed → completed at bottom.
  - **Timeline view**: Straight unbroken blue spine, horizontal/branched connectors, Project-colored dots, borderless `1.5.dp`-shadowed cards except `Up Now`, blue horizontal Now line, no fake 30m duration on start-only tasks, hides redundant clock icon on `Up Now` card.
- **Card Density & Hidden Scope**:
  - Tight Floating Cards (`14.dp` corners, `1.5.dp` lift, `6.dp` normal / `4.dp` compact gap), clean borderless feel.
  - Keep **Someday** visible; keep `Anytime`, `E-Ink`, and `Share-to-App` hidden unless explicitly requested.

---

## 4. Play Store v1.0 Launch Plan (Target: Jan 2027 Week 1)
- **Current Mode (Feature Freeze):** Only bug fixes & small UX polish until v1.0 ships to Play Store closed testing → production access. (User is also preparing for competitive exams.)
- **Remaining Publishing Steps (Jan 2027 Week 1):**
  1. Register personal Google Play Console account (\$25 one-time fee).
  2. Generate a private **release upload keystore** (back up safely in 2 offline/cloud places — **NEVER** commit to GitHub!) and configure `signingConfigs.release` via local `keystore.properties` (gitignored).
  3. Build signed release bundle: `.\gradlew.bat bundleRelease --no-configuration-cache` (`app-release.aab`).
  4. Publish a clean 1-page **Privacy Policy URL** (e.g., GitHub Pages / `PRIVACY_POLICY.md` stating Pratinitya is 100% offline, has no accounts/analytics/ads, and stores all data locally on device).
  5. Prepare Play Store listing assets: 512×512 hi-res icon, 1024×500 feature graphic, light/dark phone screenshots (Today List, Today Timeline, Focus Timer, Areas/Projects), short & full descriptions.
  6. Run **14-day closed test with 12+ opted-in testers** (required for new personal Play Console accounts) → apply for Production access.

---

## 5. Post-Launch Roadmap (After Play Store Production Access)

### v1.1 — Craft & Cohesion Pass
- *Guiding Formula:* **Material 3 Expressive spring physics & standardized components underneath** + **Pratinitya's quiet "ink & paper" color restraint on top** (no loud pastel blobs).
- *5-Rule Unification Checklist (apply calmly screen-by-screen):*
  1. **One popup/sheet pattern**: Standardize rounded sheets & typography instead of mixing `AlertDialog`, `DropdownMenu`, and full-screen overlays.
  2. **One surface & elevation ladder**: Exact same card radius, padding, and shadow hierarchy across every screen.
  3. **One spring motion set**: Consistent spatial springs (moving/resizing cards & sheets) and effects springs (color/alpha transitions).
  4. **Strict color budget**: 90% monochrome ink & surface; reserve accent colors strictly for user Projects and true urgent/overdue cues.
  5. **Quieter rows & warmer empty states**: Reduce per-row visual repetition and craft calm, intentional empty states.

### Phase 4 (v1.2+) — Unified Calendar & Time-Blocking View
- Sidebar entry under Upcoming.
- Collapsible Week strip expanding into a full Month grid with task/deadline indicators.
- Vertical hour-by-hour Day Timeline displaying timed tasks as proportional Start → End blocks + collapsible All-Day/Untimed tray.
- Tap empty hour slots to create time-blocked tasks; drag blocks to reschedule time and drag bottom edge to resize duration.
