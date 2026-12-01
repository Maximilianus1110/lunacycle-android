# LunaCycle E2E Test Infrastructure (`TEST_INFRA.md`)

**Track**: E2E Testing Track (Dual Track — Opaque-Box & Requirement-Driven)  
**Package**: `de.lunacycle.app.e2e`  
**Fixtures**: `app/src/test/resources/e2e/`  
**Basis**:
- `/home/antigravity/.agents/teamwork/ORIGINAL_REQUEST.md`
- `/home/antigravity/PROJECT.md` (§ Feature Inventory `F01`–`F63`, § Interface Contracts)
- `/home/antigravity/.agents/teamwork/teamwork_preview_spec_miner_survey_2/handoff.md` (`E01`–`E22`)
- `/home/antigravity/.agents/teamwork/teamwork_preview_explorer_survey_3/handoff.md` (4-Tier Headless Strategy)

---

## 1. Philosophy, Opaque-Box Contract & Ownership

### 1.1 Opaque-Box Discipline
1. **Requirement-Driven Only**: Every E2E test in `app/src/test/kotlin/de/lunacycle/app/e2e/` is derived strictly from `ORIGINAL_REQUEST.md`, `PROJECT.md § Feature Inventory` (`F01`–`F63`), `PROJECT.md § Interface Contracts`, and `survey_2` edge cases (`E01`–`E22`). Tests MUST NOT mirror internal ViewModel/DAO implementation details.
2. **Public Surfaces Only**:
   - **UI Surface**: `MainActivity` driven via `createAndroidComposeRule<MainActivity>()` (and `createEmptyComposeRule()` + `ActivityScenario` where distinct cold-start seeds are needed), using `de.lunacycle.app.ui.test.TestTags`, semantic `contentDescription`s, accessibility bounds, and localized German/English text (`values-de` / `values`).
   - **Contract Surface**: `AppDependencies`, `LunaCycleApp.appDependenciesOverride`, `ClockProvider`, `CycleRepository`, `SettingsRepository`, `ReminderScheduler`, `BackupManager`, `PinSecurityManager`, `CycleCalculator`, `PredictionEngine`, `DateValidator`, `BackupSerializer`.
   - **OS Boundary Surface**: Real `Room.inMemoryDatabaseBuilder` (never mocked repositories), real `DataStore` in JUnit `TemporaryFolder`, `WorkManagerTestInitHelper` + `TestListenableWorkerBuilder`, `ShadowNotificationManager`, `ShadowAlarmManager`, `ShadowBiometricManager`, `ShadowApplication` permissions, `MainActivity.window.attributes.flags` (`FLAG_SECURE`), `AppCompatDelegate.getApplicationLocales()`, `RuntimeEnvironment.setFontScale(...)`, SAF stream hooks, `AndroidManifest.xml`, `docs/*.md`, `.github/workflows/*.yml`, and `/opt/android-sdk/build-tools/35.0.0/{aapt2,apksigner}`.
3. **Forbidden in `e2e/`**:
   - Zero direct imports of Room `@Entity` / `@Dao` classes, private ViewModel state classes, or internal UI helper state.
   - Zero mocking frameworks (`Mockito`/`MockK`) replacing `CycleRepository`, `SettingsRepository`, `CycleCalculator`, `PredictionEngine`, or `BackupManager`.
   - Zero `@Ignore`, disabled assertions, or tautological checks.

### 1.2 Exclusive Write Ownership
- **E2E Testing Track owns**: `/home/antigravity/TEST_INFRA.md`, `/home/antigravity/TEST_READY.md` (published upon full completion & verification), `app/src/test/kotlin/de/lunacycle/app/e2e/`, and `app/src/test/resources/e2e/`.
- **Implementation Track owns**: `settings.gradle.kts`, `build.gradle.kts`, `gradle/**`, `core/`, `app/src/main/`, `app/src/test/kotlin/de/lunacycle/app/unit/`, `docs/`, `README.md`, `.github/workflows/`.
- **Coordination Gate**: E2E Kotlin compilation/execution waits until M1 scaffolding (and respective M2–M5 modules/contracts) land from the Implementation Track.

---

## 2. Test Harness Architecture (`app/src/test/kotlin/de/lunacycle/app/e2e/harness/`)

```text
app/src/test/kotlin/de/lunacycle/app/e2e/harness/
├── FakeClockProvider.kt        # Mutable deterministic ClockProvider (LocalDate + Instant + ZoneId)
├── TestAppContainer.kt         # Implements AppDependencies with real Room/DataStore/Engine/Workers
├── E2eTestRule.kt              # JUnit TestRule managing setup, WorkManager, fontScale & teardown isolation
└── E2eTestHarness.kt           # Opaque-box UI + seeding + SAF/Biometric/Lifecycle boundary helpers
```

### 2.1 `TestAppContainer` & `FakeClockProvider`
- **`FakeClockProvider : ClockProvider`**:
  - Maintains mutable `instant: Instant` and `zoneId: ZoneId` (default `2026-05-15T09:00:00Z`, `ZoneId.of("Europe/Berlin")`).
  - `today()` derives strictly from `instant.atZone(zoneId).toLocalDate()` so `today()` and `nowInstant()` stay synchronized.
  - Exposes `setToday(date: LocalDate, time: LocalTime = LocalTime.of(9, 0))`, `advanceDays(days: Long)`, `advance(duration: Duration)`, and `setZoneId(zoneId: ZoneId)` (for `E01` DST and `E02` timezone travel).
- **`TestAppContainer : AppDependencies`**:
  - `database`: `Room.inMemoryDatabaseBuilder(context, CycleDatabase::class.java).allowMainThreadQueries().build()`.
  - `dataStore`: `PreferenceDataStoreFactory.create(scope = dataStoreScope, produceFile = { tempFolder.newFile("settings_${UUID.randomUUID()}.preferences_pb") })`.
  - Real `CycleCalculator()`, `PredictionEngine()`, `CycleRepositoryImpl`, `SettingsRepositoryImpl(dataStore)`, `ReminderSchedulerImpl`, `BackupManager`, `PinSecurityManager`.

### 2.2 Lifecycle Ordering (`RuleChain`) & Clean Test Isolation
Because JUnit `createAndroidComposeRule<MainActivity>()` launches `MainActivity` inside its own `Rule` wrapper before `@Before` executes, `E2eTestRule` wraps `composeRule` via `RuleChain`:

```kotlin
private val tempFolder = TemporaryFolder()
private val harnessRule = E2eTestRule(tempFolder = tempFolder, initialDate = LocalDate.of(2026, 5, 15))
val composeRule = createAndroidComposeRule<MainActivity>()

@get:Rule
val ruleChain: RuleChain = RuleChain
    .outerRule(tempFolder)
    .around(harnessRule)
    .around(composeRule)
```

For tests within the same class requiring distinct pre-launch seeds (e.g., Onboarding vs pre-seeded PIN lock), `E2eTestHarness` also supports `createEmptyComposeRule()` + `ActivityScenario.launch(MainActivity::class.java)` after `preLaunchSeed`.

**Teardown Isolation (`finally` block in `E2eTestRule.finished()`)**:
1. `LunaCycleApp.appDependenciesOverride = null`
2. `AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())`
3. `RuntimeEnvironment.setFontScale(1.0f)`
4. Clear `ShadowNotificationManager` / `NotificationManagerCompat.from(context).cancelAll()` & reset permissions
5. `WorkManager.getInstance(context).cancelAllWork().result.get()`
6. Cancel `dataStoreScope`, clear test `SharedPreferences`, `database.close()`
7. `TemporaryFolder` cleanup

### 2.3 Required Implementation Track Interface Alignments (for M1/M3/M4)
To keep E2E tests 100% opaque-box with zero production-code workarounds:
1. **`LunaCycleApp.appDependenciesOverride`**: `@VisibleForTesting var appDependenciesOverride: AppDependencies? = null` on `LunaCycleApp.Companion`; `LunaCycleApp.dependencies` resolves `appDependenciesOverride ?: defaultDependencies` dynamically.
2. **`SettingsRepositoryImpl`**: Accepts `DataStore<Preferences>` via constructor so `TestAppContainer` injects an isolated `TemporaryFolder` file.
3. **`PinSecurityManager`**: Uses pure JVM `PBKDF2WithHmacSHA256` + injectable `SharedPreferences`/`DataStore` + `ClockProvider` (Robolectric-safe without requiring hardware `AndroidKeyStore`), and holds instance-scoped lock state (`isLocked`, `lastBackgroundTimestamp`) inside `AppDependencies` (never a process-wide Kotlin `object` singleton).
4. **Calendar Cell Semantics**: Every day node `TestTags.CALENDAR_DAY_PREFIX + isoDate` exposes structured `contentDescription` / semantic state containing date, cycle day (`ZT N`), cycle state (`PERIOD_LOGGED`, `PERIOD_PREDICTED`, `FERTILE`, `OVULATION`, `OVERDUE`, `NONE`), and marker dot summary (`FLOW`, `SYMPTOM`, `MOOD`, `BBT`, `NOTE`) for both UI assertion and TalkBack verification (`F56`).
5. **Stable `TestTags` (`de.lunacycle.app.ui.test.TestTags`)**:
   - *Mandatory from `PROJECT.md`*: `ONBOARDING_DISCLAIMER_CHECK`, `ONBOARDING_FINISH_BTN`, `NAV_TODAY`, `NAV_CALENDAR`, `NAV_INSIGHTS`, `NAV_SETTINGS`, `TODAY_CYCLE_DAY`, `TODAY_QUICK_PERIOD_BTN`, `CALENDAR_GRID`, `CALENDAR_DAY_PREFIX`, `CALENDAR_TODAY_BTN`, `DAILY_LOG_SAVE_BTN`, `SETTINGS_LANGUAGE_SELECT`, `LOCK_PIN_INPUT`.
   - *Extended opaque-box tags*:
     - **Onboarding**: `ONBOARDING_SCREEN`, `ONBOARDING_WELCOME_NEXT_BTN`, `ONBOARDING_DISCLAIMER_NEXT_BTN`, `ONBOARDING_GOAL_PREFIX`, `ONBOARDING_LAST_PERIOD_BTN`, `ONBOARDING_CYCLE_LENGTH_INPUT`, `ONBOARDING_PERIOD_LENGTH_INPUT`, `ONBOARDING_LUTEAL_LENGTH_INPUT`, `ONBOARDING_UNSURE_PRESET_BTN`, `ONBOARDING_PROFILE_ERROR`, `ONBOARDING_LANG_PREFIX`, `ONBOARDING_REMINDER_SWITCH`.
     - **Today**: `TODAY_SCREEN`, `TODAY_PHASE_BADGE`, `TODAY_EMPTY_STATE_CTA`, `TODAY_COUNTDOWN_TEXT`, `TODAY_FERTILE_WINDOW_TEXT`, `TODAY_CONFIDENCE_BADGE`, `TODAY_LOG_CARD`, `TODAY_QUICK_LOG_BTN`, `TODAY_INSIGHT_BANNER`, `TODAY_INSIGHT_DISMISS_BTN`, `TODAY_DISCREET_TOGGLE`, `TODAY_DISCREET_MASK`.
     - **Calendar & Day Detail**: `CALENDAR_SCREEN`, `CALENDAR_MONTH_HEADER`, `CALENDAR_PREV_MONTH_BTN`, `CALENDAR_NEXT_MONTH_BTN`, `CALENDAR_MONTH_PICKER_DIALOG`, `CALENDAR_LEGEND_TOGGLE`, `CALENDAR_LEGEND_CARD`, `CALENDAR_EDIT_PERIODS_BTN`, `CALENDAR_EDIT_SAVE_BTN`, `CALENDAR_EDIT_CANCEL_BTN`, `DAY_DETAIL_SHEET`, `DAY_DETAIL_FUTURE_NOTICE`, `DAY_DETAIL_EDIT_LOG_BTN`, `DAY_DETAIL_TOGGLE_PERIOD_BTN`.
     - **Daily Log**: `DAILY_LOG_SHEET`, `DAILY_LOG_FLOW_PREFIX`, `DAILY_LOG_SYMPTOM_PREFIX`, `DAILY_LOG_PAIN_SLIDER`, `DAILY_LOG_MOOD_PREFIX`, `DAILY_LOG_ENERGY_PREFIX`, `DAILY_LOG_MUCUS_PREFIX`, `DAILY_LOG_BBT_INPUT`, `DAILY_LOG_BBT_DISTURBED_CHECK`, `DAILY_LOG_BBT_ERROR`, `DAILY_LOG_LH_PREFIX`, `DAILY_LOG_PREGNANCY_PREFIX`, `DAILY_LOG_INTIMACY_PREFIX`, `DAILY_LOG_PILL_CHECK`, `DAILY_LOG_MED_PREFIX`, `DAILY_LOG_NOTE_INPUT`, `DAILY_LOG_COPY_YESTERDAY_BTN`, `DAILY_LOG_DELETE_BTN`, `DAILY_LOG_DELETE_CONFIRM_BTN`.
     - **Insights & History**: `INSIGHTS_SCREEN`, `INSIGHTS_AVG_CYCLE`, `INSIGHTS_AVG_PERIOD`, `INSIGHTS_REGULARITY_BADGE`, `INSIGHTS_UNCERTAINTY_BAND`, `INSIGHTS_TREND_CHART`, `INSIGHTS_BBT_CHART`, `INSIGHTS_BBT_COVERLINE`, `INSIGHTS_SYMPTOM_STATS`, `INSIGHTS_OPEN_HISTORY_BTN`, `HISTORY_SCREEN`, `HISTORY_CYCLE_LIST`, `HISTORY_CYCLE_ITEM_PREFIX`, `HISTORY_OUTLIER_BADGE_PREFIX`, `HISTORY_EPISODE_ADD_BTN`, `HISTORY_EPISODE_EDIT_BTN_PREFIX`, `HISTORY_EPISODE_DELETE_BTN_PREFIX`, `HISTORY_SEARCH_INPUT`, `HISTORY_FILTER_CHIP_PREFIX`, `HISTORY_SEARCH_EMPTY`.
     - **Settings, Lock & Knowledge**: `SETTINGS_SCREEN`, `SETTINGS_PERIOD_REMINDER_SWITCH`, `SETTINGS_PERIOD_REMINDER_DAYS`, `SETTINGS_FERTILE_REMINDER_SWITCH`, `SETTINGS_OVULATION_REMINDER_SWITCH`, `SETTINGS_DAILY_REMINDER_SWITCH`, `SETTINGS_DAILY_REMINDER_TIME_BTN`, `SETTINGS_DISCREET_NOTIF_SWITCH`, `SETTINGS_NOTIF_PERMISSION_CARD`, `SETTINGS_DISCREET_HOME_SWITCH`, `SETTINGS_CYCLE_DAY_OVERLAY_SWITCH`, `SETTINGS_PIN_LOCK_SWITCH`, `SETTINGS_PIN_TIMEOUT_SELECT`, `SETTINGS_BIOMETRIC_SWITCH`, `SETTINGS_FLAG_SECURE_SWITCH`, `SETTINGS_EXPORT_JSON_BTN`, `SETTINGS_IMPORT_JSON_BTN`, `SETTINGS_EXPORT_CSV_BTN`, `SETTINGS_BACKUP_PASSWORD_INPUT`, `SETTINGS_IMPORT_MODE_REPLACE`, `SETTINGS_IMPORT_MODE_MERGE`, `SETTINGS_IMPORT_CONFIRM_BTN`, `SETTINGS_RESET_DATA_BTN`, `SETTINGS_RESET_CONFIRM_1_BTN`, `SETTINGS_RESET_CONFIRM_2_BTN`, `SETTINGS_LANGUAGE_OPTION_PREFIX`, `SETTINGS_THEME_SELECT`, `SETTINGS_DYNAMIC_COLOR_SWITCH`, `SETTINGS_TEMP_UNIT_SELECT`, `SETTINGS_WEEK_START_SELECT`, `SETTINGS_KNOWLEDGE_BTN`, `KNOWLEDGE_SCREEN`, `KNOWLEDGE_CARD_PREFIX`, `LOCK_OVERLAY`, `LOCK_PIN_SUBMIT_BTN`, `LOCK_PIN_ERROR`, `LOCK_BIOMETRIC_BTN`.

---

## 3. Verification Channels & Package Layout

| Channel | Mechanism | Scope |
|---|---|---|
| **Ch-UI** | Robolectric `4.16.1` (`@Config(sdk = [35], qualifiers = "de-rDE")` / `"en-rUS"`), `createAndroidComposeRule<MainActivity>()`, `TestAppContainer` | `F01`–`F31`, `F36`–`F39`, `F47`–`F48`, `F52`–`F57` |
| **Ch-BG** | `TestAppContainer` + `WorkManagerTestInitHelper`, `TestListenableWorkerBuilder`, `ShadowNotificationManager`, `ShadowAlarmManager`, `ShadowApplication`, `ShadowBiometricManager`, `ProcessLifecycleOwner`, SAF streams | `F32`–`F35`, `F40`–`F45`, `F47`, `F49`–`F52`, `E01`–`E02`, `E05`–`E06`, `E11`–`E20` |
| **Ch-STR** | Structural assertions on `AndroidManifest.xml`, `res/values*/strings.xml`, `locales_config.xml`, `proguard-rules.pro`, `README.md`, `docs/*.md`, `.github/workflows/*.yml`, plus `aapt2` & `apksigner` APK inspection | `F46`, `F53` (XML parity), `F58`–`F63`, `E22` |

```text
app/src/test/kotlin/de/lunacycle/app/e2e/
├── harness/
│   ├── FakeClockProvider.kt
│   ├── TestAppContainer.kt
│   ├── E2eTestRule.kt
│   └── E2eTestHarness.kt
├── tier1/
│   ├── Tier1OnboardingE2eTest.kt          # T1-ONB-01..05 (F01–F05)
│   ├── Tier1HomeDashboardE2eTest.kt       # T1-HOME-01..06 (F06–F11)
│   ├── Tier1CalendarE2eTest.kt            # T1-CAL-01..06 (F12–F19)
│   ├── Tier1DailyLoggingE2eTest.kt        # T1-LOG-01..07 (F20–F31)
│   ├── Tier1PredictionAnalyticsE2eTest.kt # T1-PRED-01..06 (F32–F39)
│   ├── Tier1RemindersE2eTest.kt           # T1-REM-01..05 (F40–F45)
│   ├── Tier1PrivacyBackupE2eTest.kt       # T1-SEC-01..07 (F46–F52)
│   ├── Tier1LocalizationA11yE2eTest.kt    # T1-LOC-01..05 (F53–F57)
│   └── Tier1DocsAndCiE2eTest.kt           # T1-DOC-01..05 (F58–F63)
├── tier2/
│   ├── Tier2OnboardingBoundaryE2eTest.kt  # T2-ONB-01..05 (E15)
│   ├── Tier2HomeBoundaryE2eTest.kt        # T2-HOME-01..05 (E08–E10)
│   ├── Tier2CalendarBoundaryE2eTest.kt    # T2-CAL-01..05 (E01–E03, E07)
│   ├── Tier2LoggingBoundaryE2eTest.kt     # T2-LOG-01..06 (E04–E06, E14)
│   ├── Tier2PredictionBoundaryE2eTest.kt  # T2-PRED-01..05 (E11–E13)
│   ├── Tier2RemindersBoundaryE2eTest.kt   # T2-REM-01..05 (E15–E17)
│   ├── Tier2PrivacyBackupBoundaryE2eTest.kt # T2-SEC-01..06 (E18–E20)
│   ├── Tier2LocalizationBoundaryE2eTest.kt # T2-LOC-01..05 (E21)
│   └── Tier2DocsAndCiBoundaryE2eTest.kt   # T2-DOC-01..05 (E22)
├── tier3/
│   ├── T3_OnboardingBackupResetImportTest.kt
│   ├── T3_CalendarBulkEditHistoryRefreshTest.kt
│   ├── T3_FertilityNfpBbtUnitsCsvTest.kt
│   ├── T3_PrivacyAppLockRotationDiscreetTest.kt
│   ├── T3_DailyLogCopySearchClearConsistencyTest.kt
│   ├── T3_DstTimezoneLeapYearCalendarTest.kt
│   ├── T3_NotificationPermissionExactAlarmFallbackTest.kt
│   └── T3_ThemeFontScaleAccessibilityTest.kt
└── tier4/
    ├── T4_S1_RegularCycleFourMonthJourneyTest.kt
    ├── T4_S2_IrregularStressOutlierJourneyTest.kt
    ├── T4_S3_FertilityNfpTtcJourneyTest.kt
    ├── T4_S4_PrivacySecurityEncryptedBackupJourneyTest.kt
    └── T4_S5_BackupMigrationCsvDoctorBilingualResetJourneyTest.kt
```

---

## 4. Tier 1 — Feature Coverage (`52` Cases Across `9` Areas, 100% of `F01`–`F63`)

### Area 1: Onboarding (`F01`–`F05`) — 5 Tests
| ID | Features | Channel | Specification & Observable Assertions |
|---|---|---|---|
| `T1-ONB-01` | `F01` | `Ch-UI` | Cold start (`de-rDE`): Welcome screen presents 100% local/zero-cloud/zero-tracking pledge; tapping Next advances to Disclaimer. |
| `T1-ONB-02` | `F02` | `Ch-UI` | Disclaimer step blocks progression while `ONBOARDING_DISCLAIMER_CHECK` is unchecked; checking enables Next and persists `disclaimerAccepted == true`. |
| `T1-ONB-03` | `F03` | `Ch-UI` | Goal step persists General / Fertility / TTC choice in `UserSettings` and configures default visible dashboard/NFP fields accordingly. |
| `T1-ONB-04` | `F04` | `Ch-UI` | Enter last period `2026-05-05` (`today = 2026-05-15`), `30/4/13`; test `"Weiß nicht / Standard"` reset to `28/5/14`; re-enter `30/4/13` and finish -> navigates to Today (`ZT 11`), episode persisted. |
| `T1-ONB-05` | `F05` | `Ch-UI`+`Ch-BG` | Grant `POST_NOTIFICATIONS`, select `English`, toggle period reminder ON, finish -> `AppCompatDelegate.getApplicationLocales()` = `"en"`, English UI renders, `WorkManager` enqueues period reminder. |

### Area 2: Home / Dashboard (`F06`–`F11`) — 6 Tests
| ID | Features | Channel | Specification & Observable Assertions |
|---|---|---|---|
| `T1-HOME-01` | `F06` | `Ch-UI` | Advance `ClockProvider` across Cycle Days 2, 8, 14, 22 (`28d` cycle) -> asserts `ZT 2/8/14/22`, phases (`Menstruation`, `Follikelphase`, `Eisprungphase`, `Lutealphase`), and valid ring progress semantics. |
| `T1-HOME-02` | `F07` | `Ch-UI` | Seed 3 regular `28d` cycles; `today = 2026-05-11` -> displays `"Periode in 18 Tagen"`, fertile window dates, predicted ovulation date, and confidence badge. |
| `T1-HOME-03` | `F08` | `Ch-UI` | Tap `TODAY_QUICK_PERIOD_BTN` -> tap snackbar `"Rückgängig"` (episode removed) -> tap again -> tap `"Periode beendet"` -> single clean episode persisted without duplicates. |
| `T1-HOME-04` | `F09` | `Ch-UI` | Empty Today log card shows prompt -> launch Quick-Log, save `Krämpfe` + `Reizbar` + `36.50` -> Today log card immediately summarizes saved entries. |
| `T1-HOME-05` | `F10` | `Ch-UI` | Seed 3 completed cycles -> `3+ Zyklen` insight banner visible; dismissing hides banner persistently across tab navigation. |
| `T1-HOME-06` | `F11` | `Ch-UI` | Enable Discreet Home Mode -> explicit terms (`Periode`, `Menstruation`, `Eisprung`, `Fruchtbar`) absent from Today semantics until tapped; disabling restores labels. |

### Area 3: Calendar View (`F12`–`F19`) — 6 Tests
| ID | Features | Channel | Specification & Observable Assertions |
|---|---|---|---|
| `T1-CAL-01` | `F12`, `F16` | `Ch-UI` | Monday-first `Mo..So` grid, advance to `2026-07`, tap `CALENDAR_TODAY_BTN` returning to `2026-05-15`, open month/year picker to jump to `2026-01`. |
| `T1-CAL-02` | `F13`, `F17` | `Ch-UI` | Verify semantic cycle states for logged period, predicted period, fertile window, ovulation, today highlight, logged-period precedence over predictions, and matching Legend (`F17`). |
| `T1-CAL-03` | `F14` | `Ch-UI` | Day with 6 log types renders compact capped indicators (`<= 4` / `+` overflow) without clipping; note-only day renders 1 marker; unlogged day renders 0 markers. |
| `T1-CAL-04` | `F15` | `Ch-UI` | Toggle Cycle Day Overlay ON -> `ZT 1` (`05-01`) and `ZT 14` (`05-14`) exposed; toggle OFF -> hidden cleanly. |
| `T1-CAL-05` | `F18` | `Ch-UI` | Tap logged day `2026-05-12` -> Day Detail Sheet displays localized date, cycle day, phase, symptom/note summary, and edit actions. |
| `T1-CAL-06` | `F19` | `Ch-UI` | Multi-day Period Edit Mode: toggle `05-17..19` + Cancel (no change); re-enter, toggle `05-17..19` + Save -> single contiguous `PeriodEpisode` saved & rendered. |

### Area 4: Period & Daily Logging (`F20`–`F31`) — 7 Tests
| ID | Features | Channel | Specification & Observable Assertions |
|---|---|---|---|
| `T1-LOG-01` | `F20` | `Ch-UI` | CRUD lifecycle: extend `04-01..04-04` with `04-05` (merges cleanly), shorten to `04-03`, delete with confirmation -> cycle history recalculates. |
| `T1-LOG-02` | `F21` | `Ch-UI` | Save `Schmierblutung` on `05-10` -> `DailyLog` stored, **0** `PeriodEpisode`s created; save `Mittel` on `05-11` -> triggers `PeriodEpisode` Day 1 = `05-11`. |
| `T1-LOG-03` | `F22`, `F23` | `Ch-UI` | Multi-select symptoms (`Krämpfe`, `Kopfschmerzen`, `Müdigkeit`) + pain `2` + moods (`Reizbar`, `Sensibel`) + energy `2` persist and restore on reopen. |
| `T1-LOG-04` | `F24`–`F26` | `Ch-UI` | Save cervical mucus `Spinnbar / Eiweißartig`, BBT `36.45` (not disturbed), LH `Peak`, Pregnancy `Negativ` -> exact fields persisted. |
| `T1-LOG-05` | `F27`, `F28` | `Ch-UI` | Save intimacy (`Geschützt`), `Pille eingenommen`, `Magnesium`, multi-line note (`"Line 1\nLine 2"`) with live char counter. |
| `T1-LOG-06` | `F29` | `Ch-UI` | Search notes (`"Arzt"`), filter by symptom (`Krämpfe`), verify empty-state `"Keine passenden Einträge gefunden"` for unmatched query. |
| `T1-LOG-07` | `F30`, `F31` | `Ch-UI` | `"Wie gestern"` pre-fills non-flow symptoms/meds without copying flow; `"Eintrag löschen"` + confirm removes `DailyLog` and calendar marker. |

### Area 5: Prediction & Analytics (`F32`–`F39`) — 6 Tests
| ID | Features | Channel | Specification & Observable Assertions |
|---|---|---|---|
| `T1-PRED-01` | `F32`, `F34` | `Ch-BG`+`Ch-UI` | Weighted rolling average over 6 cycles `[26,27,28,29,30,30]` weights recent higher (`29d`), ovulation = `nextStart - luteal`, fertile `[ov-5, ov+1]`, projected cycles clamped `[15..60]`. |
| `T1-PRED-02` | `F33` | `Ch-BG`+`Ch-UI` | `[28, 29, 28, 52, 28, 29]` flags `52d` as outlier in History and excludes it from rolling average (`28–29d`). |
| `T1-PRED-03` | `F34` | `Ch-BG` | `LH.PEAK` + 3-over-6 elevated BBT (`36.75..36.82` over `36.30..36.40`) sets `ovulationConfirmed == true` and refines ovulation date. |
| `T1-PRED-04` | `F35` | `Ch-BG`+`Ch-UI` | Cohorts verify `"Noch wenige Daten"` (`<2` cycles), `Regelmäßig` (`SD<=3`), `Leicht schwankend` (`3<SD<=7`), and `Unregelmäßig` (`SD>7`) + `±X Tage` band. |
| `T1-PRED-05` | `F36`, `F37` | `Ch-UI` | History Timeline renders chronological cycles + bars + detail tap; Trend Charts render cycle/period series + `21–35 Tage` reference band. |
| `T1-PRED-06` | `F38`, `F39` | `Ch-UI` | BBT Temperature Chart renders points + coverline/ovulation overlay; Symptom/Mood Analytics ranks frequencies overall & by cycle phase. |

### Area 6: Reminders & Notifications (`F40`–`F45`) — 5 Tests
| ID | Features | Channel | Specification & Observable Assertions |
|---|---|---|---|
| `T1-REM-01` | `F40` | `Ch-BG` | Startup idempotently registers all 3 categorized channels (`Perioden-Erinnerungen`, `Fruchtbarkeit & Eisprung`, `Tägliche Erinnerung / Pille`). |
| `T1-REM-02` | `F41` | `Ch-BG` | `daysBefore = 2` fires Period channel notification before predicted start; logging period early suppresses/cancels upcoming alert. |
| `T1-REM-03` | `F42` | `Ch-BG` | Fertile/ovulation reminders post on Fertility channel when enabled and cancel cleanly when fertility tracking display is turned off. |
| `T1-REM-04` | `F43` | `Ch-BG` | Daily reminder schedules at `20:00` and cleanly replaces existing unique work when rescheduled to `07:00`. |
| `T1-REM-05` | `F44`, `F45` | `Ch-BG` | `discreetNotifications = true` replaces explicit text with neutral text (`"Kalender-Notiz: Eintrag prüfen"`); `BOOT_COMPLETED`, `TIME_CHANGED`, `TIMEZONE_CHANGED` reconcile cleanly. |

### Area 7: Privacy, Security & Data Portability (`F46`–`F52`) — 7 Tests
| ID | Features | Channel | Specification & Observable Assertions |
|---|---|---|---|
| `T1-SEC-01` | `F46` | `Ch-STR` | Manifest lacks `INTERNET` & `ACCESS_NETWORK_STATE`, sets `android:allowBackup="false"`, excludes DB/DataStore in backup rules, zero network libs in dependencies. |
| `T1-SEC-02` | `F47` | `Ch-UI`+`Ch-BG` | Set PIN `"2580"` (`IMMEDIATE`), background via `ProcessLifecycleOwner` -> `LOCK_PIN_INPUT` obscures UI; wrong `"0000"` blocked; `"2580"` unlocks. |
| `T1-SEC-03` | `F47` | `Ch-UI`+`Ch-BG` | Enable PIN + Biometric (`ShadowBiometricManager = BIOMETRIC_SUCCESS`) -> biometric auth unlocks overlay cleanly. |
| `T1-SEC-04` | `F48` | `Ch-UI` | Toggle `FLAG_SECURE` ON -> `MainActivity.window.attributes.flags` includes `FLAG_SECURE`; toggle OFF -> cleared immediately without losing UI state. |
| `T1-SEC-05` | `F49`, `F50` | `Ch-BG` | Export plaintext JSON + AES-256-GCM encrypted JSON (`"Geheim123!"`); verify ciphertext hides plaintext; wipe DB; Replace restore verifies preview counts & full fidelity. |
| `T1-SEC-06` | `F50`, `F51` | `Ch-BG` | Merge restore preserves existing April + adds May without overwrite; CSV export starts with UTF-8 BOM (`0xEF, 0xBB, 0xBF`) + valid rows. |
| `T1-SEC-07` | `F52` | `Ch-UI`+`Ch-BG` | `"Alle Daten löschen"` cancel at step 1 or 2 preserves all data; double-confirm wipes Room, DataStore, PIN, WorkManager jobs, and routes to Onboarding. |

### Area 8: Localization, Accessibility & Knowledge (`F53`–`F57`) — 5 Tests
| ID | Features | Channel | Specification & Observable Assertions |
|---|---|---|---|
| `T1-LOC-01` | `F53` | `Ch-UI`+`Ch-STR` | `resources.properties` + AGP `generateLocaleConfig` (`_generated_res_locale_config.xml` in APK) declares `de`/`en`; in-app switch `Deutsch <-> English` updates `AppCompatDelegate.getApplicationLocales()` and all screen labels live. |
| `T1-LOC-02` | `F54` | `Ch-UI` | Settings Theme (`Hell`/`Dunkel`/`System`) + Dynamic Color toggles persist and recompose M3 schemes without losing navigation state. |
| `T1-LOC-03` | `F55` | `Ch-UI` | Switch `°C -> °F` (`36.45 °C` -> `97.61 °F`) and `Montag -> Sonntag` week start -> Calendar columns & BBT UI update while canonical `bbtCelsius` stays `36.45`. |
| `T1-LOC-04` | `F56` | `Ch-UI` | `@Config(fontScale = 1.5f)`: interactive controls & calendar cells meet `>= 48.dp` bounds, expose descriptive `contentDescription`, and pass `assertIsDisplayed()`. |
| `T1-LOC-05` | `F57` | `Ch-UI` | `Zykluswissen` opens offline and renders scrollable educational cards (4 phases, fertile window, BBT/mucus, prediction limits, medical red flags) in DE & EN. |

### Area 9: Docs & GitHub CI/CD (`F58`–`F63`) — 5 Tests
| ID | Features | Channel | Specification & Observable Assertions |
|---|---|---|---|
| `T1-DOC-01` | `F58` | `Ch-STR` | `README.md` exists with DE/EN overview, offline guarantee, direct APK download instructions, and valid `./gradlew` commands. |
| `T1-DOC-02` | `F59`, `F61` | `Ch-STR` | `docs/USER_GUIDE.md` covers sideloading/onboarding/logging/backup/PIN; `docs/PRIVACY.md` matches manifest zero-`INTERNET`, `allowBackup=false`, crypto specs. |
| `T1-DOC-03` | `F60` | `Ch-STR` | `docs/ARCHITECTURE.md` & `docs/PREDICTION_ALGORITHM.md` document 3 modules, Room/DataStore/WorkManager, weighted prediction, outliers, clamping, SD thresholds. |
| `T1-DOC-04` | `F62` | `Ch-STR` | `.github/workflows/android-ci-release.yml` triggers on push/PR/dispatch, uses JDK 21, runs `:core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest lintDebug assembleDebug`, uploads APK artifact. |
| `T1-DOC-05` | `F63` | `Ch-STR` | Release workflow uses `ANDROID_KEYSTORE_BASE64` (with installable fallback), SHA-256 checksum, `softprops/action-gh-release@v2` (`LunaCycle.apk`); `aapt2` & `apksigner verify` pass on APK. |

---

## 5. Tier 2 — Boundary & Corner Cases (`47` Cases Across `9` Areas, 100% of `E01`–`E22`)

| Area | Tests | Key Edge Cases & Boundaries Covered |
|---|---|---|
| **1. Onboarding** | `T2-ONB-01..05` | Future last-period rejection; out-of-bounds `[15..60]/[1..14]/[9..18]` clamping; skip last-period empty state; disclaimer block + Goal default; denied `POST_NOTIFICATIONS` non-blocking fallback (`E15`). |
| **2. Home** | `T2-HOME-01..05` | Ongoing bleeding `>8–10` days prompt & cap (`E08`); overdue countdown `"3 Tage überfällig"` never negative (`E10`); cold start `0` cycles `"Basis-Prognose"` (`E09`); quick toggle + undo idempotency; Discreet mode across empty & overdue states. |
| **3. Calendar** | `T2-CAL-01..05` | DST `CET <-> CEST` 23h/25h days zero drift (`E01`); timezone travel `UTC+2 -> UTC-4` pinned `LocalDate` (`E02`); leap day `2024-02-29` & 6-row month `2026-08` (`E03`); future-date logging block in Detail & Bulk Edit (`E07`); Dec/Jan year boundary & empty bulk-edit no-op. |
| **4. Logging** | `T2-LOG-01..06` | Spotting vs flow Day 1 (`E04`); `<10d` separation gap normalization (`E05`); backdated episode chronological re-sort (`E06`); malformed/extreme BBT (`"36..5"`, `"33.99"`, `"42.01"`, `"99.9"`, `"34.00"`, `"42.00"`, `E14`); 2000-char limit + UTF-8 emojis/umlauts; disabled `"Wie gestern"` & safe delete on unlogged day. |
| **5. Prediction** | `T2-PRED-01..05` | `75d` outlier exclusion + all-extreme fallback without NaN (`E11`); `16d` short cycle ovulation clamp `>= periodLength + 1` (`E12`); `°C <-> °F` round-trip & `93.0–107.6 °F` bounds (`E13`); empty/disturbed-only chart guards; extreme `[14..15]` and `[60..65]` output clamping. |
| **6. Reminders** | `T2-REM-01..05` | Denied `POST_NOTIFICATIONS` rationale + `ACTION_APP_NOTIFICATION_SETTINGS` deep-link (`E15`); SDK 34 `canScheduleExactAlarms() == false` WorkManager fallback without `SecurityException` (`E16`); early period canceling/rescheduling stale alert (`E17`); `daysBefore = 0` vs past-window `daysBefore = 7` non-retroactive; `BOOT_COMPLETED` when un-onboarded = 0 jobs. |
| **7. Privacy & Backup** | `T2-SEC-01..06` | Rotation `configurationChange()` NOT re-locking (`E18`); removed/unavailable biometrics seamless PIN fallback (`E19`); empty/corrupt/unsupported-schema/wrong-password JSON atomic rejection (`E20`); invalid PIN format + 5-attempt cooldown; canceled/failing SAF stream & empty-DB CSV; `FLAG_SECURE` across rotation + full reset clearing PIN/`FLAG_SECURE`. |
| **8. Localization & A11y** | `T2-LOC-01..05` | `sdk = 30` `AppCompatActivity` live DE <-> EN switching (`E21`); `values` vs `values-de` 100% key/placeholder parity + `fr-rFR` fallback; `fontScale = 2.0f` on `w320dp-h560dp` no clipped CTAs; `sdk = 28` Dynamic Color fallback & Nov 2026 Sunday-first grid; `Zykluswissen` DE/EN offline at `fontScale = 1.5f`. |
| **9. Docs & CI/CD** | `T2-DOC-01..05` | Release signing secrets & `apksigner --print-certs` upgrade consistency (`E22`); `aapt2 dump badging` & permissions zero-`INTERNET`/`STORAGE`; Gradle `8.14.3` wrapper + Google Maven mirror order + JDK 21 + `contents: write`; broken markdown link & `TODO`/`TBD` scan in docs; `proguard-rules.pro` + `assembleRelease` `aapt2` integrity check. |

---

## 6. Tier 3 — Cross-Feature Combinations (`8` Multi-Feature Pipelines)

1. **`T3_OnboardingBackupResetImportTest`**: Onboarding (`F01`–`F05`) -> Quick Period Log (`F08`) -> Calendar Markers (`F12`–`F15`, `F18`) -> Insights (`F32`, `F35`) -> DE->EN Switch (`F53`, `E21`) -> Encrypted JSON Export (`F49`) -> Full Reset (`F52`) -> Wrong-Passphrase Rejection (`E20`) -> Replace & Merge Restore (`F50`) -> Reminder Reconciliation (`F41`, `E17`).
2. **`T3_CalendarBulkEditHistoryRefreshTest`**: Spotting (`E04`) + Multi-Day Bulk Edit with 1-day gap (`F19`, `E05`) + Future-Date Rejection (`E07`) -> Backdated Episode Re-sort (`E06`) -> Outlier Flag & Exclusion (`F33`, `E11`) -> History Delete (`F20`, `F36`) -> Today & Trend Chart Refresh (`F06`, `F07`, `F37`).
3. **`T3_FertilityNfpBbtUnitsCsvTest`**: Fertility/TTC Mode (`F03`) -> Malformed BBT Rejection (`E14`) + Valid BBT + Disturbed Fever + LH Peak + Eggwhite Mucus + Intimacy (`F24`–`F27`) -> Ovulation Refinement (`F34`) + `16d` Clamp (`E12`) -> BBT Curve & Coverline (`F38`) + Fertile Reminder (`F42`) -> `°C -> °F` (`F55`, `E13`) -> UTF-8 BOM CSV Export (`F51`).
4. **`T3_PrivacyAppLockRotationDiscreetTest`**: `FLAG_SECURE` (`F48`) + Discreet Home (`F11`) + Discreet Notifications (`F44`) + PIN/Biometric (`F47`) + Rotation Non-Relock (`E18`) + `ProcessLifecycleOwner` Timeout Lock + Biometric Removal PIN Fallback (`E19`) + Cooldown & Unlock.
5. **`T3_DailyLogCopySearchClearConsistencyTest`**: Daily Log (`F21`–`F28`) -> Copy Yesterday non-flow prefill (`F30`) -> Search & Symptom Filter (`F29`) -> Symptom Analytics (`F39`) -> Clear Day Entry (`F31`) -> Calendar Dots (`F14`) & Analytics Sync.
6. **`T3_DstTimezoneLeapYearCalendarTest`**: `2024-02-29` (`E03`) + EU DST 23h/25h transitions (`E01`) + `Europe/Berlin -> America/New_York` (`E02`) + 6-row Month + `"Heute"` Jump (`F16`) + `Mo–So` vs `So–Sa` (`F55`).
7. **`T3_NotificationPermissionExactAlarmFallbackTest`**: 3 Channels (`F40`) + `POST_NOTIFICATIONS` Denial (`E15`) + `canScheduleExactAlarms=false` WorkManager Fallback (`E16`) + Daily Reminder (`F43`) + Boot/Time Receivers (`F45`).
8. **`T3_ThemeFontScaleAccessibilityTest`**: Dark/Light Theme (`F54`) + `fontScale = 1.5f` + `>= 48.dp` Touch Targets + Calendar Legend (`F17`) + TalkBack `contentDescription` (`F56`).

---

## 7. Tier 4 — Real-World Application Scenarios (`5` Full End-to-End Journeys)

- **S1 (`T4_S1_RegularCycleFourMonthJourneyTest`)**: Regular 28-day user advancing `FakeClockProvider` across 4+ months (including March DST `E01`), logging flow/symptoms/moods, unlocking `"3+ Zyklen"` milestone (`F10`), stabilizing to `Regelmäßig` (`SD <= 3d`, `F35`), verifying Calendar, Trend Charts (`F37`), and Phase Symptom Analytics (`F39`).
- **S2 (`T4_S2_IrregularStressOutlierJourneyTest`)**: Irregular user (`29d, 28d, 75d, 30d`) verifying overdue Today/Calendar behavior (`E10`), reminder suppression on delayed start (`E17`), `>8d` extended bleeding prompt (`E08`), `75d` outlier badge in History (`E11`), and rolling prediction stability (~`29d`).
- **S3 (`T4_S3_FertilityNfpTtcJourneyTest`)**: TTC user logging 2-decimal BBT curve with disturbed fever day, mucus progression to `Spinnbar`, LH `Positiv`/`Peak`, and 3-over-6 thermal shift -> confirming ovulation (`F34`), rendering BBT coverline chart (`F38`), converting `°C <-> °F` (`E13`), and scheduling fertile reminder (`F42`).
- **S4 (`T4_S4_PrivacySecurityEncryptedBackupJourneyTest`)**: Maximum-privacy user configuring `FLAG_SECURE`, Discreet Home/Notifications, 6-digit PIN + Biometric fallback (`E19`), verifying rotation stability (`E18`), exporting AES-256-GCM encrypted backup (`F49`), wiping app (`F52`), rejecting wrong passphrase/corrupt/unsupported backups (`E20`), and restoring cleanly (`F50`).
- **S5 (`T4_S5_BackupMigrationCsvDoctorBilingualResetJourneyTest`)**: Migration & doctor-prep user merging JSON backup (`F50`), exporting UTF-8 BOM CSV (`F51`), reading offline `Zykluswissen` (`F57`), switching DE <-> EN live (`F53`, `E21`), running Replace import (`F50`), and executing complete reset returning to Onboarding (`F52`).

---

## 8. Reusable Fixtures (`app/src/test/resources/e2e/`)

- `valid_regular_cycles_v1.json` — 4 regular `28d` cycles + daily logs (`schemaVersion = 1`)
- `valid_irregular_outlier_v1.json` — `29d, 28d, 75d, 30d` cycles for outlier & overdue scenarios
- `valid_nfp_ttc_cycle_v1.json` — 2 TTC cycles with 2-decimal BBT, disturbed reading, LH Peak, `EGG_WHITE` mucus
- `merge_patch_cycles_v1.json` — older historical cycle + overlapping log date for Merge/Replace testing
- `corrupted_backup.json` — malformed truncated JSON (`E20`)
- `non_json_payload.txt` — HTML/plain text payload (`E20`)
- `legacy_unsupported_schema.json` — unsupported `schemaVersion = 99` (`E20`)
- `wrong_types_backup.json` — invalid BBT `99.9` / future date `2099-01-01` / `endDate < startDate` (`E20`)
- `expected_doctor_export_de.csv` — reference UTF-8 BOM CSV header & quoting contract (`F51`)

---

## 9. Environment, Commands & Pass-Gate Criteria

### 9.1 Environment Prerequisites
- `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64` (required by Robolectric SDK 35/36)
- `ANDROID_HOME=/opt/android-sdk`
- Always invoke `./gradlew` (`8.14.3` wrapper), never bare system `gradle` (`8.8`).
- `settings.gradle.kts` & `app/build.gradle.kts` must route Robolectric & Maven Central through `https://maven-central.storage-download.googleapis.com/maven2/`.

### 9.2 Execution Commands
```bash
# 1. Domain & Data Prerequisites
./gradlew :core:domain:test :core:data:testDebugUnitTest --no-daemon

# 2. Tier-by-Tier E2E Execution
./gradlew :app:testDebugUnitTest --tests "de.lunacycle.app.e2e.tier1.*" --no-daemon
./gradlew :app:testDebugUnitTest --tests "de.lunacycle.app.e2e.tier2.*" --no-daemon
./gradlew :app:testDebugUnitTest --tests "de.lunacycle.app.e2e.tier3.*" --no-daemon
./gradlew :app:testDebugUnitTest --tests "de.lunacycle.app.e2e.tier4.*" --no-daemon

# 3. Full Verification + Lint + APK Builds
./gradlew :core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest lintDebug assembleDebug assembleRelease --no-daemon

# 4. Offline Privacy & Signature Binary Gates
/opt/android-sdk/build-tools/35.0.0/aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk | grep -E "package:|sdkVersion:|targetSdkVersion:|uses-permission:"
/opt/android-sdk/build-tools/35.0.0/apksigner verify --verbose app/build/outputs/apk/debug/app-debug.apk
```

### 9.3 100% Traceability Summary
- **Features `F01`–`F63`**: 63 / 63 mapped across Tier 1 (`T1-*`), Tier 2 (`T2-*`), Tier 3 (`T3_*`), and Tier 4 (`T4_S1..S5`). **0 unassigned features.**
- **Edge Cases `E01`–`E22`**: 22 / 22 mapped across Tier 2, Tier 3, and Tier 4. **0 unassigned edge cases.**
- **Pass-Gate for `TEST_READY.md`**: (1) All Tiers 1–4 implemented under `app/src/test/kotlin/de/lunacycle/app/e2e/`, (2) 100% pass rate across Tiers 1–4 with zero `@Ignore`/disabled tests, (3) Independent Verification Wave (`2 Reviewers + 2 Challengers + 1 Forensic Auditor`) returns `APPROVE` + `CLEAN`.
