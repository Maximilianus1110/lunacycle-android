package de.lunacycle.core.data.worker

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import de.lunacycle.core.domain.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "de-rDE")
class NotificationHelperTest {
    private lateinit var context: Context
    private lateinit var notificationManager: NotificationManager
    private lateinit var helper: NotificationHelper

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        notificationManager = context.getSystemService(NotificationManager::class.java)
        val shadowApp = Shadows.shadowOf(context as Application)
        shadowApp.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Shadows.shadowOf(notificationManager).setNotificationsEnabled(true)
        helper = NotificationHelper(context)
    }

    @Test
    fun createsAllThreeCategorizedChannelsIdempotentlyInGermanAndEnglish() {
        helper.createNotificationChannels(AppLanguage.GERMAN)
        helper.createNotificationChannels(AppLanguage.GERMAN)

        val channelsDe = notificationManager.notificationChannels.associateBy { it.id }
        assertEquals(3, channelsDe.size)
        assertEquals("Perioden-Erinnerungen", channelsDe[NotificationHelper.CHANNEL_ID_PERIOD]?.name.toString())
        assertEquals("Fruchtbarkeit & Eisprung", channelsDe[NotificationHelper.CHANNEL_ID_FERTILITY]?.name.toString())
        assertEquals("Tägliche Erinnerung / Pille", channelsDe[NotificationHelper.CHANNEL_ID_DAILY]?.name.toString())

        helper.createNotificationChannels(AppLanguage.ENGLISH)
        val channelsEn = notificationManager.notificationChannels.associateBy { it.id }
        assertEquals("Period Reminders", channelsEn[NotificationHelper.CHANNEL_ID_PERIOD]?.name.toString())
        assertEquals("Fertility & Ovulation", channelsEn[NotificationHelper.CHANNEL_ID_FERTILITY]?.name.toString())
        assertEquals("Daily Reminder / Pill", channelsEn[NotificationHelper.CHANNEL_ID_DAILY]?.name.toString())
    }

    @Test
    fun discreetModePostsNeutralTextWithoutExplicitTermsInGermanAndEnglish() {
        assertTrue(
            helper.showNotification(
                type = ReminderType.PERIOD_UPCOMING,
                discreet = true,
                daysBefore = 2,
                languageTag = "de",
            ),
        )
        val shadowNm = Shadows.shadowOf(notificationManager)
        val deNotif = shadowNm.allNotifications.last()
        val deText = deNotif.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        assertEquals("Kalender-Notiz: Eintrag prüfen", deText)
        assertFalse(deText.contains("Periode", ignoreCase = true))
        assertFalse(deText.contains("Eisprung", ignoreCase = true))

        assertTrue(
            helper.showNotification(
                type = ReminderType.OVULATION,
                discreet = true,
                languageTag = "en",
            ),
        )
        val enNotif = shadowNm.allNotifications.last()
        val enText = enNotif.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        assertEquals("Calendar Note: Check entry", enText)
    }

    @Test
    fun deniedPermissionOrDisabledNotificationsReturnsFalseWithoutThrowing_E15() {
        val shadowApp = Shadows.shadowOf(context as Application)
        shadowApp.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(helper.canPostNotifications())
        assertFalse(helper.showNotification(ReminderType.DAILY_LOG, discreet = false))
        assertEquals(0, Shadows.shadowOf(notificationManager).allNotifications.size)

        shadowApp.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Shadows.shadowOf(notificationManager).setNotificationsEnabled(false)
        assertFalse(helper.canPostNotifications())
        assertFalse(helper.showNotification(ReminderType.PERIOD_OVERDUE, discreet = false))
        assertEquals(0, Shadows.shadowOf(notificationManager).allNotifications.size)
    }
}
