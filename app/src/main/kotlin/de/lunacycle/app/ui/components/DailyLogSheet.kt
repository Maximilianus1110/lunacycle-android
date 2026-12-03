package de.lunacycle.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MoodBad
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SentimentNeutral
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.SentimentVeryDissatisfied
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.lunacycle.app.R
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.app.ui.theme.LocalLunaCycleColors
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

private fun FlowIntensity.icon(): ImageVector = Icons.Default.WaterDrop

private fun Symptom.icon(): ImageVector = when (this) {
    Symptom.CRAMPS -> Icons.Default.Waves
    Symptom.HEADACHE -> Icons.Default.Psychology
    Symptom.BACK_PAIN -> Icons.Default.AccessibilityNew
    Symptom.BREAST_TENDERNESS -> Icons.Default.Spa
    Symptom.BLOATING -> Icons.Default.Cloud
    Symptom.ACNE -> Icons.Default.FaceRetouchingNatural
    Symptom.FATIGUE -> Icons.Default.Bedtime
    Symptom.NAUSEA -> Icons.Default.Air
    Symptom.DIZZINESS -> Icons.Default.AutoAwesome
    Symptom.CRAVINGS -> Icons.Default.Cookie
    Symptom.DIGESTION -> Icons.Default.Eco
    Symptom.INSOMNIA -> Icons.Default.Bedtime
}

private fun Mood.icon(): ImageVector = when (this) {
    Mood.HAPPY -> Icons.Default.SentimentSatisfiedAlt
    Mood.IRRITABLE -> Icons.Default.Bolt
    Mood.SAD -> Icons.Default.MoodBad
    Mood.ANXIOUS -> Icons.Default.SentimentVeryDissatisfied
    Mood.SENSITIVE -> Icons.Default.LocalFlorist
    Mood.STRESSED -> Icons.Default.SentimentNeutral
    Mood.MOTIVATED -> Icons.Default.WbSunny
}

private fun CervicalMucus.icon(): ImageVector = when (this) {
    CervicalMucus.DRY -> Icons.Default.Air
    CervicalMucus.STICKY -> Icons.Default.Grain
    CervicalMucus.CREAMY -> Icons.Default.Cloud
    CervicalMucus.WATERY -> Icons.Default.Opacity
    CervicalMucus.EGG_WHITE -> Icons.Default.WaterDrop
}

private fun IntimacyType.icon(): ImageVector = when (this) {
    IntimacyType.PROTECTED -> Icons.Default.Shield
    IntimacyType.UNPROTECTED -> Icons.Default.Favorite
    IntimacyType.HIGH_LIBIDO -> Icons.Default.AutoAwesome
    IntimacyType.LOW_LIBIDO -> Icons.Default.FavoriteBorder
}

private fun MedicationTag.icon(): ImageVector = when (this) {
    MedicationTag.PAINKILLER -> Icons.Default.Healing
    MedicationTag.MAGNESIUM_IRON -> Icons.Default.Eco
    MedicationTag.OTHER -> Icons.Default.Medication
}

@Composable
private fun CollapsibleLogSection(
    title: String,
    expanded: Boolean,
    selectedCount: Int,
    accentColor: Color,
    toggleTestTag: String,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    val palette = LocalLunaCycleColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onToggle)
                .padding(vertical = 6.dp, horizontal = 2.dp)
                .testTag(toggleTestTag),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selectedCount > 0) {
                    Surface(
                        color = accentColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                    ) {
                        Text(
                            text = stringResource(R.string.daily_log_section_selected_count, selectedCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = palette.lutealWarm,
                )
            }
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                content()
            }
        }
    }
}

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
    val palette = LocalLunaCycleColors.current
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

    // Multi-option sections start collapsed by default to keep daily logging calm and focused.
    var showSymptomsSection by remember(date) { mutableStateOf(false) }
    var showMoodsSection by remember(date) { mutableStateOf(false) }
    var showFertilitySection by remember(date, existingLog, showFertilityFieldsDefault) {
        mutableStateOf(
            showFertilityFieldsDefault ||
                existingLog?.bbtCelsius != null ||
                existingLog?.cervicalMucus != null ||
                existingLog?.lhTest != null ||
                existingLog?.pregnancyTest != null,
        )
    }
    var showIntimacySection by remember(date) { mutableStateOf(false) }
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

    val symptomsSelectedCount = selectedSymptoms.size + if (painLevel > 0) 1 else 0
    val moodsSelectedCount = selectedMoods.size + if (energyLevel != null) 1 else 0
    val fertilitySelectedCount = listOfNotNull(
        selectedMucus,
        bbtText.takeIf { it.isNotBlank() },
        selectedLh,
        selectedPregnancy,
    ).size
    val intimacySelectedCount = (if (selectedIntimacy != null) 1 else 0) +
        (if (pillTaken) 1 else 0) +
        selectedMeds.size

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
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
                    style = MaterialTheme.typography.headlineSmall,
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
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(TestTags.DAILY_LOG_COPY_YESTERDAY_BTN),
                ) {
                    Text(stringResource(R.string.daily_log_copy_yesterday))
                }
            }

            // Flow section — simple 1–5 scale just like Energy Level (F21)
            Text(
                text = stringResource(R.string.daily_log_flow_section),
                style = MaterialTheme.typography.titleLarge,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlowIntensity.entries.forEach { flow ->
                    PebbleChoiceTile(
                        selected = selectedFlow == flow,
                        label = flow.level.toString(),
                        icon = flow.icon(),
                        accentColor = palette.period,
                        onClick = { selectedFlow = if (selectedFlow == flow) null else flow },
                        modifier = Modifier.testTag(TestTags.DAILY_LOG_FLOW_PREFIX + flow.name),
                    )
                }
            }
            selectedFlow?.let { flow ->
                Text(
                    text = stringResource(
                        R.string.daily_log_flow_level_hint,
                        flow.level,
                        stringResource(flow.labelRes()),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.period,
                )
                if (flow == FlowIntensity.SPOTTING) {
                    Text(
                        text = stringResource(R.string.daily_log_spotting_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            BotanicalSectionDivider()

            // Physical symptoms + pain slider (F22) — collapsed by default
            CollapsibleLogSection(
                title = stringResource(R.string.daily_log_symptoms_section),
                expanded = showSymptomsSection,
                selectedCount = symptomsSelectedCount,
                accentColor = palette.lutealWarm,
                toggleTestTag = TestTags.DAILY_LOG_SYMPTOMS_TOGGLE,
                onToggle = { showSymptomsSection = !showSymptomsSection },
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Symptom.entries.forEach { symptom ->
                        val selected = symptom in selectedSymptoms
                        PebbleChoiceTile(
                            selected = selected,
                            label = stringResource(symptom.labelRes()),
                            icon = symptom.icon(),
                            accentColor = palette.lutealWarm,
                            onClick = {
                                selectedSymptoms = if (selected) {
                                    selectedSymptoms - symptom
                                } else {
                                    selectedSymptoms + symptom
                                }
                            },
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
            }

            BotanicalSectionDivider()

            // Mood & Energy (F23) — collapsed by default
            CollapsibleLogSection(
                title = stringResource(R.string.daily_log_moods_section),
                expanded = showMoodsSection,
                selectedCount = moodsSelectedCount,
                accentColor = palette.fertile,
                toggleTestTag = TestTags.DAILY_LOG_MOODS_TOGGLE,
                onToggle = { showMoodsSection = !showMoodsSection },
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Mood.entries.forEach { mood ->
                        val selected = mood in selectedMoods
                        PebbleChoiceTile(
                            selected = selected,
                            label = stringResource(mood.labelRes()),
                            icon = mood.icon(),
                            accentColor = palette.fertile,
                            onClick = {
                                selectedMoods = if (selected) selectedMoods - mood else selectedMoods + mood
                            },
                            modifier = Modifier.testTag(TestTags.DAILY_LOG_MOOD_PREFIX + mood.name),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.daily_log_energy_label),
                    style = MaterialTheme.typography.bodyMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (1..5).forEach { level ->
                        PebbleChoiceTile(
                            selected = energyLevel == level,
                            label = level.toString(),
                            icon = Icons.Default.BatteryChargingFull,
                            accentColor = palette.botanicalGold,
                            onClick = { energyLevel = if (energyLevel == level) null else level },
                            modifier = Modifier.testTag(TestTags.DAILY_LOG_ENERGY_PREFIX + level),
                        )
                    }
                }
            }

            BotanicalSectionDivider()

            // Fertility & NFP (F24-F26) — collapsible
            CollapsibleLogSection(
                title = stringResource(R.string.daily_log_fertility_section),
                expanded = showFertilitySection,
                selectedCount = fertilitySelectedCount,
                accentColor = palette.ovulation,
                toggleTestTag = TestTags.DAILY_LOG_FERTILITY_TOGGLE,
                onToggle = { showFertilitySection = !showFertilitySection },
            ) {
                Text(
                    text = stringResource(R.string.daily_log_mucus_label),
                    style = MaterialTheme.typography.bodyMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CervicalMucus.entries.forEach { mucus ->
                        PebbleChoiceTile(
                            selected = selectedMucus == mucus,
                            label = stringResource(mucus.labelRes()),
                            icon = mucus.icon(),
                            accentColor = palette.ovulation,
                            onClick = { selectedMucus = if (selectedMucus == mucus) null else mucus },
                            modifier = Modifier.testTag(TestTags.DAILY_LOG_MUCUS_PREFIX + mucus.name),
                        )
                    }
                }

                OutlinedTextField(
                    value = bbtText,
                    onValueChange = { bbtText = it },
                    leadingIcon = { Icon(Icons.Default.Thermostat, contentDescription = null) },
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
                    shape = RoundedCornerShape(16.dp),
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LhTestResult.entries.forEach { lh ->
                        PebbleChoiceTile(
                            selected = selectedLh == lh,
                            label = stringResource(lh.labelRes()),
                            icon = Icons.Default.SelfImprovement,
                            accentColor = palette.ovulation,
                            onClick = { selectedLh = if (selectedLh == lh) null else lh },
                            modifier = Modifier.testTag(TestTags.DAILY_LOG_LH_PREFIX + lh.name),
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.daily_log_preg_label),
                    style = MaterialTheme.typography.bodyMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PregnancyTestResult.entries.forEach { preg ->
                        PebbleChoiceTile(
                            selected = selectedPregnancy == preg,
                            label = stringResource(preg.labelRes()),
                            icon = Icons.Default.FavoriteBorder,
                            accentColor = palette.period,
                            onClick = { selectedPregnancy = if (selectedPregnancy == preg) null else preg },
                            modifier = Modifier.testTag(TestTags.DAILY_LOG_PREGNANCY_PREFIX + preg.name),
                        )
                    }
                }
            }

            BotanicalSectionDivider()

            // Intimacy, Pill & Meds (F27) — collapsed by default
            CollapsibleLogSection(
                title = stringResource(R.string.daily_log_intimacy_section),
                expanded = showIntimacySection,
                selectedCount = intimacySelectedCount,
                accentColor = palette.period,
                toggleTestTag = TestTags.DAILY_LOG_INTIMACY_TOGGLE,
                onToggle = { showIntimacySection = !showIntimacySection },
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IntimacyType.entries.forEach { intimacy ->
                        PebbleChoiceTile(
                            selected = selectedIntimacy == intimacy,
                            label = stringResource(intimacy.labelRes()),
                            icon = intimacy.icon(),
                            accentColor = palette.period,
                            onClick = {
                                selectedIntimacy = if (selectedIntimacy == intimacy) null else intimacy
                            },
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
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MedicationTag.entries.forEach { med ->
                        val selected = med in selectedMeds
                        PebbleChoiceTile(
                            selected = selected,
                            label = stringResource(med.labelRes()),
                            icon = med.icon(),
                            accentColor = palette.fertile,
                            onClick = {
                                selectedMeds = if (selected) selectedMeds - med else selectedMeds + med
                            },
                            modifier = Modifier.testTag(TestTags.DAILY_LOG_MED_PREFIX + med.name),
                        )
                    }
                }
            }

            BotanicalSectionDivider()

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
                shape = RoundedCornerShape(18.dp),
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
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .heightIn(min = 50.dp)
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
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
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
