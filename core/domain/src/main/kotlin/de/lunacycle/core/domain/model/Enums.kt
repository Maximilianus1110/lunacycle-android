package de.lunacycle.core.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class FlowIntensity(val level: Int) {
    SPOTTING(1),
    LIGHT(2),
    MEDIUM(3),
    HEAVY(4),
    VERY_HEAVY(5),
    ;

    val isMenstrualFlow: Boolean
        get() = this != SPOTTING
}

@Serializable
enum class Symptom {
    CRAMPS,
    HEADACHE,
    BACK_PAIN,
    BREAST_TENDERNESS,
    BLOATING,
    ACNE,
    FATIGUE,
    NAUSEA,
    DIZZINESS,
    CRAVINGS,
    DIGESTION,
    INSOMNIA,
}

@Serializable
enum class Mood {
    HAPPY,
    IRRITABLE,
    SAD,
    ANXIOUS,
    SENSITIVE,
    STRESSED,
    MOTIVATED,
}

@Serializable
enum class CervicalMucus {
    DRY,
    STICKY,
    CREAMY,
    WATERY,
    EGG_WHITE,
}

@Serializable
enum class LhTestResult {
    NEGATIVE,
    POSITIVE,
    PEAK,
}

@Serializable
enum class PregnancyTestResult {
    NEGATIVE,
    POSITIVE,
}

@Serializable
enum class IntimacyType {
    PROTECTED,
    UNPROTECTED,
    HIGH_LIBIDO,
    LOW_LIBIDO,
}

@Serializable
enum class MedicationTag {
    PAINKILLER,
    MAGNESIUM_IRON,
    OTHER,
}

@Serializable
enum class TrackingGoal {
    GENERAL_CYCLE,
    FERTILITY_AWARENESS,
    TRYING_TO_CONCEIVE,
}

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
enum class AppLanguage(val languageTag: String?) {
    SYSTEM(null),
    GERMAN("de"),
    ENGLISH("en"),
}

@Serializable
enum class TemperatureUnit {
    CELSIUS,
    FAHRENHEIT,
}

@Serializable
enum class WeekStartDay {
    MONDAY,
    SUNDAY,
}

@Serializable
enum class LockTimeout(val timeoutMillis: Long) {
    IMMEDIATE(0L),
    ONE_MINUTE(60_000L),
    FIVE_MINUTES(300_000L),
}

@Serializable
enum class RegularityStatus {
    INSUFFICIENT_DATA,
    REGULAR,
    SLIGHTLY_VARIABLE,
    IRREGULAR,
}

@Serializable
enum class ConfidenceLevel {
    BASELINE,
    LOW,
    MEDIUM,
    HIGH,
}
