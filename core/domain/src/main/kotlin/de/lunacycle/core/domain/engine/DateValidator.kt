package de.lunacycle.core.domain.engine

import de.lunacycle.core.domain.model.CycleDefaults
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.TemperatureUnit
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val error: ValidationError) : ValidationResult
}

enum class ValidationError {
    FUTURE_DATE,
    FUTURE_START_DATE,
    FUTURE_END_DATE,
    END_BEFORE_START,
    NOTE_TOO_LONG,
    BBT_OUT_OF_RANGE,
    PAIN_OUT_OF_RANGE,
    ENERGY_OUT_OF_RANGE,
    CYCLE_LENGTH_OUT_OF_BOUNDS,
    PERIOD_LENGTH_OUT_OF_BOUNDS,
    LUTEAL_LENGTH_OUT_OF_BOUNDS,
}

sealed interface BbtParseResult {
    data object Empty : BbtParseResult
    data class Valid(val celsius: Double, val displayValue: Double) : BbtParseResult
    data class Invalid(val error: BbtValidationError) : BbtParseResult
}

enum class BbtValidationError {
    MALFORMED_FORMAT,
    TOO_MANY_DECIMALS,
    OUT_OF_RANGE_CELSIUS,
    OUT_OF_RANGE_FAHRENHEIT,
}

object DateValidator {
    private val BBT_DECIMAL_REGEX = Regex("""^\d+(\.\d+)?$""")

    fun isFutureDate(date: LocalDate, today: LocalDate): Boolean =
        date.isAfter(today)

    fun validateNotFuture(date: LocalDate, today: LocalDate): ValidationResult =
        if (isFutureDate(date, today)) {
            ValidationResult.Invalid(ValidationError.FUTURE_DATE)
        } else {
            ValidationResult.Valid
        }

    fun validatePeriodRange(
        startDate: LocalDate,
        endDate: LocalDate?,
        today: LocalDate,
    ): ValidationResult = when {
        startDate.isAfter(today) -> ValidationResult.Invalid(ValidationError.FUTURE_START_DATE)
        endDate != null && endDate.isAfter(today) -> ValidationResult.Invalid(ValidationError.FUTURE_END_DATE)
        endDate != null && endDate.isBefore(startDate) -> ValidationResult.Invalid(ValidationError.END_BEFORE_START)
        else -> ValidationResult.Valid
    }

    fun validateNote(note: String): ValidationResult =
        if (note.length > CycleDefaults.MAX_NOTE_LENGTH) {
            ValidationResult.Invalid(ValidationError.NOTE_TOO_LONG)
        } else {
            ValidationResult.Valid
        }

    fun validateDailyLog(log: DailyLog, today: LocalDate): ValidationResult = when {
        log.date.isAfter(today) -> ValidationResult.Invalid(ValidationError.FUTURE_DATE)
        log.note.length > CycleDefaults.MAX_NOTE_LENGTH -> ValidationResult.Invalid(ValidationError.NOTE_TOO_LONG)
        log.bbtCelsius != null && !isValidCanonicalBbtCelsius(log.bbtCelsius) ->
            ValidationResult.Invalid(ValidationError.BBT_OUT_OF_RANGE)
        log.painLevel != null && log.painLevel !in CycleDefaults.MIN_PAIN_LEVEL..CycleDefaults.MAX_PAIN_LEVEL ->
            ValidationResult.Invalid(ValidationError.PAIN_OUT_OF_RANGE)
        log.energyLevel != null && log.energyLevel !in CycleDefaults.MIN_ENERGY_LEVEL..CycleDefaults.MAX_ENERGY_LEVEL ->
            ValidationResult.Invalid(ValidationError.ENERGY_OUT_OF_RANGE)
        else -> ValidationResult.Valid
    }

    fun clampCycleLength(days: Int): Int =
        days.coerceIn(CycleDefaults.MIN_CYCLE_LENGTH_DAYS, CycleDefaults.MAX_CYCLE_LENGTH_DAYS)

    fun clampPeriodLength(days: Int): Int =
        days.coerceIn(CycleDefaults.MIN_PERIOD_LENGTH_DAYS, CycleDefaults.MAX_PERIOD_LENGTH_DAYS)

    fun clampLutealPhase(days: Int): Int =
        days.coerceIn(CycleDefaults.MIN_LUTEAL_PHASE_DAYS, CycleDefaults.MAX_LUTEAL_PHASE_DAYS)

    fun clampReminderDaysBefore(days: Int): Int =
        days.coerceIn(
            CycleDefaults.MIN_PERIOD_REMINDER_DAYS_BEFORE,
            CycleDefaults.MAX_PERIOD_REMINDER_DAYS_BEFORE,
        )

    fun validateProfileLengths(
        cycleLengthDays: Int,
        periodLengthDays: Int,
        lutealPhaseDays: Int,
    ): ValidationResult = when {
        cycleLengthDays !in CycleDefaults.MIN_CYCLE_LENGTH_DAYS..CycleDefaults.MAX_CYCLE_LENGTH_DAYS ->
            ValidationResult.Invalid(ValidationError.CYCLE_LENGTH_OUT_OF_BOUNDS)
        periodLengthDays !in CycleDefaults.MIN_PERIOD_LENGTH_DAYS..CycleDefaults.MAX_PERIOD_LENGTH_DAYS ->
            ValidationResult.Invalid(ValidationError.PERIOD_LENGTH_OUT_OF_BOUNDS)
        lutealPhaseDays !in CycleDefaults.MIN_LUTEAL_PHASE_DAYS..CycleDefaults.MAX_LUTEAL_PHASE_DAYS ->
            ValidationResult.Invalid(ValidationError.LUTEAL_LENGTH_OUT_OF_BOUNDS)
        else -> ValidationResult.Valid
    }

    fun roundToTwoDecimals(value: Double): Double {
        require(!value.isNaN() && !value.isInfinite()) { "Value must be finite: $value" }
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun celsiusToFahrenheit(celsius: Double): Double {
        require(!celsius.isNaN() && !celsius.isInfinite()) { "Celsius value must be finite: $celsius" }
        return BigDecimal.valueOf(celsius)
            .multiply(BigDecimal("9"))
            .divide(BigDecimal("5"), 10, RoundingMode.HALF_UP)
            .add(BigDecimal("32"))
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun fahrenheitToCelsius(fahrenheit: Double): Double {
        require(!fahrenheit.isNaN() && !fahrenheit.isInfinite()) { "Fahrenheit value must be finite: $fahrenheit" }
        return BigDecimal.valueOf(fahrenheit)
            .subtract(BigDecimal("32"))
            .multiply(BigDecimal("5"))
            .divide(BigDecimal("9"), 10, RoundingMode.HALF_UP)
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun parseAndValidateBbt(rawInput: String, unit: TemperatureUnit): BbtParseResult {
        val normalized = rawInput.trim().replace(',', '.')
        if (normalized.isEmpty()) {
            return BbtParseResult.Empty
        }
        if (!BBT_DECIMAL_REGEX.matches(normalized)) {
            return BbtParseResult.Invalid(BbtValidationError.MALFORMED_FORMAT)
        }
        val dotIndex = normalized.indexOf('.')
        if (dotIndex >= 0 && normalized.length - dotIndex - 1 > 2) {
            return BbtParseResult.Invalid(BbtValidationError.TOO_MANY_DECIMALS)
        }
        val parsed = normalized.toBigDecimalOrNull()
            ?: return BbtParseResult.Invalid(BbtValidationError.MALFORMED_FORMAT)
        val displayValue = parsed.setScale(2, RoundingMode.HALF_UP).toDouble()

        return when (unit) {
            TemperatureUnit.CELSIUS -> {
                if (displayValue < CycleDefaults.MIN_BBT_CELSIUS || displayValue > CycleDefaults.MAX_BBT_CELSIUS) {
                    BbtParseResult.Invalid(BbtValidationError.OUT_OF_RANGE_CELSIUS)
                } else {
                    BbtParseResult.Valid(celsius = displayValue, displayValue = displayValue)
                }
            }

            TemperatureUnit.FAHRENHEIT -> {
                if (displayValue < CycleDefaults.MIN_BBT_FAHRENHEIT || displayValue > CycleDefaults.MAX_BBT_FAHRENHEIT) {
                    BbtParseResult.Invalid(BbtValidationError.OUT_OF_RANGE_FAHRENHEIT)
                } else {
                    BbtParseResult.Valid(
                        celsius = fahrenheitToCelsius(displayValue),
                        displayValue = displayValue,
                    )
                }
            }
        }
    }

    fun isValidCanonicalBbtCelsius(celsius: Double): Boolean =
        !celsius.isNaN() &&
            !celsius.isInfinite() &&
            celsius >= CycleDefaults.MIN_CANONICAL_BBT_CELSIUS &&
            celsius <= CycleDefaults.MAX_BBT_CELSIUS
}
