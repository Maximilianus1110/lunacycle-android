package de.lunacycle.core.domain.engine

import de.lunacycle.core.domain.model.CycleDefaults
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.TemperatureUnit
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DateValidatorTest {
    private val today = LocalDate.of(2026, 5, 15)

    @Test
    fun dateRangeRejectsFutureDatesAndInvertedRanges_E07() {
        assertFalse(DateValidator.isFutureDate(today, today))
        assertTrue(DateValidator.isFutureDate(today.plusDays(1), today))

        assertEquals(ValidationResult.Valid, DateValidator.validateNotFuture(today, today))
        assertEquals(
            ValidationResult.Invalid(ValidationError.FUTURE_DATE),
            DateValidator.validateNotFuture(today.plusDays(1), today),
        )

        assertEquals(ValidationResult.Valid, DateValidator.validatePeriodRange(today, null, today))
        assertEquals(ValidationResult.Valid, DateValidator.validatePeriodRange(today, today, today))
        assertEquals(
            ValidationResult.Invalid(ValidationError.FUTURE_START_DATE),
            DateValidator.validatePeriodRange(today.plusDays(1), null, today),
        )
        assertEquals(
            ValidationResult.Invalid(ValidationError.FUTURE_END_DATE),
            DateValidator.validatePeriodRange(today.minusDays(2), today.plusDays(1), today),
        )
        assertEquals(
            ValidationResult.Invalid(ValidationError.END_BEFORE_START),
            DateValidator.validatePeriodRange(today.minusDays(1), today.minusDays(3), today),
        )
    }

    @Test
    fun noteValidationEnforces2000CharLimitAndAllowsUtf8_F28() {
        assertEquals(ValidationResult.Valid, DateValidator.validateNote(""))
        assertEquals(ValidationResult.Valid, DateValidator.validateNote("Ümläuts äöüß 🌸"))
        assertEquals(ValidationResult.Valid, DateValidator.validateNote("a".repeat(CycleDefaults.MAX_NOTE_LENGTH)))
        assertEquals(
            ValidationResult.Invalid(ValidationError.NOTE_TOO_LONG),
            DateValidator.validateNote("a".repeat(CycleDefaults.MAX_NOTE_LENGTH + 1)),
        )
    }

    @Test
    fun bbtConversionAndParsingEnforcesBoundsAndPrecision_E13_E14() {
        assertEquals(97.61, DateValidator.celsiusToFahrenheit(36.45), 0.0001)
        assertEquals(36.45, DateValidator.fahrenheitToCelsius(97.61), 0.0001)

        assertEquals(BbtParseResult.Empty, DateValidator.parseAndValidateBbt("   ", TemperatureUnit.CELSIUS))
        assertEquals(
            BbtParseResult.Valid(celsius = 34.0, displayValue = 34.0),
            DateValidator.parseAndValidateBbt("34.00", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Valid(celsius = 42.0, displayValue = 42.0),
            DateValidator.parseAndValidateBbt("42.00", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Valid(celsius = 36.45, displayValue = 36.45),
            DateValidator.parseAndValidateBbt("36,45", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Valid(celsius = 36.45, displayValue = 97.61),
            DateValidator.parseAndValidateBbt("97.61", TemperatureUnit.FAHRENHEIT),
        )
        assertEquals(
            BbtParseResult.Valid(celsius = 33.89, displayValue = 93.0),
            DateValidator.parseAndValidateBbt("93.0", TemperatureUnit.FAHRENHEIT),
        )
        assertEquals(
            BbtParseResult.Valid(celsius = 42.0, displayValue = 107.6),
            DateValidator.parseAndValidateBbt("107.6", TemperatureUnit.FAHRENHEIT),
        )

        // Malformed / too many decimals / out-of-range
        assertEquals(
            BbtParseResult.Invalid(BbtValidationError.MALFORMED_FORMAT),
            DateValidator.parseAndValidateBbt("36..5", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Invalid(BbtValidationError.MALFORMED_FORMAT),
            DateValidator.parseAndValidateBbt("-36.5", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Invalid(BbtValidationError.MALFORMED_FORMAT),
            DateValidator.parseAndValidateBbt("abc", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Invalid(BbtValidationError.TOO_MANY_DECIMALS),
            DateValidator.parseAndValidateBbt("36.456", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Invalid(BbtValidationError.OUT_OF_RANGE_CELSIUS),
            DateValidator.parseAndValidateBbt("33.99", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Invalid(BbtValidationError.OUT_OF_RANGE_CELSIUS),
            DateValidator.parseAndValidateBbt("42.01", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Invalid(BbtValidationError.OUT_OF_RANGE_CELSIUS),
            DateValidator.parseAndValidateBbt("12.0", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Invalid(BbtValidationError.OUT_OF_RANGE_CELSIUS),
            DateValidator.parseAndValidateBbt("99.9", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Invalid(BbtValidationError.OUT_OF_RANGE_FAHRENHEIT),
            DateValidator.parseAndValidateBbt("92.9", TemperatureUnit.FAHRENHEIT),
        )
        assertEquals(
            BbtParseResult.Invalid(BbtValidationError.OUT_OF_RANGE_FAHRENHEIT),
            DateValidator.parseAndValidateBbt("107.7", TemperatureUnit.FAHRENHEIT),
        )

        assertTrue(DateValidator.isValidCanonicalBbtCelsius(33.89))
        assertTrue(DateValidator.isValidCanonicalBbtCelsius(42.00))
        assertFalse(DateValidator.isValidCanonicalBbtCelsius(12.0))
        assertFalse(DateValidator.isValidCanonicalBbtCelsius(99.9))
        assertFalse(DateValidator.isValidCanonicalBbtCelsius(Double.NaN))
        assertFalse(DateValidator.isValidCanonicalBbtCelsius(Double.POSITIVE_INFINITY))
    }

    @Test
    fun profileClampingAndDailyLogValidationEnforceBounds_F04() {
        assertEquals(15, DateValidator.clampCycleLength(10))
        assertEquals(60, DateValidator.clampCycleLength(70))
        assertEquals(1, DateValidator.clampPeriodLength(0))
        assertEquals(14, DateValidator.clampPeriodLength(20))
        assertEquals(9, DateValidator.clampLutealPhase(5))
        assertEquals(18, DateValidator.clampLutealPhase(22))
        assertEquals(0, DateValidator.clampReminderDaysBefore(-1))
        assertEquals(7, DateValidator.clampReminderDaysBefore(10))

        assertEquals(ValidationResult.Valid, DateValidator.validateProfileLengths(28, 5, 14))
        assertEquals(
            ValidationResult.Invalid(ValidationError.CYCLE_LENGTH_OUT_OF_BOUNDS),
            DateValidator.validateProfileLengths(14, 5, 14),
        )
        assertEquals(
            ValidationResult.Invalid(ValidationError.PERIOD_LENGTH_OUT_OF_BOUNDS),
            DateValidator.validateProfileLengths(28, 15, 14),
        )
        assertEquals(
            ValidationResult.Invalid(ValidationError.LUTEAL_LENGTH_OUT_OF_BOUNDS),
            DateValidator.validateProfileLengths(28, 5, 8),
        )

        assertEquals(
            ValidationResult.Invalid(ValidationError.PAIN_OUT_OF_RANGE),
            DateValidator.validateDailyLog(DailyLog(date = today, painLevel = 11), today),
        )
        assertEquals(
            ValidationResult.Invalid(ValidationError.ENERGY_OUT_OF_RANGE),
            DateValidator.validateDailyLog(DailyLog(date = today, energyLevel = 6), today),
        )
        assertEquals(
            ValidationResult.Valid,
            DateValidator.validateDailyLog(DailyLog(date = today, painLevel = 3, energyLevel = 4, bbtCelsius = 36.45), today),
        )
    }
}
