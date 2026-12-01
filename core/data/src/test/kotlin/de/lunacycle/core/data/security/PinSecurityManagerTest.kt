package de.lunacycle.core.data.security

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import de.lunacycle.core.data.TestClockProvider
import de.lunacycle.core.domain.model.LockTimeout
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PinSecurityManagerTest {
    private lateinit var context: Context
    private lateinit var prefsName: String
    private lateinit var prefs: SharedPreferences
    private lateinit var clock: TestClockProvider
    private lateinit var manager: PinSecurityManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefsName = "pin_test_${UUID.randomUUID()}"
        prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        clock = TestClockProvider()
        manager = PinSecurityManager(prefs, clock)
    }

    @Test
    fun validatesPinFormatAndUsesUniqueRandomSaltPerSetPin() {
        assertFalse(manager.hasPinConfigured())
        assertFalse(manager.isLocked.value)

        assertEquals(PinSetResult.InvalidFormat, manager.setPin("123"))
        assertEquals(PinSetResult.InvalidFormat, manager.setPin("1234567"))
        assertEquals(PinSetResult.InvalidFormat, manager.setPin("12ab"))
        assertFalse(manager.hasPinConfigured())

        assertEquals(PinSetResult.Success, manager.setPin("2580"))
        assertTrue(manager.hasPinConfigured())
        assertFalse(manager.isLocked.value)

        val salt1 = prefs.getString("pin_salt", null)
        val hash1 = prefs.getString("pin_hash", null)

        assertEquals(PinSetResult.Success, manager.setPin("2580"))
        val salt2 = prefs.getString("pin_salt", null)
        val hash2 = prefs.getString("pin_hash", null)

        assertNotEquals(salt1, salt2)
        assertNotEquals(hash1, hash2)

        // New instance on same prefs starts locked when PIN configured
        val coldStartManager = PinSecurityManager(prefs, clock)
        assertTrue(coldStartManager.isLocked.value)
        assertEquals(PinUnlockResult.Success, coldStartManager.unlockWithPin("2580"))
        assertFalse(coldStartManager.isLocked.value)
    }

    @Test
    fun backgroundAndForegroundRespectLockTimeoutsAndNeverLockWithoutBackground_E18() {
        assertEquals(PinSetResult.Success, manager.setPin("1357"))

        // Foreground without prior background (e.g. configurationChange / rotation) never locks
        manager.onForegrounded(LockTimeout.IMMEDIATE)
        assertFalse(manager.isLocked.value)

        // IMMEDIATE locks immediately on background -> foreground
        manager.onBackgrounded()
        manager.onForegrounded(LockTimeout.IMMEDIATE)
        assertTrue(manager.isLocked.value)
        assertEquals(PinUnlockResult.Success, manager.unlockWithPin("1357"))

        // ONE_MINUTE: 59s stays unlocked, 60s locks
        manager.onBackgrounded()
        clock.advanceSeconds(59)
        manager.onForegrounded(LockTimeout.ONE_MINUTE)
        assertFalse(manager.isLocked.value)

        manager.onBackgrounded()
        clock.advanceSeconds(60)
        manager.onForegrounded(LockTimeout.ONE_MINUTE)
        assertTrue(manager.isLocked.value)
        assertEquals(PinUnlockResult.Success, manager.unlockWithPin("1357"))

        // FIVE_MINUTES: 299s stays unlocked, 300s locks
        manager.onBackgrounded()
        clock.advanceSeconds(299)
        manager.onForegrounded(LockTimeout.FIVE_MINUTES)
        assertFalse(manager.isLocked.value)

        manager.onBackgrounded()
        clock.advanceSeconds(300)
        manager.onForegrounded(LockTimeout.FIVE_MINUTES)
        assertTrue(manager.isLocked.value)
    }

    @Test
    fun fiveFailedAttemptsTrigger30SecondCooldownAndRecoverAfterExpiry() {
        assertEquals(PinSetResult.Success, manager.setPin("2468"))
        manager.onBackgrounded()
        manager.onForegrounded(LockTimeout.IMMEDIATE)
        assertTrue(manager.isLocked.value)

        for (expectedRemaining in 4 downTo 1) {
            val result = manager.unlockWithPin("0000")
            assertEquals(PinUnlockResult.InvalidPin(expectedRemaining), result)
        }
        assertEquals(4, manager.getFailedAttemptCount())
        assertFalse(manager.isInCooldown())

        val fifthResult = manager.unlockWithPin("0000")
        assertTrue(fifthResult is PinUnlockResult.LockedOut)
        assertEquals(30, (fifthResult as PinUnlockResult.LockedOut).remainingSeconds)
        assertTrue(manager.isInCooldown())
        assertEquals(30, manager.getCooldownRemainingSeconds())

        // Correct PIN is blocked during cooldown
        clock.advanceSeconds(15)
        val blockedResult = manager.unlockWithPin("2468")
        assertTrue(blockedResult is PinUnlockResult.LockedOut)
        assertEquals(15, (blockedResult as PinUnlockResult.LockedOut).remainingSeconds)
        assertTrue(manager.isLocked.value)

        // Advance past cooldown -> unlocks cleanly
        clock.advanceSeconds(15)
        assertFalse(manager.isInCooldown())
        assertEquals(0, manager.getFailedAttemptCount())
        assertEquals(PinUnlockResult.Success, manager.unlockWithPin("2468"))
        assertFalse(manager.isLocked.value)
    }

    @Test
    fun unlockWithBiometricAndClearPinResetStateCleanly() {
        assertEquals(PinSetResult.Success, manager.setPin("112233"))
        manager.onBackgrounded()
        manager.onForegrounded(LockTimeout.IMMEDIATE)
        manager.unlockWithPin("9999")
        assertEquals(1, manager.getFailedAttemptCount())

        manager.unlockWithBiometric()
        assertFalse(manager.isLocked.value)
        assertEquals(0, manager.getFailedAttemptCount())

        manager.onBackgrounded()
        manager.onForegrounded(LockTimeout.IMMEDIATE)
        assertTrue(manager.isLocked.value)

        manager.clearPin()
        assertFalse(manager.hasPinConfigured())
        assertFalse(manager.isLocked.value)
    }
}
