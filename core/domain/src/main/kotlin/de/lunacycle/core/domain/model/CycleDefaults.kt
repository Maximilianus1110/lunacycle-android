package de.lunacycle.core.domain.model

/**
 * Physiological defaults and clamping bounds used across cycle tracking and predictions.
 */
object CycleDefaults {
    const val DEFAULT_CYCLE_LENGTH_DAYS = 28
    const val DEFAULT_PERIOD_LENGTH_DAYS = 5
    const val DEFAULT_LUTEAL_PHASE_DAYS = 14
    const val MIN_CYCLE_LENGTH_DAYS = 15
    const val MAX_CYCLE_LENGTH_DAYS = 60

    // Period & luteal physiological bounds
    const val MIN_PERIOD_LENGTH_DAYS = 1
    const val MAX_PERIOD_LENGTH_DAYS = 14
    const val MIN_LUTEAL_PHASE_DAYS = 9
    const val MAX_LUTEAL_PHASE_DAYS = 18

    // Cycle construction & normalization
    const val MIN_CYCLE_SEPARATION_DAYS = 10
    const val LONG_BLEEDING_THRESHOLD_DAYS = 8
    const val MAX_ACTIVE_MENSTRUATION_DISPLAY_DAYS = 10

    // Daily log & BBT bounds
    const val MAX_NOTE_LENGTH = 2000
    const val MIN_PAIN_LEVEL = 0
    const val MAX_PAIN_LEVEL = 10
    const val MIN_ENERGY_LEVEL = 1
    const val MAX_ENERGY_LEVEL = 5
    const val MIN_BBT_CELSIUS = 34.00
    const val MAX_BBT_CELSIUS = 42.00
    const val MIN_BBT_FAHRENHEIT = 93.0
    const val MAX_BBT_FAHRENHEIT = 107.6
    const val MIN_CANONICAL_BBT_CELSIUS = 33.89

    // Prediction, outlier & variability thresholds
    const val ROLLING_WINDOW_CYCLES = 6
    const val DEFAULT_PROJECTION_COUNT = 6
    const val OUTLIER_MIN_CYCLE_DAYS = 18
    const val OUTLIER_MAX_CYCLE_DAYS = 45
    const val OUTLIER_MEDIAN_DEVIATION_DAYS = 10.0
    const val OUTLIER_MEDIAN_MIN_CYCLES = 4
    const val REGULARITY_MAX_SD_DAYS = 3.0
    const val SLIGHTLY_VARIABLE_MAX_SD_DAYS = 7.0
    const val DEFAULT_UNCERTAINTY_DAYS = 3

    // Reminder bounds
    const val DEFAULT_PERIOD_REMINDER_DAYS_BEFORE = 2
    const val MIN_PERIOD_REMINDER_DAYS_BEFORE = 0
    const val MAX_PERIOD_REMINDER_DAYS_BEFORE = 7
}

/**
 * High-level menstrual cycle phases.
 */
enum class CyclePhase {
    MENSTRUATION,
    FOLLICULAR,
    OVULATION,
    LUTEAL,
}
