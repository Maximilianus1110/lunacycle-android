package de.lunacycle.core.data.security

import android.content.SharedPreferences
import de.lunacycle.core.domain.model.LockTimeout
import de.lunacycle.core.domain.repository.ClockProvider
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.Arrays
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.ceil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface PinSetResult {
    data object Success : PinSetResult
    data object InvalidFormat : PinSetResult
}

sealed interface PinUnlockResult {
    data object Success : PinUnlockResult
    data class InvalidPin(val attemptsRemaining: Int) : PinUnlockResult
    data class LockedOut(
        val remainingSeconds: Int,
        val retryAtInstant: Instant,
    ) : PinUnlockResult
}

class PinSecurityManager(
    private val preferences: SharedPreferences,
    private val clockProvider: ClockProvider,
    private val secureRandom: SecureRandom = SecureRandom(),
) {
    private val _isLocked = MutableStateFlow(hasPinConfigured())
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private var lastBackgroundTimestampMillis: Long? = null

    fun hasPinConfigured(): Boolean {
        val hash = preferences.getString(KEY_PIN_HASH, null)
        val salt = preferences.getString(KEY_PIN_SALT, null)
        return !hash.isNullOrBlank() && !salt.isNullOrBlank()
    }

    fun isValidPinFormat(pin: String): Boolean =
        pin.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin.all { it in '0'..'9' }

    fun setPin(pin: String): PinSetResult {
        if (!isValidPinFormat(pin)) {
            return PinSetResult.InvalidFormat
        }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val hash = derivePinHash(pin, salt)
        try {
            val encoder = Base64.getEncoder()
            preferences.edit()
                .putString(KEY_PIN_SALT, encoder.encodeToString(salt))
                .putString(KEY_PIN_HASH, encoder.encodeToString(hash))
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_COOLDOWN_UNTIL_MS, 0L)
                .commit()
            lastBackgroundTimestampMillis = null
            _isLocked.value = false
            return PinSetResult.Success
        } finally {
            Arrays.fill(salt, 0)
            Arrays.fill(hash, 0)
        }
    }

    fun clearPin() {
        preferences.edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .remove(KEY_FAILED_ATTEMPTS)
            .remove(KEY_COOLDOWN_UNTIL_MS)
            .commit()
        lastBackgroundTimestampMillis = null
        _isLocked.value = false
    }

    fun onBackgrounded() {
        if (hasPinConfigured()) {
            lastBackgroundTimestampMillis = clockProvider.nowInstant().toEpochMilli()
        } else {
            lastBackgroundTimestampMillis = null
        }
    }

    fun onForegrounded(timeout: LockTimeout) {
        if (!hasPinConfigured()) {
            lastBackgroundTimestampMillis = null
            _isLocked.value = false
            return
        }
        val bgTimestamp = lastBackgroundTimestampMillis
        lastBackgroundTimestampMillis = null
        if (_isLocked.value) {
            return
        }
        if (bgTimestamp != null) {
            val elapsedMillis = (clockProvider.nowInstant().toEpochMilli() - bgTimestamp).coerceAtLeast(0L)
            if (elapsedMillis >= timeout.timeoutMillis) {
                _isLocked.value = true
            }
        }
    }

    fun unlockWithPin(pin: String): PinUnlockResult {
        if (!hasPinConfigured()) {
            _isLocked.value = false
            return PinUnlockResult.Success
        }

        val nowMillis = clockProvider.nowInstant().toEpochMilli()
        val cooldownUntil = preferences.getLong(KEY_COOLDOWN_UNTIL_MS, 0L)
        if (cooldownUntil > nowMillis) {
            val remainingSeconds = ceil((cooldownUntil - nowMillis) / 1000.0).toInt().coerceAtLeast(1)
            return PinUnlockResult.LockedOut(
                remainingSeconds = remainingSeconds,
                retryAtInstant = Instant.ofEpochMilli(cooldownUntil),
            )
        }

        var currentAttempts = preferences.getInt(KEY_FAILED_ATTEMPTS, 0)
        if (cooldownUntil > 0L) {
            // Cooldown has expired: reset stale counter for a fresh window
            currentAttempts = 0
            preferences.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_COOLDOWN_UNTIL_MS, 0L)
                .commit()
        }

        val storedSaltB64 = preferences.getString(KEY_PIN_SALT, null)
        val storedHashB64 = preferences.getString(KEY_PIN_HASH, null)
        if (storedSaltB64.isNullOrBlank() || storedHashB64.isNullOrBlank()) {
            _isLocked.value = false
            return PinUnlockResult.Success
        }

        val decoder = Base64.getDecoder()
        val salt = try {
            decoder.decode(storedSaltB64)
        } catch (_: IllegalArgumentException) {
            ByteArray(0)
        }
        val storedHash = try {
            decoder.decode(storedHashB64)
        } catch (_: IllegalArgumentException) {
            ByteArray(0)
        }

        val candidateHash = if (salt.isNotEmpty() && pin.isNotEmpty()) {
            derivePinHash(pin, salt)
        } else {
            ByteArray(0)
        }

        val matches = try {
            storedHash.isNotEmpty() &&
                candidateHash.isNotEmpty() &&
                MessageDigest.isEqual(candidateHash, storedHash)
        } finally {
            Arrays.fill(salt, 0)
            Arrays.fill(storedHash, 0)
            Arrays.fill(candidateHash, 0)
        }

        if (matches) {
            preferences.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_COOLDOWN_UNTIL_MS, 0L)
                .commit()
            lastBackgroundTimestampMillis = null
            _isLocked.value = false
            return PinUnlockResult.Success
        }

        val updatedAttempts = currentAttempts + 1
        return if (updatedAttempts >= MAX_FAILED_ATTEMPTS) {
            val lockUntil = nowMillis + COOLDOWN_DURATION_MILLIS
            preferences.edit()
                .putInt(KEY_FAILED_ATTEMPTS, updatedAttempts)
                .putLong(KEY_COOLDOWN_UNTIL_MS, lockUntil)
                .commit()
            PinUnlockResult.LockedOut(
                remainingSeconds = (COOLDOWN_DURATION_MILLIS / 1000L).toInt(),
                retryAtInstant = Instant.ofEpochMilli(lockUntil),
            )
        } else {
            preferences.edit()
                .putInt(KEY_FAILED_ATTEMPTS, updatedAttempts)
                .commit()
            PinUnlockResult.InvalidPin(attemptsRemaining = MAX_FAILED_ATTEMPTS - updatedAttempts)
        }
    }

    fun unlockWithBiometric() {
        preferences.edit()
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_COOLDOWN_UNTIL_MS, 0L)
            .commit()
        lastBackgroundTimestampMillis = null
        _isLocked.value = false
    }

    fun getFailedAttemptCount(): Int {
        val cooldownUntil = preferences.getLong(KEY_COOLDOWN_UNTIL_MS, 0L)
        val nowMillis = clockProvider.nowInstant().toEpochMilli()
        if (cooldownUntil > 0L && cooldownUntil <= nowMillis) {
            return 0
        }
        return preferences.getInt(KEY_FAILED_ATTEMPTS, 0)
    }

    fun getCooldownRemainingSeconds(): Int {
        val nowMillis = clockProvider.nowInstant().toEpochMilli()
        val cooldownUntil = preferences.getLong(KEY_COOLDOWN_UNTIL_MS, 0L)
        if (cooldownUntil <= nowMillis) return 0
        return ceil((cooldownUntil - nowMillis) / 1000.0).toInt().coerceAtLeast(1)
    }

    fun isInCooldown(): Boolean = getCooldownRemainingSeconds() > 0

    private fun derivePinHash(pin: String, salt: ByteArray): ByteArray {
        val chars = pin.toCharArray()
        val spec = PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            Arrays.fill(chars, '\u0000')
        }
    }

    companion object {
        const val DEFAULT_PREFS_NAME = "lunacycle_pin_prefs"
        const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
        const val PBKDF2_ITERATIONS = 100_000
        const val KEY_LENGTH_BITS = 256
        const val SALT_BYTES = 16
        const val MIN_PIN_LENGTH = 4
        const val MAX_PIN_LENGTH = 6
        const val MAX_FAILED_ATTEMPTS = 5
        const val COOLDOWN_DURATION_MILLIS = 30_000L

        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_COOLDOWN_UNTIL_MS = "cooldown_until_ms"
    }
}
