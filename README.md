# LunaCycle — Offline Cycle & Period Tracker for Android

**LunaCycle** (`de.lunacycle.app`) ist eine vollständig offline arbeitende, datenschutzfreundliche Android-App zum Tracken von Periode, Zyklusphasen, Symptomen, Stimmungen und optionalen NFP-/Fruchtbarkeitsdaten (Basaltemperatur, Zervixschleim, LH-Tests) — zweisprachig auf **Deutsch** und **Englisch**.

*LunaCycle is a 100% offline, privacy-first Android application for tracking menstrual periods, cycle phases, symptoms, moods, and optional fertility/NFP signals (BBT, cervical mucus, LH tests) in German and English.*

---

## Direkter APK-Download / Direct APK Download

Die aktuellste installierbare APK-Datei wird automatisch durch GitHub Actions bei jedem Push auf `main` erstellt und signiert:

- **Direkt-Download (Latest Release, nur `LunaCycle.apk`):** [`LunaCycle.apk`](https://github.com/Maximilianus1110/lunacycle-android/releases/latest/download/LunaCycle.apk)
- **Alle Releases & Prüfsummen (`SHA-256`):** [GitHub Releases](https://github.com/Maximilianus1110/lunacycle-android/releases)
- **Test-Builds (`dev` & Pull Requests):** Unter [GitHub Actions](https://github.com/Maximilianus1110/lunacycle-android/actions) steht bei jedem Lauf auf `dev` oder in einem PR das Artifact `LunaCycle-apk` (ausschließlich `LunaCycle.apk`) zum Vorab-Testen bereit. Ein neues öffentliches GitHub Release wird erst beim Merge nach `main` (oder per `v*`-Tag) erzeugt.

> [!NOTE]
> Installation auf Android: Lade `LunaCycle.apk` herunter, öffne die Datei auf deinem Gerät und erlaube bei Bedarf einmalig „Aus dieser Quelle installieren“.

### Nahtlose Updates / Seamless In-Place Updates

Jeder CI-Build auf `main` wird mit demselben **persistenten Release-Schlüssel** signiert (GitHub Secrets `ANDROID_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) und erhält automatisch einen steigenden `versionCode` (`100 + GITHUB_RUN_NUMBER`) sowie `versionName` `0.2.<run>` (bei `v*`-Tags der Tag-Name). Dadurch lässt sich jede neue `LunaCycle.apk` direkt **über die installierte Version** installieren — deine Daten bleiben erhalten.

> [!WARNING]
> Nur einmalig beim Wechsel von einer älteren, **debug-signierten** Version (vor Einführung des Release-Schlüssels) meldet Android einen Signaturkonflikt. Exportiere dann zuerst ein JSON-Backup (*Einstellungen → Backup*), deinstalliere die alte App, installiere die neue und importiere das Backup. Alle folgenden Updates laufen ohne Deinstallation.

---

## Datenschutz-Garantie / Offline Guarantee

- **Keine Internet-Berechtigung:** `app/src/main/AndroidManifest.xml` entfernt `android.permission.INTERNET` und `android.permission.ACCESS_NETWORK_STATE` explizit via `tools:node="remove"` (automatisch per `aapt2` in CI geprüft).
- **Kein Cloud-Backup:** `android:allowBackup="false"` und restriktive `data_extraction_rules.xml` / `backup_rules.xml` verhindern automatische Google-Cloud-Synchronisation.
- **Kein Tracking & keine Werbung:** Null Analytics-, Werbe- oder Telemetrie-SDKs.
- **Lokale Sicherheit:** Optionale 4–6-stellige PIN-Sperre (`PBKDF2WithHmacSHA256`, 100.000 Iterationen) + `BiometricPrompt`, `FLAG_SECURE`-Screenshot-Schutz sowie diskreter Startbildschirm- und Benachrichtigungsmodus.

---

## Funktionen / Key Features

- **Geführtes Onboarding (`F01`–`F05`):** Offline-Versprechen, medizinischer/Verhütungshinweis, Zielwahl (Allgemein / NFP / Kinderwunsch), Zyklusprofil mit „Weiß nicht / Standard“-Voreinstellung, Sprach- & Erinnerungs-Opt-in.
- **Botanisches Journal-Design:** Warme Leinen-/Creme-Töne mit Salbei, Terrakotta und Sand (`ui/theme/Color.kt`), Serif-Überschriften im Editorial-Stil (`ui/theme/Type.kt`), weiche „Pebble“-Karten (`JournalPaperCard`) und handgezeichnete Phasen-Illustrationen per Compose-Canvas (`BotanicalPhaseIllustration` in `ui/components/BotanicalArtwork.kt`). Android *Dynamic Color* ist standardmäßig **aus** (`UserSettings.dynamicColorEnabled = false`), damit die Palette erhalten bleibt — in den Einstellungen optional aktivierbar.
- **Heute-Dashboard (`F06`–`F11`):** Illustrierte botanische Stimmungskarte (`CycleRingIndicator`) mit Phasen-Illustration, Zyklustag (`ZT`), poetischem Tagesbegleiter, 4 Phasen, **eingebettetem interaktivem Monatskalender** (Monat vor/zurück, Tag antippen → Detail-Sheet/Tages-Log, Sprung zum großen Kalender), Perioden-Countdown / Überfälligkeitsanzeige, fruchtbares Fenster, Konfidenz-Badge, 1-Tap-Periodenstart/-ende mit *Rückgängig*-Snackbar, Kontext-Banner und Diskret-Modus.
- **Interaktive Monatskalender-Ansicht (`F12`–`F19`):** Horizontal wischbarer Monatskalender (`HorizontalPager`), Wochenstart Montag oder Sonntag, farblich & symbolisch codierte Zustände (erfasste Periode, prognostizierte Periode, fruchtbares Fenster, Eisprung, Heute), Tages-Markerpunkte, optionales `ZT`-Overlay, Legende, Monats-/Jahr-Sprung, Tages-Detail-Sheet (mit Zukunftssperre) und Mehrtages-Periodenbearbeitung.
- **Umfangreiches Tages-Log (`F21`–`F31`):** Blutungsstärke inkl. Schmierblutung (ohne Zyklus-Reset), 12 Symptome + Schmerz-Slider (`0–10`), 7 Stimmungen + Energie (`1–5`), Zervixschleim, BBT (`°C`/`°F`) inkl. „Gestört“-Marker, LH- & Schwangerschaftstests, Intimität, Pille & Medikamente, Freitext-Notizen (bis 2000 Zeichen), „Wie gestern“-Vorausfüllung und Löschen mit Bestätigung.
- **Prognosen, Einblicke & Verlauf (`F20`, `F29`, `F32`–`F39`):** Gewichteter gleitender Durchschnitt (bis 6 Zyklen), automatische Ausreißer-Erkennung, BBT-Temperaturkurve mit Hilfslinie (Coverline), Zyklus-/Periodenlängen-Trenddiagramm mit `21–35`-Tage-Referenzband, Symptom-Häufigkeiten nach Zyklusphase, chronologischer Zyklusverlauf, Suche/Filter und Perioden-CRUD.
- **Lokale Offline-Erinnerungen (`F40`–`F45`):** 3 getrennte Android-Benachrichtigungskanäle (Periode, Fruchtbarkeit/Eisprung, Tägliche Erinnerung), automatische Unterdrückung bei bereits laufender Periode, diskrete Texte und Neustart-Resilienz über `ReminderBootReceiver`.
- **Backup, Export & Wissensbereich (`F49`–`F57`):** Portables JSON-Backup (unverschlüsselt oder AES-256-GCM-passwortgeschützt) via Storage Access Framework (Replace/Merge-Import), UTF-8-BOM-CSV-Arztbericht, vollständiges Zurücksetzen mit doppelter Bestätigung sowie integriertes *Zykluswissen*.

---

## Architektur & Projektstruktur / Architecture

```text
├── .github/workflows/android-ci-release.yml   # CI-Tests, Lint, aapt2/apksigner-Prüfung & APK-Release
├── core/
│   ├── domain/                                # Reine JVM-Geschäftslogik (ohne Android-SDK)
│   │   └── src/main/kotlin/de/lunacycle/core/domain/
│   │       ├── model/                         # CycleModels, DailyLog, PeriodEpisode, UserSettings, Enums
│   │       ├── engine/                        # CycleCalculator, PredictionEngine, DateValidator
│   │       ├── backup/                        # BackupPayload, BackupSerializer
│   │       └── repository/                    # CycleRepository, SettingsRepository, ClockProvider, ReminderScheduler
│   └── data/                                  # Android-Persistenz, Krypto & Background-Worker
│       └── src/main/kotlin/de/lunacycle/core/data/
│           ├── db/                            # CycleDatabase (Room 2.8.5), DAOs, Entities, Converters
│           ├── datastore/                     # SettingsRepositoryImpl (DataStore Preferences)
│           ├── security/                      # PinSecurityManager, BackupCrypto (AES-256-GCM)
│           ├── repository/                    # CycleRepositoryImpl, BackupManager, CsvExporter
│           └── worker/                        # NotificationHelper, CycleReminderWorker, ReminderSchedulerImpl, ReminderBootReceiver
├── app/                                       # Jetpack Compose UI, Navigation, ViewModel & DI
│   └── src/main/kotlin/de/lunacycle/app/
│       ├── LunaCycleApp.kt                    # Application + ReminderDependenciesProvider
│       ├── MainActivity.kt                    # AppCompatActivity, NavHost, LockOverlay, FLAG_SECURE
│       ├── di/AppDependencies.kt              # Manuelles DI-Interface & DefaultAppContainer
│       ├── navigation/Routes.kt               # Typsichere Compose-Navigation-Routen
│       └── ui/                                # Theme, TestTags, ViewModel, Components & Screens
└── docs/                                      # Ausführliche Dokumentation
    ├── USER_GUIDE.md
    ├── ARCHITECTURE.md
    ├── PREDICTION_ALGORITHM.md
    └── PRIVACY.md
```

---

## Lokal bauen & testen / Local Build & Tests

Voraussetzungen: **JDK 21**, **Android SDK** (`compileSdk = 36`, `targetSdk = 35`, `minSdk = 26`).

```bash
# Alle Unit- & Robolectric-Tests, Lint und Debug-APK ausführen
./gradlew :core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest lintDebug assembleDebug

# Release-APK bauen (optional mit Signatur-Umgebungsvariablen ANDROID_KEYSTORE_PATH usw.)
./gradlew :app:assembleRelease
```

Weitere Details zu Release-Signatur via GitHub Secrets (`ANDROID_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`), Architektur, Vorhersage-Mathematik und Datenschutz findest du in:
- [`docs/USER_GUIDE.md`](docs/USER_GUIDE.md)
- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)
- [`docs/PREDICTION_ALGORITHM.md`](docs/PREDICTION_ALGORITHM.md)
- [`docs/PRIVACY.md`](docs/PRIVACY.md)
