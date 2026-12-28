# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [2.0.2] — 2026-12-28

### Added
- **200 built-in exercises** instead of 73, each named in the five languages and counted for its muscle. `scripts/export-exercises.py` checks the names and gives DotSuite's review page the same list.
- **One phone per account**: signing in on another phone signs the first one out, so two phones never mix their data. The phone being signed out first saves a running workout, uploads what it still has, then explains why. The new phone says that the other one was signed out. Only the server's answer can sign a phone out; being offline never does. Phones still on 2.0.1 or older don't follow this rule.
- **A note from the reviewer**: every exercise suggestion can come back with a personal note, whether it was approved or not, or later on. It arrives as a notification, in the dialog when the app opens, and stays under "Your suggestions". If the exercise was published under another name, the app says so.
- **Report a community exercise** from the Community tab, with a reason (offensive, wrong, or a duplicate).
- **Stop sharing** a split, and update what an existing link shows after changing the list.

### Changed
- **Nothing is shared before you say so**: opening "Share split" no longer publishes a link by itself, and "Show my name" is off until you turn it on. A list keeps one link instead of getting a new one each time; "Stop sharing" also removes the older ones.
- **Credit for a suggested exercise is a choice**: your name is sent only if you turn on "Show my name", and the account name is never used otherwise.
- **"Already in DotShredzilla"** now shows everywhere an exercise can be typed (search, new list, add to list, in a workout), in any of the five languages whatever the app is set to, and by common gym names ("بنش", "RDL"), with a button that opens or picks the existing one.

### Fixed
- An exercise typed in another language than the app's ("سكوات" with the app in English) wasn't recognized and could be added twice. The exercise search finds names in every language too.
- An exercise name with `/` (like "Push/Pull Sled") made an invalid database path; a list name with `/`, `?` or `#`, and exercise names with `?`, `#` or `%`, broke the screen they open.
- An approved suggestion with an Arabic-only name was marked approved but never published or rewarded. Approval and publishing now happen together or not at all, and the review asks for an English name.
- Community exercises with a hyphen or brackets in their name, or renamed after approval, lost their muscle, load type, contributor and translation in the app.
- An exercise removed from "My exercises" couldn't be created again.
- A past supplement dose that was logged, undone and logged again could disappear at the next sync.
- "Sign in with Google" on a phone without a Google account asked to try again; it now says there's no account and suggests the email instead.
- **Reminders at 7 AM never arrived**: the app treated 7 as night. The chosen hour now always counts.
- **The daily reminder drifted later** with every delay, until it reached the night and went silent. It now returns to the chosen hour each day, also after a trip or a clock change, and opening the app around that hour no longer skips the day.
- **A supplement reminder could be lost** when the app was opened, or the phone turned on, between the dose's time and the alarm. It now comes a minute later.
- An approved exercise was announced twice, by the push and again when the app opened, and tapping the push with the app in the background didn't open Community.
- Reporting a shared split said "Report sent" even when it wasn't, and showed nothing without a connection. It now says what happened, and a report made offline goes out later.
- "Pro ends soon" makes no sound at night. Pushes show the app's icon instead of a plain shape.
- A phone that was replaced but not opened since stops sending reminders based on old data, and can't take the account's pushes back.
- Signing out removes this phone's notification token from the account; the notification for an approval no longer repeats months later on a new phone.
- Database rules: a shared split can only be opened with its code, not listed, and every field users write is checked. Deleting an account takes its name off approved exercises and its ID off reports.
- Version name **2.0.2**, version code **22**.

---

## [2.0.1] — 2026-12-28

### Fixed
- **Community exercise approval modal contrast**: gave the in-app "Your exercise is live!" celebration dialog the same opaque gradient backdrop as `GlassDialog` so background text never bleeds through.
- Version name **2.0.1**, version code **21**.

---

## [2.0.0] — 2026-12-28

### Added
- **Shareable Splits (`Share Your Split`)**: share any workout list via a 6-character code (`A7K-9M2`), a crisp offline-generated QR code, or a `https://dotsuite.dev/split/{code}` link. Friends with DotShredzilla open links directly in-app (Android App Links) and see exercises translated into their own language; friends without the app see a clean preview page on `dotsuite.dev`. Includes an optional "Show my name" toggle and UGC split reporting.
- **Community Exercise Catalog (`Community` tab)**:
  - Creating a custom exercise now lets you pick its primary muscle group (counted immediately in Muscle Heatmap & Stats) and default load style (`Weight`, `Plates`, `Bodyweight`, `Per side` — automatically preselected on your first logged set).
  - Live duplicate detection warns you while typing if an exercise already exists in All exercises, Community, or My exercises (across languages & minor spelling/plural variants) with a 1-tap **"Open exercise"** button.
  - 1-tap **"Suggest for everyone"** publishes approved lifts live to all users without a Play Store update, credits the contributor (`Added by ...`), grants the **`Contributor 🏅` badge + 6 free Pro hours**, and delivers a localized approval push notification + in-app celebration modal.
- **Battery optimization tip**: dismissible tip on the Supplements page to open Unrestricted battery settings on phones that delay background reminders.

### Fixed
- **Multi-device supplement sync (`per-dose merge`)**: logging doses on two phones on the same account now merges per dose with undo/delete tombstones instead of last-write-wins overwriting the other phone's entries.
- Unit suite expanded to **148 Android unit tests** + **26 Cloud Function tests**.
- Version name **2.0.0**, version code **20**.

---

## [1.11.1] — 2026-12-26

### Added
- **Evening supplement check**: if something is still unlogged, one notification asks "Did you take your supplements today?" at 9 PM, or an hour after the last dose (11:30 PM at the latest). It names what's missing, warns when a streak is about to end, and logs everything with one tap. It has its own notification channel, so it can be turned off separately.
- **Log a past day**: tap an earlier day on the supplements page, or "Log a past day", to tick doses you took and forgot, up to 30 days back. They count for that day, so the streak is repaired.
- **Last taken**: every supplement shows the day it was last taken and how long ago. Ones removed from the list keep their date under "No longer on your list".

### Fixed
- **Body measurements were hidden in 1.11.0** outside the EEA, the UK and Switzerland: the Body page looked empty, and new measurements weren't saved. Loading the account switched body data off right after the app allowed it. Measurements saved before 1.11.0 were never deleted and show again; ones entered in 1.11.0 while the page was empty weren't stored.
- **Supplement streak**: days with nothing planned no longer break it, so training-day or weekly supplements can have one too. Missing a planned day still ends it.
- After a no to body data on one phone, a second phone could upload its old supplement list again; that copy is now removed.
- A measurement that can't be saved now shows a message and keeps the page open with the typed numbers, instead of closing as if it had saved.
- Unit suite expanded to **141 passing tests**.
- Version name **1.11.1**, version code **19**.

---

## [1.11.0] — 2026-12-23

### Added
- **Ad consent**: in the EEA, the UK and Switzerland, Google's consent message (UMP) appears after "Watch ad" is tapped and before any ad is requested. Settings → Privacy → **Ad choices** reopens it.
- **Asked first**: in the same places, crash reports and usage stats stay off until you say yes. Elsewhere they stay on until you turn them off.
- **Body data permission**: in the same places, height, weight, measurements, readiness and supplements are only saved after a separate yes, asked in onboarding (or once for existing accounts). Without it, workouts, the timer and records work as usual. Settings → Privacy → **Body and health data** changes the answer; turning it off deletes that data after a confirmation. Not available there under 16.

### Changed
- Ads are requested with an age setting: restricted treatment under 16, teen treatment at 16–17.
- Crashlytics and Analytics are off in the manifest and only start once the saved choice has been read. Crashes stored while reporting is off are deleted, not sent later.

### Fixed
- Settings: the "Weekly goal" title no longer breaks over three lines when a week start day is chosen.
- Unit suite expanded to **132 passing tests**.
- Version name **1.11.0**, version code **18**.

---

## [1.10.0] — 2026-12-23

### Added
- **Week starts on**: choose Saturday, Sunday, Monday or Auto (device default) in Settings → Weekly goal. The weekly goal, streak, calendar, stats, badges and weekly reminders all follow it.
- **Crash reports**: Firebase Crashlytics (release builds only) with a **Share crash reports** switch in Settings → Privacy that turns off both crash reports and usage statistics.

### Changed
- **AdMob starts only when you tap "Watch ad"**: it no longer starts with the app, and ads are no longer preloaded when the Pro page opens or after an ad ends. Leaving the page while an ad loads cancels it, and a note under the button says what Google receives.
- Firebase Analytics no longer collects the advertising ID and never sends ad-personalization signals.

### Fixed
- Older deload weeks keep their real seven days when the week start changes, so goals, streaks, badges and stats count them correctly, and ending a deload early also clears an older-format week.
- Unit suite expanded to **121 passing tests**.
- Version name **1.10.0**, version code **17**.

---

## [1.9.1] — 2026-12-10

### Fixed
- **Deload Edit Set Guardrail**: Editing a set logged during a deload now keeps deload guardrails active (hiding Drop Set, Rest-Pause, 1.5x, Peak, and heavy tempo) both during and after the deload, while still allowing full editing of historical normal-week sets.
- **Post-Workout Supplements Detection**:
  - Always preserves today's completed workout timestamp even if an "After workout" supplement is added or edited *after* finishing your workout.
  - Automatically syncs today's completed workouts (including Deload workouts, cross-device Firestore workouts, and free-logged sets) into My Supplements, and unlocks training-day post-workout doses even on unscheduled weekdays when you actually trained.
  - Added 1-tap `Take` / `Skip` actions directly on waiting post-workout supplement cards so you are never blocked when training outside the app.
- **Multi-Device Supplement Cloud Sync & Notification Hardening**:
  - Added smart `mergePlanners` resolution so a fresh second phone syncing a local workout finish can never overwrite cloud supplements from another device.
  - Fixed notification delivery markers (`sent/` & `later/`) so muted/blocked alerts aren't falsely marked as sent, Undo clears stale markers cleanly, and saving a recently passed time no longer fires an immediate 1-second burst notification.
- **7-Day Adherence, Counters & Stock UX**:
  - Post-workout supplements (`Timing.AFTER`) no longer mark past rest days as `MISSED` in the 7-day adherence score.
  - Today's supplement progress chips (`1/2`) now include waiting post-workout doses consistently.
  - Added smart default quantities when selecting presets (e.g., `5 g` for Creatine, `1` for Protein/Capsules), clear 5-language validation hints above Save, and a **Stop tracking** option in the pack stock dialog.
- **Unit & UX Scenario Tests**: Expanded suite to **115 passing JUnit 4 tests** covering Deload edit guardrails and end-to-end supplement UX scenarios.
- Version name **1.9.1**, version code **16**.

---

## [1.9.0] — 2026-12-08

### Added
- **Smart Deload System v2**:
  - Flexible date-range deload periods (`Start today`, `Started yesterday`, `2 days ago`, or `Schedule next week`) with customizable load %, volume cut / technique / classic styles, and comeback return modes (`Match last`, `Ramp back 90%`, `Push forward`).
  - Daily readiness check-in (`Fresh`, `Normal`, `Tired`, `Drained`), multi-signal deload suggestions (performance dip, volume jump, heatmap load, cycle due, subjective fatigue), and post-deload outcome summaries.
  - Immutable `deload` stamping on logged sets so ending a deload early never pollutes heavy baselines or Estimated 1RM charts, plus dedicated Deload start/end background notifications.
- **My Supplements (Unified Single-Screen Tracker + Cloud Sync)**:
  - Clean single-screen Glass UI combining **7-day consistency streaks & adherence dots**, **Today's doses** (`Taken`, `Skip`, `Undo`, `Take all`), and **All reminders** (edit, pause, refill, delete).
  - 1-tap quick-take checkmark directly on the **Today** tab summary card.
  - Smart pack stock tracking (`~X days left · until Date`), 9 quick presets, quick quantity chips (`0.5`, `1`, `2`, `5`), optional per-supplement notes, and automatic **Firestore cloud sync** (`users/{uid}/supplements/planner`).
  - Supplement routine badges integrated into **Progress → Badges**, and supplement logs merged into the unified **CSV Export** in Stats.
- **Streamlined 4-Tab Navigation**:
  - **Workout** (your workout lists right at the top, followed by Exercises & Programs), **Today** (calendar, weekly goal, deload, readiness, supplements & daily log), **Progress** (new dedicated hub for progress chart, Pro stats, history, PRs, body measurements & badges), and **Settings**.

### Fixed
- Hardened R8/minification safety (`SlotDraft` primitive `listSaver`), DST-safe deload date math, orphan notification cleanup, Arabic-Indic digit support in supplement minute offsets, midnight rollover on `TodayScreen`, and disabled Firebase Analytics collection in debug builds.
- Version name **1.9.0**, version code **15**.

---

## [1.8.1] — 2026-12-04

### Fixed
- **Localized label & chip wrapping (Russian, German, French, Arabic, and narrow screens)**:
  - Stacked `REPS` and `LOAD` section labels above wrapping `FlowRow` chips in `RecordSetBottomSheetContent` so long translations (`ПОВТОРЕНИЯ`, `НАГРУЗКА`, `Собственный вес`, etc.) never compress labels vertically letter-by-letter.
  - Separated `Rest-Pause` round headers from timer chips so round labels and action buttons never collide on narrow screens.
  - Replaced non-wrapping multi-chip `Row` containers with `FlowRow` across `PlateCalculator`, `BodyMeasurementsScreen`, `WorkoutHistoryScreen`, `WorkoutLogContent`, `ProgramsScreen`, `ExerciseDetailScreen`, `ExercisesScreen`, `HelpFeedbackScreen`, `AboutYouSettingsScreen`, `BadgesScreen`, and `WorkoutScreen`.
- Version name **1.8.1**, version code **14**.

---

## [1.8.0] — 2026-12-03

### Added
- **Five full languages with in-app switcher & RTL support**: English, Arabic (RTL), German, French, and Russian via Android's per-app language API, keeping canonical exercise IDs in Firestore while displaying localized names, plurals, and dates.
- **Five new Pro features** (core logging stays free forever):
  - **7-day Muscle Heatmap & Recovery Map**: interactive Front & Back body map showing Fresh, Trained, and Heavy-load muscles.
  - **Smart Warm-Up Generator**: auto-calculated progressive ramp-up sets (`W1–W4`, empty-bar & per-side aware) with 1-tap logging inside the set sheet.
  - **Strength Standards**: Beginner → Novice → Intermediate → Advanced → Elite tier ratings based on estimated 1RM, body weight, and gender.
  - **Per-Exercise Custom Rest Timer**: set an exercise-specific rest override (`45s`–`5m`) on any exercise detail page.
  - **Monthly Wrapped Share Card & CSV Export**: shareable monthly training recap image and full RFC-4180 CSV spreadsheet export of all logged sets.
- **Honest Rest-Pause & Safety Coach**: per-round `10s–30s` countdown timers, bonus rest-pause reps tracked separately from main reps (so volume, 1RM, and PRs stay honest), plus an ego-lifting safety warning with 1-tap weight reduction when main reps drop below 6.
- **Direct "Add to list" flow**: 1-tap `AddToListSheet` on Exercises and Exercise Detail screens, multi-select `ExercisePickerSheet`, unified search across My Exercises and the catalog, and `ActiveWorkoutBanner` on the Home screen.
- **Help & Feedback screen**: in-app bug/feature/question submission saved to Firestore (`feedback/`) and forwarded to `support@dotsuite.dev` via Cloud Function + Resend, expandable Quick FAQ, Play Store rate/share, legal links, and 1-tap diagnostics copy.
- **About you** & **Weekly goal** in Settings, syncing body weight with the latest Body measurement entry.
- **App Check** with Play Integrity (release) and debug provider (test builds).

### Fixed
- Hardened Google & Email authentication and onboarding resume flows; mapped Firebase Auth errors cleanly across all 5 languages.
- Fixed translucent `LanguagePicker` dialog, squished RTL/localized layouts on `HelpFeedbackScreen`, `WeeksCard`, `StrengthStandardCard`, `ThemeSettingsScreen` accent swatches, and `ProScreen` lifetime card badge.
- Returning Google sign-in users after reinstall no longer get sent through onboarding again.

### Changed
- **Server-verified supporter tips** (`recordTip`), **server-side account deletion** (`deleteAccountData`, now also removing user-linked `feedback/` entries), and **onboarding-gated Founding numbers** (`numberFounder`).
- Updated Terms of Use and Privacy Policy across all 5 languages (including Resend support email disclosure) and removed obsolete legacy HTML assets.
- Upgraded to Firebase BoM 35.2, Kotlin 2.4.0, AGP 9.5.1, Compose BoM 2026.09.00, Play Billing 9.1.0, and AdMob 25.5.0.
- Version name **1.8.0**, version code **13**.

---

## [1.7.1] — 2026-11-12

Released instead of 1.7.0, which was approved but never published; it includes everything in 1.7.0.

### Fixed
- **Signed out on every launch.** Android backup restored Firebase Auth's encrypted session without the Keystore key that opens it, so the session could never be read again. Those files are now excluded from cloud backup and device transfer, and an unreadable key is reset at startup so the next sign-in sticks.
- The app no longer signs you out when your profile can't be loaded (weak connection, slow start): it opens and syncs later. Only an account that was deleted or disabled is signed out.
- Google and email sign-in no longer wait for the server to save the profile, which hung on weak connections and then signed the user out. Whether onboarding is done is remembered on the device for faster starts.

### Changed
- **Founding member is exactly the first 100 accounts**, numbered #1 to #100 by sign-up order. A Cloud Function (`assignFoundingNumber`) gives the number when an account is created and numbers existing accounts once. It is stored in `founders/{uid}`, which members can read but not write, apart from the profile so no app version's profile write can touch it; a deleted account's number is removed and never reused. The badge shows "Founding member #N". Replaces the `founding_cutoff` date.
- Version name **1.7.1**, version code **12**.

---

## [1.7.0] — 2026-11-11

### Added
- **Badges, free for everyone.** 36 badges in milestones, training, strength, consistency, body and community: first set and workout, training days and sets, splits, supersets, one-sided sets, tempo, early-bird and night-owl sets, personal records, weight clubs (60–180 kg, or 135–405 lb), ten tonnes in a day, weekly-goal streaks, deloads, measurements, Founding member, Pro for life and Supporter tiers. A banner celebrates each new one; badges earned before are added quietly.
- **Event badges** defined in Remote Config (`badge_events`), with a live card, countdown and progress; earned event badges stay on the account after the event. `founding_cutoff` sets the last sign-up date for Founding member.
- **Live workout notification**: log the last set again, +1 rep, type a different set ("8" or "9 8"), move to the next exercise or finish, all from the lock screen, with the rest countdown inside. Four looks: Detailed and Compact (free), Rest focus and Progress bar (Pro; a Live Update chip on Android 16).
- **Notifications**: the permission is requested on the first rest; workout reminders after the days you choose (opening the next day of your split), a weekly-goal alert on the last chance to hit it, measurement reminders following your rhythm and a Pro-time-ending alert. A Notifications page has a switch for each, a reminder time and quiet hours (10 PM–8 AM).
- **Separate units** for weights (kg or lb) and body measurements (cm or in), also chosen during onboarding, defaulting to the phone's region.
- **Support the developer** has its own page; the Pro page lists the newest Pro features.

### Fixed
- Today numbered every set "1"; left and right now share a number (1, 1, 2, 3) and warm-ups show "W". Set details are on their own line instead of cut off.
- Workout mode moved on before the last right-side set; a one-sided set now counts only once both sides are logged.
- One-sided sets on per-side machines counted double volume.
- An exercise card's reps included warm-ups; the week chip wrapped onto two lines.
- Records: more reps at the same load is a new best, and the trophy marks the day's best set.

### Changed
- The camera permission is gone: "Take photo" uses the system camera app.
- Edge-to-edge: no deprecated status-bar color or full-screen splash in the themes.
- R8 rules no longer keep whole libraries; the release bundle is about 900 KB smaller.
- Version name **1.7.0**, version code **11**.

---

## [1.6.0] — 2026-11-07

### Added
- **DotShredzilla Pro.** Pro for life is a one-time Google Play purchase (`pro_lifetime`, $4.99), restored automatically on new devices and reinstalls.
- **Pro hours from ads.** One optional rewarded ad gives one hour of Pro. Hours stack up to 8 at a time, with at most 5 ads in any 24 hours. AdMob server-side verification calls the new `admobReward` Cloud Function, which checks Google's signature and banks the hour using server time; Firestore rules stop the app from writing Pro time itself.
- **Training time.** Today shows how long you trained (workouts by their measured length, other sets grouped into sessions by the gaps between them), with each session's start and end. Stats show time this week and a Time view of the last 8 weeks.
- **Supporter tips.** A pre-workout shot ($0.99), a protein scoop ($2.99) and a creatine tub ($4.99) are repeatable tips that add a Supporter badge. They don't unlock Pro.
- **Training stats (Pro).** Hard sets per muscle this week, compared with last week and the 10–20 set range; estimated 1RM trend per exercise; sets and volume over the last 8 weeks.
- **Accent themes (Pro).** Inferno, Ocean, Gold and Volt recolor accents, gradients and the background glow on top of the profile palette.
- **Share card styles (Pro).** Midnight and Accent looks for workout summaries.

### Fixed
- Today numbered every set "1"; sets are now numbered 1, 2, 3… per exercise and side, warm-ups show "W", and a left + right pair counts as one set.

### Changed
- The next-set coach, last-session comparison ("Last time" and "+2 reps") and body insights and trend charts are now Pro. Free Pro previews show what each feature does.
- Logging, lists, programs, workout mode, supersets, the rest timer, plate calculator, records, weekly goal, streaks, deload reminders, measurements, history and sharing stay free.
- Version name **1.6.0**, version code **10**.

### Removed
- The app-open ad and the old "Earn rewards" screen. The app shows no ads unless you choose to watch one on the Pro page.

---

## [1.5.1] — 2026-11-06

### Fixed
- Profile photos now use Android's system photo picker, with the AndroidX document-picker fallback on devices without a photo picker. The app only receives access to the selected image.
- Removed broad photo/shared-storage permissions and the gallery permission prompt; camera capture keeps its separate permission flow.
- Registration links now open DotShredzilla's own DotSuite terms and privacy pages, including the five-language selector.

### Changed
- Version name **1.5.1**, version code **9**. Compile/target SDK remains **37**, minimum SDK **29**.
- Supersedes the blocked version-code-8 upload. Old testing artifacts requesting broad photo access must also be replaced or deactivated in Play Console.

---

## [1.5.0] — 2026-11-06

### Added
- **Offline logging**: sets, edits and exercises save without internet and sync when the connection is back; an offline banner shows when there's no working connection.
- **Plates, bodyweight and per-side loads**: log stack machines by plate count, bodyweight work with optional added weight, and plate-loaded machines per side.
- **One side at a time**: left/right sets that alternate automatically, rest after both sides, and a pair counts as one set.
- **Workout mode**: guided sessions with targets, supersets, last session's sets and the change on every set, then a shareable summary.
- **History, records and sharing**: saved workouts, all-time personal records with a celebration banner, and a summary card to share as an image.
- **Set details**: warm-up, rest-pause, drop set and to-failure types (warm-ups stay out of counts, volume and records), plus tempo (lowering and hold seconds).
- **Progression help**: next-set suggestions, a barbell plate calculator and estimated 1RM for plate exercises.
- **Weekly goal and deload**: progress ring, streak, deload weeks, and a reminder after 6 hard weeks.
- **Body measurements**: right/left measurements with weekly or monthly reminders, trends, body weight and plain-language insights.
- **Exercise catalog** grouped by muscle, and drag-to-reorder exercises in a list.
- **App updates through Google Play**: in-app update prompts with background download, and a minimum supported version set from Firebase Remote Config.

### Changed
- Rest timer: lock-screen countdown, on-time alert with the screen off, vibration when rest ends, and tapping it returns to the app.
- New launcher icon.

### Removed
- The AppUpdater library and its JitPack repository; updates now come from Google Play directly.

---

## [1.4.0] — 2026-11-04

### Added
- **Glass design system** with its own palette for each profile (brand, male, female), each in light and dark, applied to every screen.
- **Redesigned onboarding**: 5 steps with a progress bar, ruler pickers for age/height/weight, and a live theme preview when choosing a profile.
- **Floating bottom bar** with Sets, Today and Settings tabs; edge-to-edge layout.
- **Ready-made programs**: Full Body, Upper/Lower, Push/Pull/Legs, Body Part, Glutes & Lower, Home. Beginner/Intermediate/Advanced levels suggest 4, 3–4 or 1–2 sets per exercise, shown as progress in each list.
- **Exercise detail** for any exercise, with 90-day history, edit/delete, heaviest set and estimated 1RM.
- **Calendar sheet** with workout-day dots and the week starting on the locale's first day.
- Delete whole lists, multi-select when adding exercises, live password-mismatch check on sign-up.

### Changed
- The exercise library is now **per user** (`users/{uid}/exercises`), with a one-time migration, plus Firestore security rules.
- Relicensed from MIT to the **Apache License 2.0**.

### Fixed
- Progress chart and exercise history were always empty, because day documents were never written.
- Signing out left the previous account's data visible to the next account.
- Account deletion left workout data behind; it now removes everything and checks for a recent login first.
- Email sign-ups now show the user's name; login no longer gets stuck when user data fails to load.
- Crash when reopening the app part-way through onboarding.
- Swipe-to-delete hid rows after cancelling; the "Recent" sort did nothing; the window panned under the status bar when the keyboard opened.

---

## [1.3.0] — 2026-07-07

### Added
- **Forgot Password Flow**: Added full password reset capability using Firebase Auth.
- **ForgotPasswordScreen**: Created a new password reset UI following the custom vertical gradient design theme, featuring an inline animated checkmark success state upon email dispatch.
- **IME Focus Chaining**: Connected custom `FocusRequester` paths across text fields to support fluid keyboard navigation (Login: Email -> Password -> Done; Register: Name -> Email -> Password -> Confirm -> Done).
- **Google Branding Compliance**: Redesigned the "Sign in with Google" button to fully align with official branding guidelines (pure white background, correct dimensions, original 4-color Google G icon).
- **Strict Accessibility Ratios**: Modified custom field colors to ensure all text and borders meet or exceed WCAG-AA contrast ratios (>4.5:1) over dark gradients.

### Changed
- **Unified Auth Design Language**: Refactored `LoginScreen` and `RegisterScreen` with premium vertical gradients (`AuthBgTop`/`AuthBgBottom`) and a lightweight circular dumbbell container representing the brand logo.
- **Centralized Color Tokens**: Migrated all hardcoded hex colors into explicit tokens inside `Color.kt` for cleaner architecture and better code reuse.
- **Lazy Composable Theme Lookup**: Performance optimized `TextFormField` and `PasswordFormField` to avoid unnecessary ThemeManager checks during recompositions when custom colors are passed.
- **Loading State Lockouts**: Disabled text inputs (`enabled = !isLoading`) and guarded keyboard action hooks during active Firebase authentication requests to prevent double-submissions and race conditions.
- **Local Validation Consolidation**: Rewrote submission validation checks into unified single-source-of-truth functions (`attemptLogin()`, `attemptRegister()`), avoiding logic drift between keyboard Enter presses and button clicks.

---

## [1.2.0] — 2026-03-22

### Added
- **Offline-First Set Logging:** Implemented Optimistic UI updates — sets render instantly in the UI before the Firebase write completes. Firestore's native offline persistence queues the write and syncs silently upon reconnection.
- **Zero-Drift Rest Timer:** Re-architected the countdown loop using delta math (`targetEndTime - System.currentTimeMillis()`). The timer is now anchored to wall-clock time rather than coroutine tick intervals, eliminating all drift from CPU load and background threading.
- **Debounced Exercise Search:** Introduced a `MutableStateFlow` search query in `MainViewModel` with a 300ms `debounce` operator. Prevents keystroke latency and ANR risk during heavy list filtering.
- **Date-Selectable Today Screen:** Users can now tap any day on the horizontal strip or open the full-screen calendar to view sets logged on any past date. `UserDataManager.loadSetsForDate()` dynamically swaps the active Firestore listener.
- **Historical Analytics Engine:** `loadHistoricalAnalytics()` fetches up to 90 days of `dailyActivity` data, aggregates total volume per exercise per day on `Dispatchers.Default`, and caches the result in-session to prevent redundant reads.
- **Dynamic Progress Chart:** `ProgressChartCanvas` draws a gradient-filled line chart with dynamic Y-axis clamping. Handles edge cases including single data points, all-equal values, and zero-range division safely.

### Changed
- `MainViewModel` now owns both `TimerManager` and `UserDataManager`, anchoring their lifecycle to `viewModelScope`. Both survive screen rotation and background interruptions without state loss.
- `startDestination` navigation state migrated from a plain `mutableStateOf` in `MainActivity` to a `SavedStateHandle`-backed `StateFlow` in `MainViewModel`. Navigation destination now survives OS-level Process Death.
- `UserDataManager.setupFirestoreListeners()` now stores all `ListenerRegistration` handles in a managed list. `clearAllListeners()` removes them atomically on logout or account deletion.
- All onboarding Firestore writes consolidated behind `FirebaseEmailPasswordAuth.updateUserOnboardingData()`, replacing scattered direct `db.collection()` calls throughout the navigation graph.
- All settings Firestore writes consolidated behind `UserDataManager.updateUserSetting(userId, key, value)`, eliminating repetitive boilerplate across Unit, Theme, Reminder, and Rest Time settings screens.
- `AppNavigationHost` migrated from `activityContext.lifecycleScope` to `mainViewModel.viewModelScope` for all coroutine launches, preventing silent cancellation during configuration changes.

### Fixed
- **Stuck Notification Bug:** Timer running notification persisted after app restart if the process was killed while the timer was active. `NotificationUtils.cancelTimerRunningNotification()` is now called on `MainActivity.onCreate()` to clear any orphaned notifications on fresh launch.
- **SetGraphScreen invisible content:** Inner `LazyColumn` had no `weight(1f)` modifier, causing it to render with zero measured height inside a `fillMaxSize` Column.
- **Double `MobileAds` initialization:** Removed redundant `MobileAds.initialize()` call from `MainActivity`. Initialization is handled exclusively in `MyApplication`.
- **App Open Ad frequency:** Removed `showAdIfAvailable()` call from `onActivityResumed`. Ads now trigger exclusively from `ProcessLifecycleOwner.onStart()`, preventing ads from showing after permission dialogs and external intents.
- Resolved `Unresolved reference: viewModelScope` compilation errors in `AppNavigationHost` and `MainAppContainer` by adding the missing `androidx.lifecycle.viewModelScope` import.
- Resolved `Unresolved reference: firestore` in `MainViewModel.deleteUserAccount()` by replacing the incorrect fully-qualified alias with a proper `Firebase.firestore` instance.

---

## [1.1.0] — 2026-03-21

### Added
- **Multi-step Onboarding Flow:** New user screens for `Gender`, `Physical Details` (height, weight, age), `Rest Time Preference`, `Initial Exercises`, and `Weekly Goal`, each saving incrementally to Firestore with `SetOptions.merge()`.
- **MainViewModel Architecture:** Dedicated ViewModel to govern critical user mutations (`updateUsername`, `deleteUserAccount`) using `viewModelScope`, completely independent of the Compose UI lifecycle.
- **Dynamic Date Resolver:** `UserDataManager.loadSetsForDate()` replaces the static date initialization, enabling dynamic listener swapping for any calendar date.
- **Zombie File Sweeper:** Automatic local image cleanup via `ImageStorageUtils.deleteImageFromInternalStorage()` triggered on profile picture replacement and account deletion.
- **Weight Conversion Helpers:** `convertToStorageWeight()` and `convertToDisplayWeight()` centralize unit conversion logic, ensuring all weights are stored in kg regardless of user display preference.
- **Atomic User Registration:** Firestore write failure during `createUser()` now triggers `firebaseUser.delete().await()` to roll back the Firebase Auth record, preventing zombie accounts.
- **Google Auth Collision Handling:** `FirebaseAuthUserCollisionException` is caught and surfaced with a clear message directing users to log in with their existing password.

### Changed
- Removed `FitnessActivity.kt` entirely. Navigation unified behind a composable `MainAppContainer` with a Jetpack Navigation `NavHost`.
- `UpdateUsernameScreen` text fields migrated from `remember` to `rememberSaveable` to preserve input across device rotations.
- `AccountScreen.isDeletingAccount` extracted from local Composable state into a ViewModel-backed `mutableStateOf`, preventing the loading indicator from disappearing on rotation.
- Replaced repetitive Firestore update calls across settings screens with the centralized `updateUserSetting(userId, key, value)` helper.
- Separated authentication logic into `FirebaseEmailPasswordAuth` and `FirebaseGoogleAuth` for single-responsibility and testability.

### Fixed
- **Memory Leaks:** Firestore snapshot listeners were never removed on logout. Introduced a `ListenerRegistration` list with systematic `.remove()` calls via `clearAllListeners()`.
- Fixed `viewModelScope` import errors causing compilation failures in navigation router files.
- Fixed `FirebaseFirestore.getInstance()` reference errors in `MainViewModel` by using the correct `Firebase.firestore` KTX extension.

---

## [1.0.0] — Initial Release

### Added
- Minimum Viable Product (MVP) core logic
- Android app framework using Kotlin and Jetpack Compose
- Basic exercise set tracking and Firebase Authentication prototype