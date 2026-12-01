package de.lunacycle.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.lunacycle.app.R
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.app.ui.util.formatBbtInputValue
import de.lunacycle.app.ui.util.formatLocalDate
import de.lunacycle.app.ui.util.labelRes
import de.lunacycle.core.domain.engine.BbtParseResult
import de.lunacycle.core.domain.engine.BbtValidationError
import de.lunacycle.core.domain.engine.DateValidator
import de.lunacycle.core.domain.model.CervicalMucus
import de.lunacycle.core.domain.model.CycleDefaults
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.FlowIntensity
import de.lunacycle.core.domain.model.IntimacyType
import de.lunacycle.core.domain.model.LhTestResult
import de.lunacycle.core.domain.model.MedicationTag
import de.lunacycle.core.domain.model.Mood
import de.lunacycle.core.domain.model.PregnancyTestResult
import de.lunacycle.core.domain.model.Symptom
import de.lunacycle.core.domain.model.TemperatureUnit
import java.time.LocalDate
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DailyLogSheet(
    date: LocalDate,
    existingLog: DailyLog?,
    yesterdayLog: DailyLog?,
    showFertilityFieldsDefault: Boolean,
    temperatureUnit: TemperatureUnit,
    onDismiss: () -> Unit,
    onSave: (DailyLog) -> Unit,
    onDelete: (LocalDate) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedFlow by remember(date, existingLog) { mutableStateOf(existingLog?.flow) }
    var selectedSymptoms by remember(date, existingLog) { mutableStateOf(existingLog?.symptoms ?: emptySet()) }
    var painLevel by remember(date, existingLog) { mutableIntStateOf(existingLog?.painLevel ?: 0) }
    var painTouched by remember(date, existingLog) { mutableStateOf(existingLog?.painLevel != null) }
    var selectedMoods by remember(date, existingLog) { mutableStateOf(existingLog?.moods ?: emptySet()) }
    var energyLevel by remember(date, existingLog) { mutableStateOf(existingLog?.energyLevel) }
    var selectedMucus by remember(date, existingLog) { mutableStateOf(existingLog?.cervicalMucus) }
    var bbtText by remember(date, existingLog, temperatureUnit) {
        mutableStateOf(
            existingLog?.bbtCelsius?.let { formatBbtInputValue(it, temperatureUnit) } ?: "",
        )
    }
    var bbtDisturbed by remember(date, existingLog) { mutableStateOf(existingLog?.bbtDisturbed ?: false) }
    var selectedLh by remember(date, existingLog) { mutableStateOf(existingLog?.lhTest) }
    var selectedPregnancy by remember(date, existingLog) { mutableStateOf(existingLog?.pregnancyTest) }
    var selectedIntimacy by remember(date, existingLog) { mutableStateOf(existingLog?.intimacy) }
    var pillTaken by remember(date, existingLog) { mutableStateOf(existingLog?.pillTaken ?: false) }
    var selectedMeds by remember(date, existingLog) { mutableStateOf(existingLog?.medications ?: emptySet()) }
    var noteText by remember(date, existingLog) { mutableStateOf(existingLog?.note ?: "") }
    var showFertilitySection by remember(date, existingLog, showFertilityFieldsDefault) {
        mutableStateOf(
            showFertilityFieldsDefault ||
                existingLog?.bbtCelsius != null ||
                existingLog?.cervicalMucus != null ||
                existingLog?.lhTest != null ||
                existingLog?.pregnancyTest != null,
        )
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val bbtParseResult = remember(bbtText, temperatureUnit) {
        DateValidator.parseAndValidateBbt(bbtText, temperatureUnit)
    }
    val bbtErrorRes = when (bbtParseResult) {
        is BbtParseResult.Invalid -> when (bbtParseResult.error) {
            BbtValidationError.MALFORMED_FORMAT,
            BbtValidationError.TOO_MANY_DECIMALS -> R.string.daily_log_bbt_error_format
            BbtValidationError.OUT_OF_RANGE_CELSIUS -> R.string.daily_log_bbt_error_range_c
            BbtValidationError.OUT_OF_RANGE_FAHRENHEIT -> R.string.daily_log_bbt_error_range_f
        }
        else -> null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag(TestTags.DAILY_LOG_SHEET),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.daily_log_title, formatLocalDate(date)),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.action_close),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                OutlinedButton(
                    onClick = {
                        if (yesterdayLog != null) {
                            // Copy non-flow fields cleanly (F30)
                            selectedSymptoms = yesterdayLog.symptoms
                            painLevel = yesterdayLog.painLevel ?: 0
                            painTouched = yesterdayLog.painLevel != null
                            selectedMoods = yesterdayLog.moods
                            energyLevel = yesterdayLog.energyLevel
                            selectedMucus = yesterdayLog.cervicalMucus
                            pillTaken = yesterdayLog.pillTaken
                            selectedMeds = yesterdayLog.medications
                        }
                    },
                    enabled = yesterdayLog != null && yesterdayLog.hasAnyContent,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(TestTags.DAILY_LOG_COPY_YESTERDAY_BTN),
                ) {
                    Text(stringResource(R.string.daily_log_copy_yesterday))
                }
            }

            // Flow section (F21)
            Text(
                text = stringResource(R.string.daily_log_flow_section),
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FlowIntensity.entries.forEach { flow ->
                    FilterChip(
                        selected = selectedFlow == flow,
                        onClick = { selectedFlow = if (selectedFlow == flow) null else flow },
                        label = { Text(stringResource(flow.labelRes())) },
                        modifier = Modifier.testTag(TestTags.DAILY_LOG_FLOW_PREFIX + flow.name),
                    )
                }
            }
            if (selectedFlow == FlowIntensity.SPOTTING) {
                Text(
                    text = stringResource(R.string.daily_log_spotting_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider()

            // Physical symptoms + pain slider (F22)
            Text(
                text = stringResource(R.string.daily_log_symptoms_section),
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Symptom.entries.forEach { symptom ->
                    val selected = symptom in selectedSymptoms
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedSymptoms = if (selected) {
                                selectedSymptoms - symptom
                            } else {
                                selectedSymptoms + symptom
                            }
                        },
                        label = { Text(stringResource(symptom.labelRes())) },
                        modifier = Modifier.testTag(TestTags.DAILY_LOG_SYMPTOM_PREFIX + symptom.name),
                    )
                }
            }
            Text(
                text = stringResource(R.string.daily_log_pain_label, painLevel),
                style = MaterialTheme.typography.bodyMedium,
            )
            Slider(
                value = painLevel.toFloat(),
                onValueChange = {
                    painLevel = it.roundToInt().coerceIn(0, CycleDefaults.MAX_PAIN_LEVEL)
                    painTouched = true
                },
                valueRange = 0f..CycleDefaults.MAX_PAIN_LEVEL.toFloat(),
                steps = CycleDefaults.MAX_PAIN_LEVEL - 1,
                modifier = Modifier.testTag(TestTags.DAILY_LOG_PAIN_SLIDER),
            )

            HorizontalDivider()

            // Mood & Energy (F23)
            Text(
                text = stringResource(R.string.daily_log_moods_section),
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Mood.entries.forEach { mood ->
                    val selected = mood in selectedMoods
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedMoods = if (selected) selectedMoods - mood else selectedMoods + mood
                        },
                        label = { Text(stringResource(mood.labelRes())) },
                        modifier = Modifier.testTag(TestTags.DAILY_LOG_MOOD_PREFIX + mood.name),
                    )
                }
            }
            Text(
                text = stringResource(R.string.daily_log_energy_label),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..5).forEach { level ->
                    FilterChip(
                        selected = energyLevel == level,
                        onClick = { energyLevel = if (energyLevel == level) null else level },
                        label = { Text(level.toString()) },
                        modifier = Modifier.testTag(TestTags.DAILY_LOG_ENERGY_PREFIX + level),
                    )
                }
            }

            HorizontalDivider()

            // Fertility & NFP (F24-F26)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.daily_log_fertility_section),
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(onClick = { showFertilitySection = !showFertilitySection }) {
                    Text(if (showFertilitySection) "−" else "+")
                }
            }
            if (showFertilitySection) {
                Text(
                    text = stringResource(R.string.daily_log_mucus_label),
                    style = MaterialTheme.typography.bodyMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CervicalMucus.entries.forEach { mucus ->
                        FilterChip(
                            selected = selectedMucus == mucus,
                            onClick = { selectedMucus = if (selectedMucus == mucus) null else mucus },
                            label = { Text(stringResource(mucus.labelRes())) },
                            modifier = Modifier.testTag(TestTags.DAILY_LOG_MUCUS_PREFIX + mucus.name),
                        )
                    }
                }

                OutlinedTextField(
                    value = bbtText,
                    onValueChange = { bbtText = it },
                    label = {
                        Text(
                            if (temperatureUnit == TemperatureUnit.CELSIUS) {
                                stringResource(R.string.daily_log_bbt_label_c)
                            } else {
                                stringResource(R.string.daily_log_bbt_label_f)
                            },
                        )
                    },
                    isError = bbtErrorRes != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TestTags.DAILY_LOG_BBT_INPUT),
                )
                if (bbtErrorRes != null) {
                    Text(
                        text = stringResource(bbtErrorRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag(TestTags.DAILY_LOG_BBT_ERROR),
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = bbtDisturbed,
                        onCheckedChange = { bbtDisturbed = it },
                        modifier = Modifier.testTag(TestTags.DAILY_LOG_BBT_DISTURBED_CHECK),
                    )
                    Text(
                        text = stringResource(R.string.daily_log_bbt_disturbed),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                Text(
                    text = stringResource(R.string.daily_log_lh_label),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LhTestResult.entries.forEach { lh ->
                        FilterChip(
                            selected = selectedLh == lh,
                            onClick = { selectedLh = if (selectedLh == lh) null else lh },
                            label = { Text(stringResource(lh.labelRes())) },
                            modifier = Modifier.testTag(TestTags.DAILY_LOG_LH_PREFIX + lh.name),
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.daily_log_preg_label),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PregnancyTestResult.entries.forEach { preg ->
                        FilterChip(
                            selected = selectedPregnancy == preg,
                            onClick = { selectedPregnancy = if (selectedPregnancy == preg) null else preg },
                            label = { Text(stringResource(preg.labelRes())) },
                            modifier = Modifier.testTag(TestTags.DAILY_LOG_PREGNANCY_PREFIX + preg.name),
                        )
                    }
                }
            }

            HorizontalDivider()

            // Intimacy, Pill & Meds (F27)
            Text(
                text = stringResource(R.string.daily_log_intimacy_section),
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IntimacyType.entries.forEach { intimacy ->
                    FilterChip(
                        selected = selectedIntimacy == intimacy,
                        onClick = {
                            selectedIntimacy = if (selectedIntimacy == intimacy) null else intimacy
                        },
                        label = { Text(stringResource(intimacy.labelRes())) },
                        modifier = Modifier.testTag(TestTags.DAILY_LOG_INTIMACY_PREFIX + intimacy.name),
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = pillTaken,
                    onCheckedChange = { pillTaken = it },
                    modifier = Modifier.testTag(TestTags.DAILY_LOG_PILL_CHECK),
                )
                Text(
                    text = stringResource(R.string.daily_log_pill_taken),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MedicationTag.entries.forEach { med ->
                    val selected = med in selectedMeds
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedMeds = if (selected) selectedMeds - med else selectedMeds + med
                        },
                        label = { Text(stringResource(med.labelRes())) },
                        modifier = Modifier.testTag(TestTags.DAILY_LOG_MED_PREFIX + med.name),
                    )
                }
            }

            // Free-text Notes (F28)
            OutlinedTextField(
                value = noteText,
                onValueChange = { next ->
                    if (next.length <= CycleDefaults.MAX_NOTE_LENGTH) {
                        noteText = next
                    }
                },
                label = { Text(stringResource(R.string.daily_log_note_label)) },
                supportingText = {
                    Text(stringResource(R.string.daily_log_note_counter, noteText.length, CycleDefaults.MAX_NOTE_LENGTH))
                },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestTags.DAILY_LOG_NOTE_INPUT),
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (existingLog != null && existingLog.hasAnyContent) {
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(TestTags.DAILY_LOG_DELETE_BTN),
                    ) {
                        Text(
                            text = stringResource(R.string.daily_log_delete_entry),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                Button(
                    onClick = {
                        val bbtCelsius = when (bbtParseResult) {
                            is BbtParseResult.Valid -> bbtParseResult.celsius
                            BbtParseResult.Empty -> null
                            is BbtParseResult.Invalid -> return@Button
                        }
                        val log = DailyLog(
                            date = date,
                            flow = selectedFlow,
                            symptoms = selectedSymptoms,
                            painLevel = if (painTouched || painLevel > 0) painLevel else null,
                            moods = selectedMoods,
                            energyLevel = energyLevel,
                            cervicalMucus = selectedMucus,
                            bbtCelsius = bbtCelsius,
                            bbtDisturbed = bbtDisturbed,
                            lhTest = selectedLh,
                            pregnancyTest = selectedPregnancy,
                            intimacy = selectedIntimacy,
                            pillTaken = pillTaken,
                            medications = selectedMeds,
                            note = noteText,
                        )
                        onSave(log)
                    },
                    enabled = bbtParseResult !is BbtParseResult.Invalid,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag(TestTags.DAILY_LOG_SAVE_BTN),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.daily_log_delete_confirm_title)) },
            text = { Text(stringResource(R.string.daily_log_delete_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(date)
                    },
                    modifier = Modifier.testTag(TestTags.DAILY_LOG_DELETE_CONFIRM_BTN),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
