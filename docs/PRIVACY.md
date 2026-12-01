# LunaCycle Privacy Policy & Security Architecture (`docs/PRIVACY.md`)

LunaCycle is engineered with a strict offline-only threat model: your menstrual, fertility, and symptom records never leave your device unless you explicitly export a backup or CSV file via Android's Storage Access Framework (SAF).

---

## 1. Zero-Network Guarantee & Manifest Hardening

- **No Internet Access:** [`app/src/main/AndroidManifest.xml`](../app/src/main/AndroidManifest.xml) explicitly strips transitive network permissions via `tools:node="remove"` for both `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE`.
- **Automated CI Verification:** Every build in [`.github/workflows/android-ci-release.yml`](../.github/workflows/android-ci-release.yml) runs `aapt2 dump badging dist/LunaCycle.apk` and fails the pipeline if `INTERNET` or `ACCESS_NETWORK_STATE` appears in the compiled APK.
- **Zero Cloud Backup:** `android:allowBackup="false"`, [`data_extraction_rules.xml`](../app/src/main/res/xml/data_extraction_rules.xml), and [`backup_rules.xml`](../app/src/main/res/xml/backup_rules.xml) exclude Room databases, DataStore preferences, and PIN preferences from cloud and device-transfer backups.
- **Permissions Used:**
  - `android.permission.POST_NOTIFICATIONS` (optional, Android 13+ local reminder notifications).
  - `android.permission.RECEIVE_BOOT_COMPLETED` (re-schedules local WorkManager reminders after reboot).

---

## 2. App Lock & Screen Protection

- **PIN Derivation (`PinSecurityManager`):**
  - 4–6 numeric digits hashed with `PBKDF2WithHmacSHA256`, `100,000` iterations, `256`-bit key length, and a per-PIN `16`-byte random salt from `SecureRandom`.
  - Constant-time comparison via `MessageDigest.isEqual`.
  - Brute-force mitigation: `5` consecutive failed attempts trigger a `30`-second cooldown (`COOLDOWN_DURATION_MILLIS = 30_000L`).
- **Biometric Unlock:** Uses `androidx.biometric.BiometricPrompt` with graceful fallback to PIN if biometrics are unavailable or removed from the device.
- **Background Timeout (`ProcessLifecycleOwner`):** Locks according to `LockTimeout` (`IMMEDIATE`, `ONE_MINUTE`, `FIVE_MINUTES`) on real app backgrounding while ignoring configuration changes such as screen rotation.
- **Screen Capture Protection (`FLAG_SECURE`):** When enabled in Settings, `MainActivity` sets `WindowManager.LayoutParams.FLAG_SECURE`, preventing screenshots and blanking the app switcher thumbnail.
- **Discreet Modes:** Both *Discreet Home Mode* and *Discreet Notification Wording* replace explicit reproductive/cycle terms with neutral labels.

---

## 3. Encrypted Backups (`BackupCrypto` & `BackupManager`)

- **Authenticated Encryption:** Passphrase-protected JSON backups use `AES/GCM/NoPadding` with a `256`-bit key, `12`-byte random IV, `128`-bit GCM authentication tag, and associated data `AAD = "lunacycle-backup-v1"`.
- **Key Derivation:** `PBKDF2WithHmacSHA256` with `120,000` iterations (`DEFAULT_ITERATIONS`) and a `16`-byte random salt.
- **Atomic Validation & Restore:** Before writing to Room, `BackupManager` decrypts (if encrypted), validates schema version (`CURRENT_SCHEMA_VERSION = 1`), rejects future dates, invalid ranges, or out-of-bounds BBT values, and executes `REPLACE` or `MERGE` inside a single `CycleDatabase.withTransaction` block.

---

## 4. Complete Local Data Wipe

Triggering *Delete all data* (double confirmation) invokes `BackupManager.resetAllData()`:
1. Cancels all scheduled WorkManager reminder jobs (`ReminderScheduler.cancelAllReminders()`).
2. Deletes all rows from `period_episodes` and `daily_logs` inside a Room transaction.
3. Clears all DataStore `UserSettings` preferences.
4. Removes stored PIN salt, hash, and lock state from `SharedPreferences`.
5. Returns the app to the fresh `Onboarding` screen.
