package de.lunacycle.app.ui.screens.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import de.lunacycle.app.R
import de.lunacycle.app.ui.components.BotanicalScreenBackdrop
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.app.ui.util.descRes
import de.lunacycle.app.ui.util.formatLocalDate
import de.lunacycle.app.ui.util.labelRes
import de.lunacycle.app.ui.util.titleRes
import de.lunacycle.core.domain.engine.DateValidator
import de.lunacycle.core.domain.engine.ValidationResult
import de.lunacycle.core.domain.model.AppLanguage
import de.lunacycle.core.domain.model.CycleDefaults
import de.lunacycle.core.domain.model.TrackingGoal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    today: LocalDate,
    initialLanguage: AppLanguage,
    onSelectLanguageImmediate: (AppLanguage) -> Unit,
    onComplete: (
        goal: TrackingGoal,
        lastPeriodStart: LocalDate?,
        cycleLengthDays: Int,
        periodLengthDays: Int,
        lutealPhaseDays: Int,
        language: AppLanguage,
        enablePeriodReminder: Boolean,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var disclaimerAccepted by remember { mutableStateOf(false) }
    var selectedGoal by remember { mutableStateOf(TrackingGoal.GENERAL_CYCLE) }

    var lastPeriodDate by remember { mutableStateOf<LocalDate?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var cycleLengthText by remember { mutableStateOf(CycleDefaults.DEFAULT_CYCLE_LENGTH_DAYS.toString()) }
    var periodLengthText by remember { mutableStateOf(CycleDefaults.DEFAULT_PERIOD_LENGTH_DAYS.toString()) }
    var lutealLengthText by remember { mutableStateOf(CycleDefaults.DEFAULT_LUTEAL_PHASE_DAYS.toString()) }
    var profileErrorRes by remember { mutableStateOf<Int?>(null) }

    var selectedLanguage by remember { mutableStateOf(initialLanguage) }
    var enableReminder by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        enableReminder = granted
    }

    BotanicalScreenBackdrop(modifier = modifier) {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            modifier = Modifier
                .fillMaxSize()
                .testTag(TestTags.ONBOARDING_SCREEN),
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (step > 0) {
                            OutlinedButton(
                                onClick = { step -= 1 },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.action_back))
                            }
                        }

                        when (step) {
                            0 -> Button(
                                onClick = { step = 1 },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag(TestTags.ONBOARDING_WELCOME_NEXT_BTN),
                            ) {
                                Text(stringResource(R.string.action_next))
                            }

                            1 -> Button(
                                onClick = { step = 2 },
                                enabled = disclaimerAccepted,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag(TestTags.ONBOARDING_DISCLAIMER_NEXT_BTN),
                            ) {
                                Text(stringResource(R.string.action_next))
                            }

                            2 -> Button(
                                onClick = { step = 3 },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag(TestTags.ONBOARDING_NEXT_BTN),
                            ) {
                                Text(stringResource(R.string.action_next))
                            }

                            3 -> Button(
                                onClick = {
                                    val cycle = cycleLengthText.toIntOrNull()
                                    val period = periodLengthText.toIntOrNull()
                                    val luteal = lutealLengthText.toIntOrNull()
                                    val dateInvalid = lastPeriodDate != null && DateValidator.isFutureDate(lastPeriodDate!!, today)
                                    val boundsInvalid = cycle == null || period == null || luteal == null ||
                                        DateValidator.validateProfileLengths(cycle, period, luteal) is ValidationResult.Invalid
                                    when {
                                        dateInvalid -> profileErrorRes = R.string.onboarding_error_future_date
                                        boundsInvalid -> profileErrorRes = R.string.onboarding_error_bounds
                                        else -> {
                                            profileErrorRes = null
                                            step = 4
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag(TestTags.ONBOARDING_NEXT_BTN),
                            ) {
                                Text(stringResource(R.string.action_next))
                            }

                            else -> Button(
                                onClick = {
                                    val cycle = DateValidator.clampCycleLength(
                                        cycleLengthText.toIntOrNull() ?: CycleDefaults.DEFAULT_CYCLE_LENGTH_DAYS,
                                    )
                                    val period = DateValidator.clampPeriodLength(
                                        periodLengthText.toIntOrNull() ?: CycleDefaults.DEFAULT_PERIOD_LENGTH_DAYS,
                                    )
                                    val luteal = DateValidator.clampLutealPhase(
                                        lutealLengthText.toIntOrNull() ?: CycleDefaults.DEFAULT_LUTEAL_PHASE_DAYS,
                                    )
                                    onComplete(
                                        selectedGoal,
                                        lastPeriodDate,
                                        cycle,
                                        period,
                                        luteal,
                                        selectedLanguage,
                                        enableReminder,
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag(TestTags.ONBOARDING_FINISH_BTN),
                            ) {
                                Text(stringResource(R.string.action_finish))
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                LinearProgressIndicator(
                    progress = { (step + 1) / 5f },
                    modifier = Modifier.fillMaxWidth(),
                )

                when (step) {
                    0 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            de.lunacycle.app.ui.components.BotanicalPhaseIllustration(
                                phase = de.lunacycle.core.domain.model.CyclePhase.FOLLICULAR,
                                modifier = Modifier.height(72.dp).width(72.dp),
                            )
                            Text(
                                text = stringResource(R.string.onboarding_welcome_title),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    Text(
                        text = stringResource(R.string.onboarding_welcome_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(
                            text = stringResource(R.string.m1_offline_badge),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag(TestTags.M1_OFFLINE_BADGE),
                        )
                    }
                    PledgeRow(Icons.Default.WifiOff, stringResource(R.string.onboarding_pledge_offline))
                    PledgeRow(Icons.Default.Shield, stringResource(R.string.onboarding_pledge_privacy))
                    PledgeRow(Icons.Default.Lock, stringResource(R.string.onboarding_pledge_control))
                }

                1 -> {
                    Text(
                        text = stringResource(R.string.onboarding_disclaimer_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_disclaimer_body),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { disclaimerAccepted = !disclaimerAccepted }
                            .padding(vertical = 8.dp),
                    ) {
                        Checkbox(
                            checked = disclaimerAccepted,
                            onCheckedChange = { disclaimerAccepted = it },
                            modifier = Modifier.testTag(TestTags.ONBOARDING_DISCLAIMER_CHECK),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.onboarding_disclaimer_checkbox),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                2 -> {
                    Text(
                        text = stringResource(R.string.onboarding_goal_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    TrackingGoal.entries.forEach { goal ->
                        val selected = selectedGoal == goal
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                },
                            ),
                            border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedGoal = goal }
                                .testTag(TestTags.ONBOARDING_GOAL_PREFIX + goal.name),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp),
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { selectedGoal = goal },
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = stringResource(goal.titleRes()),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = stringResource(goal.descRes()),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }

                3 -> {
                    Text(
                        text = stringResource(R.string.onboarding_profile_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.onboarding_profile_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Text(
                        text = stringResource(R.string.onboarding_last_period_label),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag(TestTags.ONBOARDING_LAST_PERIOD_BTN),
                        ) {
                            Text(
                                text = lastPeriodDate?.let { formatLocalDate(it) }
                                    ?: stringResource(R.string.onboarding_last_period_not_set),
                            )
                        }
                        if (lastPeriodDate != null) {
                            TextButton(
                                onClick = {
                                    lastPeriodDate = null
                                    profileErrorRes = null
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.action_skip))
                            }
                        }
                    }

                    OutlinedTextField(
                        value = cycleLengthText,
                        onValueChange = { cycleLengthText = it.filter(Char::isDigit).take(2) },
                        label = { Text(stringResource(R.string.onboarding_cycle_length_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(TestTags.ONBOARDING_CYCLE_LENGTH_INPUT),
                    )
                    OutlinedTextField(
                        value = periodLengthText,
                        onValueChange = { periodLengthText = it.filter(Char::isDigit).take(2) },
                        label = { Text(stringResource(R.string.onboarding_period_length_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(TestTags.ONBOARDING_PERIOD_LENGTH_INPUT),
                    )
                    OutlinedTextField(
                        value = lutealLengthText,
                        onValueChange = { lutealLengthText = it.filter(Char::isDigit).take(2) },
                        label = { Text(stringResource(R.string.onboarding_luteal_length_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(TestTags.ONBOARDING_LUTEAL_LENGTH_INPUT),
                    )

                    OutlinedButton(
                        onClick = {
                            cycleLengthText = CycleDefaults.DEFAULT_CYCLE_LENGTH_DAYS.toString()
                            periodLengthText = CycleDefaults.DEFAULT_PERIOD_LENGTH_DAYS.toString()
                            lutealLengthText = CycleDefaults.DEFAULT_LUTEAL_PHASE_DAYS.toString()
                            profileErrorRes = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag(TestTags.ONBOARDING_UNSURE_PRESET_BTN),
                    ) {
                        Text(stringResource(R.string.onboarding_unsure_preset))
                    }

                    if (profileErrorRes != null) {
                        Text(
                            text = stringResource(profileErrorRes!!),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.testTag(TestTags.ONBOARDING_PROFILE_ERROR),
                        )
                    }
                }

                4 -> {
                    Text(
                        text = stringResource(R.string.onboarding_prefs_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.onboarding_language_label),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = selectedLanguage == lang,
                                onClick = {
                                    selectedLanguage = lang
                                    onSelectLanguageImmediate(lang)
                                },
                                label = { Text(stringResource(lang.labelRes())) },
                                modifier = Modifier.testTag(TestTags.ONBOARDING_LANG_PREFIX + lang.name),
                            )
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.onboarding_reminder_toggle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Switch(
                                    checked = enableReminder,
                                    onCheckedChange = { checked ->
                                        if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS,
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) {
                                                enableReminder = true
                                            } else {
                                                notificationPermissionLauncher.launch(
                                                    Manifest.permission.POST_NOTIFICATIONS,
                                                )
                                            }
                                        } else {
                                            enableReminder = checked
                                        }
                                    },
                                    modifier = Modifier.testTag(TestTags.ONBOARDING_REMINDER_SWITCH),
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.onboarding_reminder_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
    }

    if (showDatePicker) {
        val initialMillis = (lastPeriodDate ?: today)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis = pickerState.selectedDateMillis
                        if (selectedMillis != null) {
                            val picked = Instant.ofEpochMilli(selectedMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            if (DateValidator.isFutureDate(picked, today)) {
                                profileErrorRes = R.string.onboarding_error_future_date
                            } else {
                                lastPeriodDate = picked
                                profileErrorRes = null
                            }
                        }
                        showDatePicker = false
                    },
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun PledgeRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(text = text, style = MaterialTheme.typography.bodyMedium)
    }
}
