package de.lunacycle.app.ui.screens.settings

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import de.lunacycle.app.R
import de.lunacycle.app.ui.components.BotanicalScreenBackdrop
import de.lunacycle.app.ui.components.BotanicalSectionDivider
import de.lunacycle.app.ui.state.LunaCycleUiState
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.app.ui.util.labelRes
import de.lunacycle.core.data.repository.BackupError
import de.lunacycle.core.data.repository.BackupExportResult
import de.lunacycle.core.data.repository.BackupImportResult
import de.lunacycle.core.data.repository.BackupPreview
import de.lunacycle.core.data.repository.BackupPreviewResult
import de.lunacycle.core.data.repository.CsvExportResult
import de.lunacycle.core.data.repository.ImportMode
import de.lunacycle.core.data.security.PinSetResult
import de.lunacycle.core.domain.model.AppLanguage
import de.lunacycle.core.domain.model.CycleDefaults
import de.lunacycle.core.domain.model.LockTimeout
import de.lunacycle.core.domain.model.TemperatureUnit
import de.lunacycle.core.domain.model.ThemeMode
import de.lunacycle.core.domain.model.UserSettings
import de.lunacycle.core.domain.model.WeekStartDay
import java.io.OutputStream
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: LunaCycleUiState,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSetPin: (String) -> PinSetResult,
    onDisablePin: () -> Unit,
    onExportJson: suspend (OutputStream, String?) -> BackupExportResult,
    onPreviewBackup: suspend (ByteArray, String?) -> BackupPreviewResult,
    onImportBackup: suspend (ByteArray, ImportMode, String?) -> BackupImportResult,
    onExportCsv: suspend (OutputStream) -> CsvExportResult,
    onOpenKnowledge: () -> Unit,
    onResetAllData: suspend () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = state.settings
    val reminder = settings.reminderSettings
    val security = settings.securitySettings

    var backupPassphrase by remember { mutableStateOf("") }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var pendingImportBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingImportPreview by remember { mutableStateOf<BackupPreview?>(null) }
    var selectedImportMode by remember { mutableStateOf(ImportMode.REPLACE) }
    var resetStep by remember { mutableIntStateOf(0) }

    val successMsg = stringResource(R.string.settings_backup_success)
    val passphraseErrMsg = stringResource(R.string.settings_backup_error_passphrase)
    val invalidBackupMsg = stringResource(R.string.settings_backup_error_invalid)

    val hasNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    val biometricCanAuth = remember(context) {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK,
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = context.contentResolver.openOutputStream(uri)?.use { out ->
                onExportJson(out, backupPassphrase.takeIf { it.isNotBlank() })
            }
            when (result) {
                is BackupExportResult.Success -> onShowMessage(successMsg)
                else -> onShowMessage(invalidBackupMsg)
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = context.contentResolver.openOutputStream(uri)?.use { out ->
                onExportCsv(out)
            }
            when (result) {
                is CsvExportResult.Success -> onShowMessage(successMsg)
                else -> onShowMessage(invalidBackupMsg)
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes == null) {
                onShowMessage(invalidBackupMsg)
                return@launch
            }
            when (val preview = onPreviewBackup(bytes, backupPassphrase.takeIf { it.isNotBlank() })) {
                is BackupPreviewResult.Success -> {
                    pendingImportBytes = bytes
                    pendingImportPreview = preview.preview
                }
                is BackupPreviewResult.Failure -> {
                    when (preview.error) {
                        BackupError.PassphraseRequired,
                        BackupError.WrongPassphrase -> onShowMessage(passphraseErrMsg)
                        else -> onShowMessage(invalidBackupMsg)
                    }
                }
            }
        }
    }

    BotanicalScreenBackdrop {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag(TestTags.SETTINGS_SCREEN),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        // 1. Reminders Section (F40-F45)
        SectionHeader(stringResource(R.string.settings_section_reminders))

        if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestTags.SETTINGS_NOTIF_PERMISSION_CARD),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_notif_permission_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.settings_notif_permission_body),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.settings_notif_permission_btn))
                    }
                }
            }
        }

        SwitchSettingRow(
            label = stringResource(R.string.settings_period_reminder),
            checked = reminder.periodReminderEnabled,
            onCheckedChange = { checked ->
                onUpdateSettings {
                    it.copy(reminderSettings = it.reminderSettings.copy(periodReminderEnabled = checked))
                }
            },
            testTag = TestTags.SETTINGS_PERIOD_REMINDER_SWITCH,
        )

        if (reminder.periodReminderEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestTags.SETTINGS_PERIOD_REMINDER_DAYS),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_period_days_before, reminder.periodReminderDaysBefore),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row {
                    IconButton(
                        onClick = {
                            val next = (reminder.periodReminderDaysBefore - 1)
                                .coerceAtLeast(CycleDefaults.MIN_PERIOD_REMINDER_DAYS_BEFORE)
                            onUpdateSettings {
                                it.copy(reminderSettings = it.reminderSettings.copy(periodReminderDaysBefore = next))
                            }
                        },
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = null)
                    }
                    IconButton(
                        onClick = {
                            val next = (reminder.periodReminderDaysBefore + 1)
                                .coerceAtMost(CycleDefaults.MAX_PERIOD_REMINDER_DAYS_BEFORE)
                            onUpdateSettings {
                                it.copy(reminderSettings = it.reminderSettings.copy(periodReminderDaysBefore = next))
                            }
                        },
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                    }
                }
            }
        }

        SwitchSettingRow(
            label = stringResource(R.string.settings_overdue_reminder),
            checked = reminder.overdueReminderEnabled,
            onCheckedChange = { checked ->
                onUpdateSettings {
                    it.copy(reminderSettings = it.reminderSettings.copy(overdueReminderEnabled = checked))
                }
            },
        )

        SwitchSettingRow(
            label = stringResource(R.string.settings_fertile_reminder),
            checked = reminder.fertileWindowReminderEnabled,
            onCheckedChange = { checked ->
                onUpdateSettings {
                    it.copy(reminderSettings = it.reminderSettings.copy(fertileWindowReminderEnabled = checked))
                }
            },
            testTag = TestTags.SETTINGS_FERTILE_REMINDER_SWITCH,
        )

        SwitchSettingRow(
            label = stringResource(R.string.settings_ovulation_reminder),
            checked = reminder.ovulationReminderEnabled,
            onCheckedChange = { checked ->
                onUpdateSettings {
                    it.copy(reminderSettings = it.reminderSettings.copy(ovulationReminderEnabled = checked))
                }
            },
            testTag = TestTags.SETTINGS_OVULATION_REMINDER_SWITCH,
        )

        SwitchSettingRow(
            label = stringResource(R.string.settings_daily_reminder),
            checked = reminder.dailyReminderEnabled,
            onCheckedChange = { checked ->
                onUpdateSettings {
                    it.copy(reminderSettings = it.reminderSettings.copy(dailyReminderEnabled = checked))
                }
            },
            testTag = TestTags.SETTINGS_DAILY_REMINDER_SWITCH,
        )

        if (reminder.dailyReminderEnabled) {
            OutlinedButton(
                onClick = {
                    TimePickerDialog(
                        context,
                        { _, hour, minute ->
                            onUpdateSettings {
                                it.copy(
                                    reminderSettings = it.reminderSettings.copy(
                                        dailyReminderHour = hour,
                                        dailyReminderMinute = minute,
                                    ),
                                )
                            }
                        },
                        reminder.dailyReminderHour,
                        reminder.dailyReminderMinute,
                        true,
                    ).show()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(TestTags.SETTINGS_DAILY_REMINDER_TIME_BTN),
            ) {
                Text(
                    stringResource(
                        R.string.settings_daily_time,
                        reminder.dailyReminderHour,
                        reminder.dailyReminderMinute,
                    ),
                )
            }
        }

        SwitchSettingRow(
            label = stringResource(R.string.settings_discreet_notif),
            checked = reminder.discreetNotifications,
            onCheckedChange = { checked ->
                onUpdateSettings {
                    it.copy(reminderSettings = it.reminderSettings.copy(discreetNotifications = checked))
                }
            },
            testTag = TestTags.SETTINGS_DISCREET_NOTIF_SWITCH,
        )

        BotanicalSectionDivider()

        // 2. Tracking & Calendar (F11, F15, F55)
        SectionHeader(stringResource(R.string.settings_section_tracking))

        SwitchSettingRow(
            label = stringResource(R.string.settings_show_fertility),
            checked = settings.showFertilityFields,
            onCheckedChange = { checked ->
                onUpdateSettings { it.copy(showFertilityFields = checked) }
            },
        )

        SwitchSettingRow(
            label = stringResource(R.string.settings_cycle_day_overlay),
            checked = settings.showCycleDayInCalendar,
            onCheckedChange = { checked ->
                onUpdateSettings { it.copy(showCycleDayInCalendar = checked) }
            },
            testTag = TestTags.SETTINGS_CYCLE_DAY_OVERLAY_SWITCH,
        )

        SwitchSettingRow(
            label = stringResource(R.string.settings_discreet_home),
            checked = security.discreetHomeEnabled,
            onCheckedChange = { checked ->
                onUpdateSettings {
                    it.copy(securitySettings = it.securitySettings.copy(discreetHomeEnabled = checked))
                }
            },
            testTag = TestTags.SETTINGS_DISCREET_HOME_SWITCH,
        )

        Text(stringResource(R.string.settings_week_start), style = MaterialTheme.typography.bodyMedium)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.testTag(TestTags.SETTINGS_WEEK_START_SELECT),
        ) {
            WeekStartDay.entries.forEach { day ->
                FilterChip(
                    selected = settings.weekStartDay == day,
                    onClick = { onUpdateSettings { it.copy(weekStartDay = day) } },
                    label = { Text(stringResource(day.labelRes())) },
                )
            }
        }

        Text(stringResource(R.string.settings_temp_unit), style = MaterialTheme.typography.bodyMedium)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.testTag(TestTags.SETTINGS_TEMP_UNIT_SELECT),
        ) {
            TemperatureUnit.entries.forEach { unit ->
                FilterChip(
                    selected = settings.temperatureUnit == unit,
                    onClick = { onUpdateSettings { it.copy(temperatureUnit = unit) } },
                    label = { Text(stringResource(unit.labelRes())) },
                )
            }
        }

        BotanicalSectionDivider()

        // 3. Privacy & App Lock (F47, F48)
        SectionHeader(stringResource(R.string.settings_section_privacy))

        SwitchSettingRow(
            label = stringResource(R.string.settings_pin_lock),
            checked = security.pinEnabled,
            onCheckedChange = { checked ->
                if (checked) {
                    showPinSetupDialog = true
                } else {
                    onDisablePin()
                }
            },
            testTag = TestTags.SETTINGS_PIN_LOCK_SWITCH,
        )

        if (security.pinEnabled) {
            Text(stringResource(R.string.settings_pin_timeout), style = MaterialTheme.typography.bodyMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag(TestTags.SETTINGS_PIN_TIMEOUT_SELECT),
            ) {
                LockTimeout.entries.forEach { timeout ->
                    FilterChip(
                        selected = security.lockTimeout == timeout,
                        onClick = {
                            onUpdateSettings {
                                it.copy(securitySettings = it.securitySettings.copy(lockTimeout = timeout))
                            }
                        },
                        label = { Text(stringResource(timeout.labelRes())) },
                    )
                }
            }

            if (biometricCanAuth) {
                SwitchSettingRow(
                    label = stringResource(R.string.settings_biometric_lock),
                    checked = security.biometricEnabled,
                    onCheckedChange = { checked ->
                        onUpdateSettings {
                            it.copy(securitySettings = it.securitySettings.copy(biometricEnabled = checked))
                        }
                    },
                    testTag = TestTags.SETTINGS_BIOMETRIC_SWITCH,
                )
            }
        }

        SwitchSettingRow(
            label = stringResource(R.string.settings_flag_secure),
            checked = security.flagSecureEnabled,
            onCheckedChange = { checked ->
                onUpdateSettings {
                    it.copy(securitySettings = it.securitySettings.copy(flagSecureEnabled = checked))
                }
            },
            testTag = TestTags.SETTINGS_FLAG_SECURE_SWITCH,
        )

        BotanicalSectionDivider()

        // 4. Backup & Export (F49-F51)
        SectionHeader(stringResource(R.string.settings_section_backup))

        OutlinedTextField(
            value = backupPassphrase,
            onValueChange = { backupPassphrase = it },
            label = { Text(stringResource(R.string.settings_backup_passphrase)) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestTags.SETTINGS_BACKUP_PASSWORD_INPUT),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { exportJsonLauncher.launch("lunacycle_backup_${state.today}.json") },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag(TestTags.SETTINGS_EXPORT_JSON_BTN),
            ) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.settings_export_json))
            }
            OutlinedButton(
                onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag(TestTags.SETTINGS_IMPORT_JSON_BTN),
            ) {
                Icon(Icons.Default.Upload, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.settings_import_json))
            }
        }

        OutlinedButton(
            onClick = { exportCsvLauncher.launch("lunacycle_export_${state.today}.csv") },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(TestTags.SETTINGS_EXPORT_CSV_BTN),
        ) {
            Icon(Icons.Default.Download, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.settings_export_csv))
        }

        BotanicalSectionDivider()

        // 5. Appearance & Language (F53, F54)
        SectionHeader(stringResource(R.string.settings_section_appearance))

        Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.bodyMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.testTag(TestTags.SETTINGS_LANGUAGE_SELECT),
        ) {
            AppLanguage.entries.forEach { lang ->
                FilterChip(
                    selected = settings.appLanguage == lang,
                    onClick = { onSelectLanguage(lang) },
                    label = { Text(stringResource(lang.labelRes())) },
                    modifier = Modifier.testTag(TestTags.SETTINGS_LANGUAGE_OPTION_PREFIX + lang.name),
                )
            }
        }

        Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.bodyMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.testTag(TestTags.SETTINGS_THEME_SELECT),
        ) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = settings.themeMode == mode,
                    onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                    label = { Text(stringResource(mode.labelRes())) },
                )
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SwitchSettingRow(
                label = stringResource(R.string.settings_dynamic_color),
                checked = settings.dynamicColorEnabled,
                onCheckedChange = { checked ->
                    onUpdateSettings { it.copy(dynamicColorEnabled = checked) }
                },
                testTag = TestTags.SETTINGS_DYNAMIC_COLOR_SWITCH,
            )
        }

        BotanicalSectionDivider()

        // 6. Education & Reset (F52, F57)
        SectionHeader(stringResource(R.string.settings_section_knowledge))

        OutlinedButton(
            onClick = onOpenKnowledge,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(TestTags.SETTINGS_KNOWLEDGE_BTN),
        ) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.settings_knowledge_btn))
        }

        Button(
            onClick = { resetStep = 1 },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(TestTags.SETTINGS_RESET_DATA_BTN),
        ) {
            Icon(Icons.Default.DeleteForever, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.settings_reset_all_btn))
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
    }

    if (showPinSetupDialog) {
        var pinInput by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showPinSetupDialog = false },
            title = { Text(stringResource(R.string.settings_pin_setup_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { next ->
                            if (next.length <= 6 && next.all { it.isDigit() }) {
                                pinInput = next
                                pinError = false
                            }
                        },
                        label = { Text(stringResource(R.string.settings_pin_input_label)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                    if (pinError) {
                        Text(
                            text = stringResource(R.string.settings_pin_error_format),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (onSetPin(pinInput)) {
                            PinSetResult.Success -> showPinSetupDialog = false
                            PinSetResult.InvalidFormat -> pinError = true
                        }
                    },
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinSetupDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (pendingImportPreview != null && pendingImportBytes != null) {
        val preview = pendingImportPreview!!
        AlertDialog(
            onDismissRequest = {
                pendingImportPreview = null
                pendingImportBytes = null
            },
            title = { Text(stringResource(R.string.settings_import_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(
                            R.string.settings_import_preview,
                            preview.episodesCount,
                            preview.dailyLogsCount,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedImportMode = ImportMode.REPLACE }
                            .testTag(TestTags.SETTINGS_IMPORT_MODE_REPLACE),
                    ) {
                        RadioButton(
                            selected = selectedImportMode == ImportMode.REPLACE,
                            onClick = { selectedImportMode = ImportMode.REPLACE },
                        )
                        Text(stringResource(R.string.settings_import_mode_replace))
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedImportMode = ImportMode.MERGE }
                            .testTag(TestTags.SETTINGS_IMPORT_MODE_MERGE),
                    ) {
                        RadioButton(
                            selected = selectedImportMode == ImportMode.MERGE,
                            onClick = { selectedImportMode = ImportMode.MERGE },
                        )
                        Text(stringResource(R.string.settings_import_mode_merge))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val bytes = pendingImportBytes ?: return@Button
                        val mode = selectedImportMode
                        pendingImportPreview = null
                        pendingImportBytes = null
                        scope.launch {
                            val res = onImportBackup(
                                bytes,
                                mode,
                                backupPassphrase.takeIf { it.isNotBlank() },
                            )
                            when (res) {
                                is BackupImportResult.Success -> onShowMessage(successMsg)
                                else -> onShowMessage(invalidBackupMsg)
                            }
                        }
                    },
                    modifier = Modifier.testTag(TestTags.SETTINGS_IMPORT_CONFIRM_BTN),
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingImportPreview = null
                        pendingImportBytes = null
                    },
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (resetStep == 1) {
        AlertDialog(
            onDismissRequest = { resetStep = 0 },
            title = { Text(stringResource(R.string.settings_reset_confirm1_title)) },
            text = { Text(stringResource(R.string.settings_reset_confirm1_body)) },
            confirmButton = {
                Button(
                    onClick = { resetStep = 2 },
                    modifier = Modifier.testTag(TestTags.SETTINGS_RESET_CONFIRM_1_BTN),
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { resetStep = 0 }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    } else if (resetStep == 2) {
        AlertDialog(
            onDismissRequest = { resetStep = 0 },
            title = { Text(stringResource(R.string.settings_reset_confirm2_title)) },
            text = { Text(stringResource(R.string.settings_reset_confirm2_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        resetStep = 0
                        scope.launch { onResetAllData() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag(TestTags.SETTINGS_RESET_CONFIRM_2_BTN),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { resetStep = 0 }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun SwitchSettingRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
        )
    }
}
