# Project: LunaCycle (Zyklus- & Periodentracker für Android)

## Overview
Privacy-first, offline-only Android application (German-first with full English localization: `de` + `en`) for tracking menstrual periods, cycles, symptoms, moods, basal body temperature (BBT), fertility/ovulation predictions, reminders, and local backups, delivered with comprehensive documentation (`/docs`) and a GitHub repository + GitHub Actions CI/CD workflow for direct APK downloads (`/github`).

### Resolved Design Defaults (from Step 0 Survey & `/grill-me` Analysis)
- **App Name / Package**: `LunaCycle` / `de.lunacycle.app`
- **Localization**: Bilingual German (`values-de`) + English (`values` fallback / `values-en`), German-first UX, in-app language switcher (`System` / `Deutsch` / `English`) via `AppCompatDelegate.setApplicationLocales()`.
- **Feature Scope**: Full period tracking, interactive monthly calendar, daily logging, statistical predictions & analytics, reminders, plus optional toggleable NFP/fertility fields (BBT curve, cervical mucus, LH/pregnancy tests).
- **Privacy & Security**: Zero `INTERNET` permission, zero analytics/cloud, optional PIN + `BiometricPrompt` App Lock, `FLAG_SECURE` screenshot protection, discreet home & notification modes, SAF JSON backup/restore (with optional AES-256-GCM passphrase) + CSV export.
- **GitHub & APK Delivery**: Public GitHub repo (`lunacycle-android`, or next available name under `Maximilianus1110`) with GitHub Actions CI running unit/Robolectric tests + lint + building an immediately installable signed APK on every push/dispatch (`actions/upload-artifact@v4` + rolling `latest` GitHub Release asset `LunaCycle.apk`, plus tagged `v*` releases and documented release keystore signing via GitHub Secrets).

---

## Architecture

### Toolchain & SDK Alignment
- **Gradle Wrapper**: `8.14.3` (`./gradlew`, never bare system `gradle 8.8`)
- **AGP**: `8.13.2` (`compileSdk = 36`, `targetSdk = 35`, `minSdk = 26`)
- **JDK**: `21` (`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64` locally; `actions/setup-java@v4` temurin `21` on `ubuntu-24.04` in CI; Java/Kotlin bytecode target `17`)
- **Kotlin / KSP**: Kotlin `2.3.20` (`kotlin-android`, `kotlin-jvm`, `kotlin-compose`, `kotlin-serialization`), KSP `2.3.6`
- **UI & Core Libraries**: Compose BOM `2026.06.01`, Material 3, Navigation Compose `2.9.8` (type-safe `@Serializable` routes), `androidx.appcompat:appcompat:1.7.1`, `androidx.biometric:biometric:1.1.0`, `androidx.lifecycle:lifecycle-process:2.10.0`, `androidx.core:core-splashscreen:1.2.0`
- **Persistence & Background**: Room `2.8.5` (KSP + schema export), DataStore Preferences `1.3.0`, WorkManager `2.12.0`, `kotlinx-serialization-json:1.10.0`
- **DI**: Manual `AppContainer` (`AppDependencies` interface) — zero Hilt/Koin plugin overhead, deterministic `TestAppContainer` swap for headless E2E tests.
- **Testing**: JUnit `4.13.2`, `kotlinx-coroutines-test:1.11.0`, Turbine `1.2.1`, Robolectric `4.16.1`, `androidx.compose.ui:ui-test-junit4`, Room testing, WorkManager testing, `lintDebug`, `aapt2`/`apksigner` APK checks.
- **CRITICAL VM Repository Configuration**: Because direct `repo1.maven.org` / `repo.maven.apache.org` return HTTP 429 in this VM, `settings.gradle.kts` MUST place `google()` and `maven("https://maven-central.storage-download.googleapis.com/maven2/")` BEFORE `gradlePluginPortal()` and `mavenCentral()` in both `pluginManagement` and `dependencyResolutionManagement`. Additionally, Android `testOptions.unitTests.all` MUST set:
  ```kotlin
  systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2/")
  systemProperty("robolectric.dependency.repo.id", "google-mirror")
  ```

### Module Boundaries
1. **`:core:domain` (`org.jetbrains.kotlin.jvm`)**: Pure Kotlin JVM module with zero Android SDK imports. Owns domain models, cycle construction & normalization (`CycleCalculator`), rolling weighted prediction + outlier detection + ovulation/fertile window math (`PredictionEngine`), input/date validation (`DateValidator`), versioned JSON backup schema/serializer (`BackupSerializer`), and repository/clock/scheduler interfaces.
2. **`:core:data` (`com.android.library`)**: Depends only on `:core:domain`. Owns Room `CycleDatabase` (entities, type converters, DAOs, exported schemas), `CycleRepositoryImpl`, DataStore `SettingsRepositoryImpl`, `BackupManager` (atomic JSON Replace/Merge + optional AES-256-GCM encryption + UTF-8 CSV export), `PinSecurityManager` (PBKDF2/SHA-256 salted PIN hash + lock cooldown), and `NotificationHelper` + `CycleReminderWorker` + `ReminderSchedulerImpl` + `ReminderBootReceiver`.
3. **`:app` (`com.android.application`)**: Depends on `:core:domain` and `:core:data`. Owns `LunaCycleApp`, `MainActivity` (`AppCompatActivity`, edge-to-edge, `FLAG_SECURE`, `ProcessLifecycleOwner` lock), `AppContainer`, Type-safe Navigation + Bottom Bar, Material 3 theme, custom Compose `Canvas`/Grid Calendar & Charts, and all UI screens/ViewModels.

---

## Code Layout

```text
/home/antigravity/
├── PROJECT.md
├── TEST_INFRA.md                         # Owned by E2E Testing Track
├── TEST_READY.md                         # Owned by E2E Testing Track (on completion)
├── README.md                             # Owned by M5 (synced to actual implementation)
├── docs/                                 # Owned by M5
│   ├── USER_GUIDE.md
│   ├── ARCHITECTURE.md
│   ├── PREDICTION_ALGORITHM.md
│   └── PRIVACY.md
├── .github/workflows/                    # Owned by M1 (refined in M5/M6)
│   └── android-ci-release.yml
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
├── core/
│   ├── domain/
│   │   ├── build.gradle.kts
│   │   └── src/
│   │       ├── main/kotlin/de/lunacycle/core/domain/
│   │       │   ├── model/                # PeriodEpisode, DailyLog, CycleRecord, CyclePrediction, UserProfile, etc.
│   │       │   ├── engine/               # CycleCalculator, PredictionEngine, DateValidator
│   │       │   ├── backup/               # BackupPayload, BackupSerializer
│   │       │   └── repository/           # CycleRepository, SettingsRepository, ClockProvider, ReminderScheduler
│   │       └── test/kotlin/de/lunacycle/core/domain/
│   └── data/
│       ├── build.gradle.kts
│       ├── schemas/
│       └── src/
│           ├── main/kotlin/de/lunacycle/core/data/
│           │   ├── db/                   # CycleDatabase, Entities, Converters, DAOs
│           │   ├── datastore/            # SettingsRepositoryImpl
│           │   ├── security/             # PinSecurityManager, BackupCrypto
│           │   ├── repository/           # CycleRepositoryImpl, BackupManager, CsvExporter
│           │   └── worker/               # NotificationHelper, CycleReminderWorker, ReminderSchedulerImpl, ReminderBootReceiver
│           └── test/kotlin/de/lunacycle/core/data/
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/
        │   │   ├── values/               # English fallback + non-translatable tokens
        │   │   ├── values-de/            # Full German localization
        │   │   ├── values-en/            # Explicit English localization
        │   │   └── xml/                  # locales_config.xml, data_extraction_rules.xml, backup_rules.xml
        │   └── kotlin/de/lunacycle/app/
        │       ├── LunaCycleApp.kt
        │       ├── MainActivity.kt
        │       ├── di/                   # AppDependencies, DefaultAppContainer, ViewModelFactory
        │       ├── navigation/           # Routes, AppNavHost, BottomNavBar
        │       ├── ui/test/              # TestTags (stable opaque semantics contract)
        │       ├── ui/theme/             # Color, Theme, Type
        │       ├── ui/components/        # CycleRingIndicator, MonthCalendarGrid, Charts, SymptomChips, LockOverlay
        │       └── ui/screens/           # onboarding/, today/, calendar/, log/, insights/, history/, settings/, knowledge/
        └── test/kotlin/de/lunacycle/app/
            ├── unit/                     # ViewModel & component unit/Robolectric tests (Implementation Track)
            └── e2e/                      # Opaque-box E2E tests Tiers 1-4 (E2E Testing Track exclusive!) + Tier 5 (M6)
```

### Exclusive File Ownership Rules
- Implementation Track owns `core/`, `app/src/main/`, `app/src/test/kotlin/de/lunacycle/app/unit/`, `docs/`, `README.md`, `.github/workflows/`.
- E2E Testing Track owns `TEST_INFRA.md`, `TEST_READY.md`, and `app/src/test/kotlin/de/lunacycle/app/e2e/` (Wait until M1 finishes scaffolding `:app` before running Gradle tests in `app/src/test/kotlin/de/lunacycle/app/e2e/`).
- Neither track edits files owned by the other track.

---

## Feature Inventory

Every feature from Step 0 Survey (`F01`–`F63`) is assigned to a milestone below (0 unassigned):

| # | Feature | Description | Milestone | Source |
|---|---------|-------------|-----------|--------|
| F01 | Privacy-First Welcome & Offline Pledge | Introduces local-only zero-cloud promise | M4 | survey_2 |
| F02 | Medical & Contraception Disclaimer | Explicit non-medical/non-contraceptive acknowledgment | M4 | survey_2 |
| F03 | Tracking Goal Selection | General Cycle / Fertility Awareness / TTC goal choice | M4 | survey_2 |
| F04 | Initial Cycle Profile Setup | Last period, cycle/period/luteal defaults + validation | M4 | survey_2 |
| F05 | Initial Language & Reminder Opt-In | Language choice + contextual `POST_NOTIFICATIONS` opt-in | M4 | survey_2 |
| F06 | Cycle Ring & Phase Hero Card | Current cycle day, 4 phases, progress arc, empty state | M4 | survey_2 |
| F07 | Countdown & Forecast Summary | Next period / overdue countdown, fertile window, confidence | M4 | survey_2 |
| F08 | Quick Period Start / End CTA | One-tap period start/end toggle on Home with Undo | M4 | survey_2 |
| F09 | Today's Log Card & Quick-Log CTA | Today summary card + quick Daily Log launch | M4 | survey_2 |
| F10 | Cycle Regularity & Insight Banner | Contextual milestone, variability, or long-bleeding (>8d) banner | M4 | survey_2 |
| F11 | Discreet Home Mode | Neutral/masked labels on Home until tapped | M4 | survey_2 |
| F12 | Monthly Calendar Grid | Interactive HorizontalPager monthly grid, Mon/Sun start | M4 | survey_2 |
| F13 | Color-Coded Cycle State Indicators | Accessible color+shape tokens for period/predicted/fertile/ovulation/today | M4 | survey_2 |
| F14 | Day-Level Log Marker Dots | Compact semantic dots for flow/symptoms/mood/BBT/notes | M4 | survey_2 |
| F15 | Optional Cycle Day Overlay | Toggleable `ZT N` cycle day number inside calendar cells | M4 | survey_2 |
| F16 | Quick Navigation (Today & Month/Year Jump) | "Heute" jump + month/year picker dialog | M4 | survey_2 |
| F17 | Calendar Color & Symbol Legend | Persistent/expandable legend matching calendar tokens | M4 | survey_2 |
| F18 | Interactive Day Detail Sheet | Date sheet with phase info, summary, future-date guard | M4 | survey_2 |
| F19 | Multi-Day Period Calendar Edit Mode | Bulk tap-toggle multiple dates and save batch | M4 | survey_2 |
| F20 | Period Episode CRUD & Normalization | Create/edit/split/delete episodes, min gap normalization | M2 (logic) + M3 (DB) + M5 (History UI) | survey_2 |
| F21 | Flow Intensity & Spotting Distinction | Spotting vs Light/Medium/Heavy; spotting does not trigger Day 1 | M2 + M4 | survey_2 |
| F22 | Physical Symptoms Checklist | Multi-select symptoms + pain intensity slider | M2 + M4 | survey_2 |
| F23 | Mood & Energy Tracking | Multi-select moods + 1–5 energy level | M2 + M4 | survey_2 |
| F24 | Cervical Mucus / Discharge | 5-level cervical mucus selector | M2 + M4 | survey_2 |
| F25 | Basal Body Temperature (BBT) | Decimal °C/°F input, validation (34–42°C), disturbed flag | M2 + M4 | survey_2 |
| F26 | Ovulation (LH) & Pregnancy Tests | LH (Neg/Pos/Peak) & Pregnancy (Neg/Pos) logging + refinement | M2 + M4 | survey_2 |
| F27 | Intimacy, Contraception & Medication | Intimacy, pill taken, pain/supplement tags | M2 + M4 | survey_2 |
| F28 | Free-Text Daily Notes | Multi-line daily notes (up to 2000 chars) | M2 + M4 | survey_2 |
| F29 | Daily Log Search & Filter | Search notes & filter logged days by symptom/mood/flow/dates | M5 | survey_2 |
| F30 | Copy Yesterday's Symptoms | Pre-fill non-flow symptoms/meds from yesterday | M4 | survey_2 |
| F31 | Clear / Delete Day Entry | Delete daily log (and optional period day) with confirmation | M4 | survey_2 |
| F32 | Weighted Rolling Cycle Prediction | Weighted average up to 6 cycles + physiological clamping | M2 | survey_2 |
| F33 | Outlier Detection & Filtering | Exclude extreme cycles from rolling average, keep in history | M2 | survey_2 |
| F34 | Ovulation & Fertile Window Calculation | Luteal-offset math, clamping, LH/BBT refinement | M2 | survey_2 |
| F35 | Cycle Variability & Confidence Score | SD regularity badge + ±X days uncertainty band | M2 | survey_2 |
| F36 | Cycle History Timeline List | Chronological cycle bars, stats, outlier tags, edit/delete | M5 | survey_2 |
| F37 | Cycle & Period Length Trend Charts | Custom Compose Canvas charts with 21–35d reference band | M5 | survey_2 |
| F38 | BBT Temperature Curve Chart | Custom Canvas BBT chart with coverline & ovulation overlay | M5 | survey_2 |
| F39 | Symptom & Mood Frequency Analytics | Ranked symptom/mood frequency overall & by cycle phase | M5 | survey_2 |
| F40 | Categorized Notification Channels | Period, Fertility, Daily/Pill Android channels | M3 | survey_2 |
| F41 | Upcoming Period & Late Reminders | X days before predicted period + overdue + auto-suppress | M3 | survey_2 |
| F42 | Fertile Window & Ovulation Reminders | Optional fertile/ovulation reminders | M3 | survey_2 |
| F43 | Daily Log / Pill / BBT Reminder | Recurring daily reminder at chosen time | M3 | survey_2 |
| F44 | Discreet Notification Wording | Neutral lock-screen text toggle | M3 | survey_2 |
| F45 | Android 13/14+ Permission & Reboot Resilience | `POST_NOTIFICATIONS`, WorkManager safe scheduling, Boot/Time receivers | M3 + M5 (UI) | survey_2 |
| F46 | Zero-Network Offline Architecture | Zero `INTERNET` permission, no network libs, `allowBackup=false` | M1 | survey_2 |
| F47 | App Lock (PIN & BiometricPrompt) | PBKDF2/SHA-256 PIN + BiometricPrompt + ProcessLifecycleOwner timeout | M3 (PIN) + M4 (UI/Lifecycle) | survey_2 |
| F48 | Screen & App-Switcher Protection (`FLAG_SECURE`) | Window `FLAG_SECURE` toggle on MainActivity | M4 + M5 (Settings) | survey_2 |
| F49 | JSON Full Backup Export (SAF) | Versioned JSON + optional AES-256-GCM encryption via SAF | M2 (schema) + M3 (crypto/io) + M5 (SAF UI) | survey_2 |
| F50 | JSON Backup Restore / Import (SAF) | Pre-validated transactional Replace/Merge restore via SAF | M2 + M3 + M5 | survey_2 |
| F51 | CSV Export (SAF) | UTF-8 BOM CSV export of cycle history & daily logs via SAF | M3 + M5 | survey_2 |
| F52 | Complete Local Data Reset | Double-confirmation wipe of Room, DataStore & WorkManager | M3 + M5 | survey_2 |
| F53 | German-First Bilingual Localization (DE + EN) | `values-de`, `values`, `generateLocaleConfig`, `AppCompatDelegate` picker | M1 (infra) + M4/M5 (strings/UI) | survey_2 |
| F54 | Material 3 Empathetic Theme & Dark Mode | Light/Dark M3 palette, optional Dynamic Color, edge-to-edge | M1 + M5 (toggle) | survey_2 |
| F55 | Units & Calendar Format Preferences | °C/°F conversion, Mon/Sun week start, locale date formatting | M2 + M4 + M5 | survey_2 |
| F56 | Accessibility (TalkBack & Color-Blind Support) | Semantic labels, >=48dp targets, pattern+color indicators, fontScale safe | M4 + M5 | survey_2 |
| F57 | Offline Cycle Knowledge Guide (`Zykluswissen`) | Built-in educational cards on phases, NFP, prediction limits | M5 | survey_2 |
| F58 | Project `README.md` (DE/EN) | Overview, features, offline guarantee, APK download & build guide | M5 | survey_2 |
| F59 | User Guide (`docs/USER_GUIDE.md`) | Sideloading APK, onboarding, calendar, logging, backup, PIN guide | M5 | survey_2 |
| F60 | Architecture & Prediction Docs | `docs/ARCHITECTURE.md` & `docs/PREDICTION_ALGORITHM.md` | M5 | survey_2 |
| F61 | Privacy Policy & Threat Model (`docs/PRIVACY.md`) | Offline verification, permissions, crypto, backup threat model | M5 | survey_2 |
| F62 | CI Build, Test & Artifact APK Workflow | GitHub Actions tests + lint + installable APK artifact | M1 + M6 (verify) | survey_2 |
| F63 | Release APK Workflow (Direct Download) | Rolling `latest` + `v*` GitHub Release with direct `.apk` download + checksum | M1 + M5/M6 (verify live) | survey_2 |

---

## Milestones

| # | Name | Scope | Dependencies | Status |
|---|------|-------|--------------|--------|
| M1 | Scaffold, Theme, Manifest & CI/APK Workflow | Gradle wrapper `8.14.3`, Google Maven Central mirror in `settings.gradle.kts`, `libs.versions.toml`, `:core:domain`, `:core:data`, `:app` skeletons, Material 3 theme, `AppCompatActivity` `MainActivity` stub, offline `AndroidManifest.xml` (no `INTERNET`), `locales_config.xml` + base `values`/`values-de` strings, `TestTags` & `AppDependencies` contracts, `.github/workflows/android-ci-release.yml`, smoke build/test/lint gate | none | DONE (conv: `012276f052e2802ff442624eaac310a4`; APK/lint/unit verified) |
| M2 | Domain Models, Cycle & Prediction Engine, Backup Schema (`:core:domain`) | Pure JVM models, `CycleCalculator` (spotting vs flow, min separation gap, chronological rebuild), `PredictionEngine` (weighted rolling avg, outlier exclusion, fertile/ovulation clamping, confidence/SD, overdue, LH/BBT shift), `DateValidator`, `BackupSerializer`, interfaces + comprehensive JVM unit tests | M1 | DONE (conv: `e64cb2a6d828fdec33e38d1c2df70318`; 37/37 domain tests) |
| M3 | Data Layer, Security & Reminder Workers (`:core:data`) | Room `2.8.5` (`CycleDatabase`, DAOs, converters, exported schemas), `CycleRepositoryImpl`, DataStore `SettingsRepositoryImpl`, `PinSecurityManager` (PBKDF2/SHA-256 + cooldown), `BackupManager` (transactional JSON Replace/Merge + AES-256-GCM + CSV export), `NotificationHelper` + `CycleReminderWorker` + `ReminderSchedulerImpl` + `ReminderBootReceiver` + Robolectric/in-memory DB/WorkManager tests | M1, M2 | IN_PROGRESS (conv: `de3a287862c5bcea6158b0e5132ab60d`) |
| M4 | Core App UI: DI, Navigation, Onboarding, Today, Calendar & Daily Log (`:app`) | `LunaCycleApp`, `AppContainer` + `TestAppContainer` test hook, `MainActivity` (`FLAG_SECURE`, `ProcessLifecycleOwner` PIN+`BiometricPrompt` lock), Navigation + BottomBar, Onboarding (F01–F05), Today Dashboard (F06–F11), Monthly Calendar Grid + Day Detail + Multi-day Period Edit (F12–F19), Daily Log Sheet (F21–F28, F30–F31) + unit & Robolectric Compose UI tests | M1, M2, M3 | PLANNED |
| M5 | Insights, History, Settings, Knowledge Guide, Docs & GitHub Repo Delivery | Insights charts (F37–F39), History Timeline + Period CRUD + Search/Filter (F20, F29, F36), Full Settings + SAF Export/Import + Data Reset (F45, F48–F55), Offline Knowledge Guide (F57), complete `/docs` (`README.md`, `USER_GUIDE.md`, `ARCHITECTURE.md`, `PREDICTION_ALGORITHM.md`, `PRIVACY.md`), create & push GitHub repo via `gh`, verify live GitHub Actions workflow + APK release download | M4 | PLANNED |
| M6 | Final Milestone: E2E Tiers 1–4 Pass + Tier 5 Adversarial Hardening + Final Release | Phase 1: Pass 100% E2E tests (`TEST_READY.md`) sequentially by Tier 1 -> 2 -> 3 -> 4 (`lintDebug`, `assembleDebug`, `assembleRelease`, `aapt2`, `apksigner`). Phase 2: Dedicated Tier 5 Challenger-driven adversarial coverage hardening. Final push & verification of GitHub Release APK | M5, `TEST_READY.md` | PLANNED |
| E2E | E2E Testing Track (Parallel) | Create `TEST_INFRA.md`, design & implement opaque-box 4-tier E2E suite in `app/src/test/kotlin/de/lunacycle/app/e2e/` covering all `F01`–`F63` (progressive tiering, Robolectric + `composeTestRule` + `TestAppContainer`), publish `TEST_READY.md` | M1 (for Gradle run) | IN_PROGRESS (conv: `31fdc639b66079206cdad54b7ee08949`) |

---

## Interface Contracts

### 1. `:core:domain` Public Contract
- Package: `de.lunacycle.core.domain`
- `ClockProvider`: `fun today(): LocalDate`, `fun nowInstant(): Instant`
- `CycleRepository`:
  - `fun observeEpisodes(): Flow<List<PeriodEpisode>>`
  - `fun observeDailyLogs(): Flow<List<DailyLog>>`
  - `fun observeDailyLog(date: LocalDate): Flow<DailyLog?>`
  - `suspend fun togglePeriodDay(date: LocalDate, defaultDurationDays: Int)`
  - `suspend fun upsertPeriodEpisode(episode: PeriodEpisode)`
  - `suspend fun savePeriodDatesBatch(selectedPeriodDates: Set<LocalDate>, rangeStart: LocalDate, rangeEnd: LocalDate)`
  - `suspend fun deletePeriodEpisode(id: Long)`
  - `suspend fun saveDailyLog(log: DailyLog)`
  - `suspend fun deleteDailyLog(date: LocalDate)`
  - `suspend fun clearAllCycleData()`
- `SettingsRepository`:
  - `fun observeSettings(): Flow<UserSettings>`
  - `suspend fun updateSettings(transform: (UserSettings) -> UserSettings)`
  - `suspend fun resetSettings()`
- `ReminderScheduler`:
  - `suspend fun reconcileReminders(settings: UserSettings, prediction: CyclePrediction?)`
  - `suspend fun cancelAllReminders()`

### 2. `:app` DI & E2E Testability Contract
- `AppDependencies` interface (in `de.lunacycle.app.di`): exposes `clockProvider`, `cycleRepository`, `settingsRepository`, `reminderScheduler`, `backupManager`, `pinSecurityManager`, `cycleCalculator`, `predictionEngine`.
- `LunaCycleApp` exposes `var appDependenciesOverride: AppDependencies?` (or `@VisibleForTesting` setter) so Robolectric E2E tests in `de.lunacycle.app.e2e` can inject a clean in-memory `TestAppContainer` per test case without touching production code.
- `TestTags` object (in `de.lunacycle.app.ui.test.TestTags`): stable semantic tags for opaque-box UI driving (e.g. `ONBOARDING_DISCLAIMER_CHECK`, `ONBOARDING_FINISH_BTN`, `NAV_TODAY`, `NAV_CALENDAR`, `NAV_INSIGHTS`, `NAV_SETTINGS`, `TODAY_CYCLE_DAY`, `TODAY_QUICK_PERIOD_BTN`, `CALENDAR_GRID`, `CALENDAR_DAY_PREFIX + isoDate`, `CALENDAR_TODAY_BTN`, `DAILY_LOG_SAVE_BTN`, `SETTINGS_LANGUAGE_SELECT`, `LOCK_PIN_INPUT`, etc.).

### 3. Privacy & Manifest Contract
- `app/src/main/AndroidManifest.xml` MUST NOT declare `android.permission.INTERNET` or `ACCESS_NETWORK_STATE`.
- `android:allowBackup="false"` with explicit `dataExtractionRules` / `fullBackupContent` excluding Room DB and DataStore.
- `MainActivity` extends `androidx.appcompat.app.AppCompatActivity` for backward-compatible `AppCompatDelegate.setApplicationLocales()`.

### 4. GitHub Actions APK Delivery Contract
- `.github/workflows/android-ci-release.yml`:
  - Triggers on `push` (`main`, `tags: ['v*']`), `pull_request` (`main`), and `workflow_dispatch`.
  - Runs `./gradlew :core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest lintDebug assembleDebug`.
  - Produces an immediately installable signed `LunaCycle.apk` (uses release keystore from GitHub Secrets `ANDROID_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` when configured; falls back cleanly to installable debug-signed APK `LunaCycle.apk` so downloads NEVER fail Android installation with "unsigned package").
  - Uploads workflow artifact via `actions/upload-artifact@v4` AND publishes/updates GitHub Release via `softprops/action-gh-release@v2` (`permissions: contents: write`) so `https://github.com/Maximilianus1110/<repo>/releases/latest/download/LunaCycle.apk` always provides a direct 1-click APK download.
