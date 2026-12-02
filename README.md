<div align="center">

# DotShredzilla 🦖🏋️

**Train heavier. Track smarter. Zero subscriptions.**

An open-source Android workout tracker built with Kotlin, Jetpack Compose, and Firebase — designed for fast one-handed logging on the gym floor, lock-screen set logging, honest rest-pause tracking, and deep training analytics across **5 languages**.

[![Version](https://img.shields.io/badge/Release-v1.8.0%20(13)-a6f74d?style=for-the-badge&logo=android&logoColor=071409)](CHANGELOG.md)
[![Google Play](https://img.shields.io/badge/Google_Play-Download-01875f?style=for-the-badge&logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=com.FreeRave.shredzilla)
[![Landing Page](https://img.shields.io/badge/DotSuite-Landing_Page-6b48b0?style=for-the-badge&logo=vercel&logoColor=white)](https://dotsuite.dev/en/product/dotshredzilla)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-2563eb?style=for-the-badge)](LICENSE)

[![Android](https://img.shields.io/badge/Android-10%2B%20(API%2029%E2%80%9337)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Firebase](https://img.shields.io/badge/Firebase-BoM%2035.2%20%2B%20Node%2022%20Functions-FFCA28?logo=firebase&logoColor=black)](https://firebase.google.com)
[![Languages](https://img.shields.io/badge/Languages-EN%20%C2%B7%20AR%20(RTL)%20%C2%B7%20DE%20%C2%B7%20FR%20%C2%B7%20RU-10b981)](#-five-languages--rtl)

</div>

---

## 📸 A Look Inside

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home.webp" width="210" alt="Home Progress Dashboard"/><br/><sub><b>Home &amp; Progress</b></sub></td>
    <td align="center"><img src="docs/screenshots/heatmap.webp" width="210" alt="7-Day Muscle Heatmap"/><br/><sub><b>7-Day Muscle Heatmap</b></sub></td>
    <td align="center"><img src="docs/screenshots/warmup.webp" width="210" alt="Smart Warm-Up Generator"/><br/><sub><b>Smart Warm-Up Plan</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/restpause.webp" width="210" alt="Honest Rest-Pause and Tempo"/><br/><sub><b>Honest Rest-Pause &amp; Tempo</b></sub></td>
    <td align="center"><img src="docs/screenshots/standards.webp" width="210" alt="Strength Standards and Custom Rest"/><br/><sub><b>Strength Standards &amp; Custom Rest</b></sub></td>
    <td align="center"><img src="docs/screenshots/wrapped.webp" width="210" alt="Monthly Wrapped and CSV Export"/><br/><sub><b>Monthly Wrapped &amp; CSV Export</b></sub></td>
  </tr>
</table>

> 🌐 Explore the full interactive landing page (with live glass theme preview & video demo) at **[dotsuite.dev/en/product/dotshredzilla](https://dotsuite.dev/en/product/dotshredzilla)**.

---

## ✨ What's New in v1.8.0 (Version Code 13)

- **Five full languages + RTL**: English, العربية (RTL), Deutsch, Français, and Русский with an in-app per-app language switcher (`AppCompatDelegate.setApplicationLocales`) while keeping canonical exercise IDs in Firestore.
- **Five new Pro features** (core logging stays free forever):
  1. **7-Day Muscle Heatmap & Recovery Map** — interactive Front & Back body map built on Compose `Canvas` (`Fresh` / `Trained` / `Heavy load`).
  2. **Smart Warm-Up Generator** — automatic progressive ramp-up sets (`W1–W4`, empty-bar & per-side aware) with 1-tap warm-up logging.
  3. **Strength Standards** — `Beginner` → `Novice` → `Intermediate` → `Advanced` → `Elite` ratings relative to your 1RM, body weight, and gender.
  4. **Per-Exercise Custom Rest Timer** — override your default rest per lift (`45s`–`5m`).
  5. **Monthly Wrapped & CSV Export** — shareable monthly training recap cards + full RFC-4180 CSV spreadsheet export.
- **Honest Rest-Pause & Anti-Ego-Lifting Coach**: built-in `10s–30s` mini-pause countdowns, bonus rest-pause reps stored separately from main reps (so volume, 1RM, and PRs stay honest), and a safety warning with 1-tap weight reduction when main reps drop below 6.
- **Direct "Add to list" Flow**: 1-tap list assignment from the exercise library or detail page, unified search across My Exercises + catalog, multi-select exercise picker, and an Active Workout banner on Home.
- **In-App Help & Feedback**: submit bugs, feature ideas, or questions straight to Firestore with instant server-side email alerts to `support@dotsuite.dev` via Resend, plus expandable Quick FAQs and 1-tap diagnostics copy.

See [CHANGELOG.md](CHANGELOG.md) for the complete version history.

---

## ⚖️ Free Forever vs DotShredzilla Pro

DotShredzilla has **no forced ads** (no banners, no interstitials, no App Open ads) and **no monthly subscriptions**.

| Feature | Free Forever | DotShredzilla Pro |
|---|:---:|:---:|
| Unlimited set logging (`kg`/`lb`, plates, bodyweight, per-side) | ✅ | ✅ |
| Guided workout mode, supersets & **lock-screen live logging** | ✅ | ✅ |
| Ready-made split programs (PPL, Upper/Lower, Full Body) & custom lists | ✅ | ✅ |
| Plate calculator, tempo, drop sets & **honest rest-pause safety coach** | ✅ | ✅ |
| Personal records, 36 badges, streaks, deload reminders & body log | ✅ | ✅ |
| Offline-first logging with automatic Firestore cloud sync | ✅ | ✅ |
| **7-day Muscle Heatmap & recovery body map** | — | 👑 |
| **Smart Warm-Up Generator & Next-Set Coach** | — | 👑 |
| **Strength Standards (`Beginner` → `Elite`) & per-exercise custom rest** | — | 👑 |
| **Monthly Wrapped share card & full CSV data export** | — | 👑 |
| **8-week analytics, 1RM trends, body insights & custom accent themes** | — | 👑 |
| **How you get it** | Always `$0` | **One-time lifetime purchase** via Google Play *or* **free Pro hours** via optional rewarded ads |

---

## 🌍 Five Languages & RTL

| Language | In-App UI | Product Page | Terms of Use | Privacy Policy | Delete Account |
|---|:---:|---|---|---|---|
| **English** | ✅ | [dotsuite.dev/en/product/dotshredzilla](https://dotsuite.dev/en/product/dotshredzilla) | [Terms (EN)](https://dotsuite.dev/en/dotshredzilla/terms) | [Privacy (EN)](https://dotsuite.dev/en/privacy#dotshredzilla) | [Delete (EN)](https://dotsuite.dev/en/privacy#delete-dotshredzilla) |
| **العربية (RTL)** | ✅ | [dotsuite.dev/ar/product/dotshredzilla](https://dotsuite.dev/ar/product/dotshredzilla) | [الشروط (AR)](https://dotsuite.dev/ar/dotshredzilla/terms) | [الخصوصية (AR)](https://dotsuite.dev/ar/privacy#dotshredzilla) | [حذف الحساب (AR)](https://dotsuite.dev/ar/privacy#delete-dotshredzilla) |
| **Deutsch** | ✅ | [dotsuite.dev/de/product/dotshredzilla](https://dotsuite.dev/de/product/dotshredzilla) | [Bedingungen (DE)](https://dotsuite.dev/de/dotshredzilla/terms) | [Datenschutz (DE)](https://dotsuite.dev/de/privacy#dotshredzilla) | [Konto löschen (DE)](https://dotsuite.dev/de/privacy#delete-dotshredzilla) |
| **Français** | ✅ | [dotsuite.dev/fr/product/dotshredzilla](https://dotsuite.dev/fr/product/dotshredzilla) | [Conditions (FR)](https://dotsuite.dev/fr/dotshredzilla/terms) | [Confidentialité (FR)](https://dotsuite.dev/fr/privacy#dotshredzilla) | [Supprimer (FR)](https://dotsuite.dev/fr/privacy#delete-dotshredzilla) |
| **Русский** | ✅ | [dotsuite.dev/ru/product/dotshredzilla](https://dotsuite.dev/ru/product/dotshredzilla) | [Условия (RU)](https://dotsuite.dev/ru/dotshredzilla/terms) | [Конфиденциальность (RU)](https://dotsuite.dev/ru/privacy#dotshredzilla) | [Удалить (RU)](https://dotsuite.dev/ru/privacy#delete-dotshredzilla) |

Canonical terms live in [docs/legal/](docs/legal/README.md) and are exported to DotSuite with `scripts/export-terms.py`.

> **Health & safety notice:** DotShredzilla is a general fitness-tracking tool — not a medical device or personal coaching service. Automated suggestions, warm-up ramps, strength standards, muscle recovery maps, and rest-pause reminders are general estimates. Always use safe technique and consult a qualified professional when needed.

---

## 🛠️ Tech Stack & Architecture

| Layer | Technology |
|---|---|
| **Language & Toolchain** | Kotlin 2.4 · Android Gradle Plugin 9.5 · Java 17 · API 29–37 |
| **UI** | Jetpack Compose (BoM 2026.09) · Material 3 · Custom Glass Design System · Compose `Canvas` |
| **Architecture** | MVVM + State Hoisting · Offline-First Firestore Persistence · Coroutines & `StateFlow` |
| **Auth & Security** | Firebase Auth (Email/Password + Credential Manager Google Sign-In) · Firebase App Check (Play Integrity) |
| **Serverless Backend** | Firebase Cloud Functions (Node.js 22): `admobReward` (SSV), `recordTip` (Play Developer API), `numberFounder`, `notifyFeedback` (Resend), `deleteAccountData` |
| **Monetization** | Google Play Billing 9.1 (one-time Pro + tips) · Google AdMob 25.5 (optional rewarded ads only) |
| **Notifications & Background** | `NotificationCompat` Live Workout Lock-Screen Controls · WorkManager 2.12 · FCM |
| **Testing** | JUnit 4 unit tests (progression, warm-ups, strength standards, heatmap, CSV, 5-language localization parity) + Node `node --test` for Cloud Functions |

---

## 🚀 Getting Started

### Prerequisites
- Android Studio (latest stable) with JDK 17
- Android device or emulator running Android 10+ (API 29+)
- A Firebase project (Authentication + Cloud Firestore + optional Cloud Functions)

### Local Setup

1. **Clone the repository:**
   ```bash
   git clone https://github.com/kareem2099/Shredzilla.git
   cd Shredzilla
   ```

2. **Configure Firebase:**
   - Create a project at [console.firebase.google.com](https://console.firebase.google.com) and register package `com.FreeRave.shredzilla`.
   - Place your `google-services.json` inside `app/`.
   - Enable **Authentication** (Email/Password + Google) and **Cloud Firestore**, then deploy `firestore.rules`.

3. **Run tests & build:**
   ```bash
   # Android unit tests (includes 5-language resource & placeholder verification)
   ./gradlew testDebugUnitTest

   # Cloud Functions unit tests
   cd functions && npm test

   # Debug APK
   ./gradlew assembleDebug
   ```

4. **Release signing (`.gitignored`):**
   Add your keystore properties to `gradle.properties`:
   ```properties
   SHREDZILLA_RELEASE_STORE_FILE=your_keystore.jks
   SHREDZILLA_RELEASE_STORE_PASSWORD=your_store_password
   SHREDZILLA_RELEASE_KEY_ALIAS=your_key_alias
   SHREDZILLA_RELEASE_KEY_PASSWORD=your_key_password
   ```
   Then build the signed Play Store bundle:
   ```bash
   ./gradlew bundleRelease
   ```

---

## 📚 Engineering Blog Series

Follow the full build journey in [Articles/](Articles/) (published on Dev.to under **Building DotShredzilla**):
- Part 1: Sign-in & Auth flows
- Part 2: The Glass Design System
- Part 3: Designing for the Gym Floor
- Part 4: Training Features & Progression
- Part 5: Shipping to Google Play
- Part 6: Pro Without Forced Ads & Server-Verified Ad Rewards
- Part 7: Lock-Screen Logging, 36 Free Badges & the Backup Bug

---

## 🔒 Security, Privacy & Support

- This repository **never** commits `google-services.json`, `gradle.properties`, keystores, or API secrets.
- Account deletion is instant in-app (**Settings → Account → Delete account**) and handled server-side by `deleteAccountData`, removing your profile, training history, founding number, and Firestore feedback entries.
- **Support & Security Contact**: [support@dotsuite.dev](mailto:support@dotsuite.dev)

---

## 📄 License

Licensed under the **Apache License 2.0** — see [LICENSE](LICENSE) and [NOTICE](NOTICE) for details.
