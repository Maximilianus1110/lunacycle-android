package de.lunacycle.app.ui.util

import android.content.Context
import de.lunacycle.app.R
import de.lunacycle.core.domain.engine.DateValidator
import de.lunacycle.core.domain.model.AppLanguage
import de.lunacycle.core.domain.model.CervicalMucus
import de.lunacycle.core.domain.model.ConfidenceLevel
import de.lunacycle.core.domain.model.CyclePhase
import de.lunacycle.core.domain.model.FlowIntensity
import de.lunacycle.core.domain.model.IntimacyType
import de.lunacycle.core.domain.model.LhTestResult
import de.lunacycle.core.domain.model.LockTimeout
import de.lunacycle.core.domain.model.MedicationTag
import de.lunacycle.core.domain.model.Mood
import de.lunacycle.core.domain.model.PregnancyTestResult
import de.lunacycle.core.domain.model.RegularityStatus
import de.lunacycle.core.domain.model.Symptom
import de.lunacycle.core.domain.model.TemperatureUnit
import de.lunacycle.core.domain.model.ThemeMode
import de.lunacycle.core.domain.model.TrackingGoal
import de.lunacycle.core.domain.model.WeekStartDay
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

fun CyclePhase.labelRes(): Int = when (this) {
    CyclePhase.MENSTRUATION -> R.string.phase_menstruation
    CyclePhase.FOLLICULAR -> R.string.phase_follicular
    CyclePhase.OVULATION -> R.string.phase_ovulation
    CyclePhase.LUTEAL -> R.string.phase_luteal
}

fun FlowIntensity.labelRes(): Int = when (this) {
    FlowIntensity.SPOTTING -> R.string.flow_spotting
    FlowIntensity.LIGHT -> R.string.flow_light
    FlowIntensity.MEDIUM -> R.string.flow_medium
    FlowIntensity.HEAVY -> R.string.flow_heavy
    FlowIntensity.VERY_HEAVY -> R.string.flow_very_heavy
}

fun Symptom.labelRes(): Int = when (this) {
    Symptom.CRAMPS -> R.string.symptom_cramps
    Symptom.HEADACHE -> R.string.symptom_headache
    Symptom.BACK_PAIN -> R.string.symptom_back_pain
    Symptom.BREAST_TENDERNESS -> R.string.symptom_breast_tenderness
    Symptom.BLOATING -> R.string.symptom_bloating
    Symptom.ACNE -> R.string.symptom_acne
    Symptom.FATIGUE -> R.string.symptom_fatigue
    Symptom.NAUSEA -> R.string.symptom_nausea
    Symptom.DIZZINESS -> R.string.symptom_dizziness
    Symptom.CRAVINGS -> R.string.symptom_cravings
    Symptom.DIGESTION -> R.string.symptom_digestion
    Symptom.INSOMNIA -> R.string.symptom_insomnia
}

fun Mood.labelRes(): Int = when (this) {
    Mood.HAPPY -> R.string.mood_happy
    Mood.IRRITABLE -> R.string.mood_irritable
    Mood.SAD -> R.string.mood_sad
    Mood.ANXIOUS -> R.string.mood_anxious
    Mood.SENSITIVE -> R.string.mood_sensitive
    Mood.STRESSED -> R.string.mood_stressed
    Mood.MOTIVATED -> R.string.mood_motivated
}

fun CervicalMucus.labelRes(): Int = when (this) {
    CervicalMucus.DRY -> R.string.mucus_dry
    CervicalMucus.STICKY -> R.string.mucus_sticky
    CervicalMucus.CREAMY -> R.string.mucus_creamy
    CervicalMucus.WATERY -> R.string.mucus_watery
    CervicalMucus.EGG_WHITE -> R.string.mucus_egg_white
}

fun LhTestResult.labelRes(): Int = when (this) {
    LhTestResult.NEGATIVE -> R.string.lh_negative
    LhTestResult.POSITIVE -> R.string.lh_positive
    LhTestResult.PEAK -> R.string.lh_peak
}

fun PregnancyTestResult.labelRes(): Int = when (this) {
    PregnancyTestResult.NEGATIVE -> R.string.preg_negative
    PregnancyTestResult.POSITIVE -> R.string.preg_positive
}

fun IntimacyType.labelRes(): Int = when (this) {
    IntimacyType.PROTECTED -> R.string.intimacy_protected
    IntimacyType.UNPROTECTED -> R.string.intimacy_unprotected
    IntimacyType.HIGH_LIBIDO -> R.string.intimacy_high_libido
    IntimacyType.LOW_LIBIDO -> R.string.intimacy_low_libido
}

fun MedicationTag.labelRes(): Int = when (this) {
    MedicationTag.PAINKILLER -> R.string.med_painkiller
    MedicationTag.MAGNESIUM_IRON -> R.string.med_magnesium_iron
    MedicationTag.OTHER -> R.string.med_other
}

fun RegularityStatus.labelRes(): Int = when (this) {
    RegularityStatus.INSUFFICIENT_DATA -> R.string.regularity_insufficient
    RegularityStatus.REGULAR -> R.string.regularity_regular
    RegularityStatus.SLIGHTLY_VARIABLE -> R.string.regularity_variable
    RegularityStatus.IRREGULAR -> R.string.regularity_irregular
}

fun ConfidenceLevel.label(context: Context, uncertaintyDays: Int): String = when (this) {
    ConfidenceLevel.BASELINE -> context.getString(R.string.confidence_baseline)
    ConfidenceLevel.LOW -> context.getString(R.string.confidence_low, uncertaintyDays)
    ConfidenceLevel.MEDIUM -> context.getString(R.string.confidence_medium, uncertaintyDays)
    ConfidenceLevel.HIGH -> context.getString(R.string.confidence_high, uncertaintyDays)
}

fun AppLanguage.labelRes(): Int = when (this) {
    AppLanguage.SYSTEM -> R.string.lang_system
    AppLanguage.GERMAN -> R.string.lang_german
    AppLanguage.ENGLISH -> R.string.lang_english
}

fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

fun WeekStartDay.labelRes(): Int = when (this) {
    WeekStartDay.MONDAY -> R.string.week_monday
    WeekStartDay.SUNDAY -> R.string.week_sunday
}

fun TemperatureUnit.labelRes(): Int = when (this) {
    TemperatureUnit.CELSIUS -> R.string.unit_celsius
    TemperatureUnit.FAHRENHEIT -> R.string.unit_fahrenheit
}

fun LockTimeout.labelRes(): Int = when (this) {
    LockTimeout.IMMEDIATE -> R.string.timeout_immediate
    LockTimeout.ONE_MINUTE -> R.string.timeout_one_min
    LockTimeout.FIVE_MINUTES -> R.string.timeout_five_min
}

fun TrackingGoal.titleRes(): Int = when (this) {
    TrackingGoal.GENERAL_CYCLE -> R.string.onboarding_goal_general
    TrackingGoal.FERTILITY_AWARENESS -> R.string.onboarding_goal_fertility
    TrackingGoal.TRYING_TO_CONCEIVE -> R.string.onboarding_goal_ttc
}

fun TrackingGoal.descRes(): Int = when (this) {
    TrackingGoal.GENERAL_CYCLE -> R.string.onboarding_goal_general_desc
    TrackingGoal.FERTILITY_AWARENESS -> R.string.onboarding_goal_fertility_desc
    TrackingGoal.TRYING_TO_CONCEIVE -> R.string.onboarding_goal_ttc_desc
}

fun formatLocalDate(date: LocalDate, locale: Locale = Locale.getDefault()): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

fun formatShortDate(date: LocalDate, locale: Locale = Locale.getDefault()): String =
    date.format(DateTimeFormatter.ofPattern("dd.MM.", locale))

fun formatYearMonth(yearMonth: YearMonth, locale: Locale = Locale.getDefault()): String =
    yearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }

fun formatBbt(celsius: Double, unit: TemperatureUnit): String {
    val value = when (unit) {
        TemperatureUnit.CELSIUS -> DateValidator.roundToTwoDecimals(celsius)
        TemperatureUnit.FAHRENHEIT -> DateValidator.celsiusToFahrenheit(celsius)
    }
    val symbol = if (unit == TemperatureUnit.CELSIUS) "°C" else "°F"
    return String.format(Locale.US, "%.2f %s", value, symbol)
}

fun formatBbtInputValue(celsius: Double, unit: TemperatureUnit): String {
    val value = when (unit) {
        TemperatureUnit.CELSIUS -> DateValidator.roundToTwoDecimals(celsius)
        TemperatureUnit.FAHRENHEIT -> DateValidator.celsiusToFahrenheit(celsius)
    }
    return String.format(Locale.US, "%.2f", value)
}
