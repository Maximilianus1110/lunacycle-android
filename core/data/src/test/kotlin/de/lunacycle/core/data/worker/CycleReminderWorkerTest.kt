package de.lunacycle.core.data.worker

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Data
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "de-rDE")
class CycleReminderWorkerTest {
    private lateinit var context: Context
    private lateinit var notificationManager: NotificationManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        notificationManager = context.getSystemService(NotificationManager::class.java)
        Shadows.shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Shadows.shadowOf(notificationManager).setNotificationsEnabled(true)
    }

    @Test
    fun postsExpectedNotificationsForAllReminderTypesViaDefaultTestWorkerBuilder() = runTest {
        for (type in ReminderType.entries) {
            val worker = TestListenableWorkerBuilder<CycleReminderWorker>(context)
                .setInputData(
                    CycleReminderWorker.buildInputData(
                        type = type,
                        discreet = false,
                        daysBefore = 2,
                        customLabel = if (type == ReminderType.DAILY_LOG) "Pille 20:00" else "",
                        languageTag = "de",
                    ),
                )
                .build()

            val result = worker.doWork()
            assertEquals(ListenableWorker.Result.success(), result)
        }

        val posted = Shadows.shadowOf(notificationManager).allNotifications
        assertEquals(ReminderType.entries.size, posted.size)
        val dailyBody = posted.last().extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        assertEquals("Pille 20:00", dailyBody)
    }

    @Test
    fun missingOrInvalidTypeReturnsFailureAndDeniedPermissionReturnsSuccessSafely() = runTest {
        val missingTypeWorker = TestListenableWorkerBuilder<CycleReminderWorker>(context)
            .setInputData(Data.EMPTY)
            .build()
        assertEquals(ListenableWorker.Result.failure(), missingTypeWorker.doWork())

        val invalidTypeWorker = TestListenableWorkerBuilder<CycleReminderWorker>(context)
            .setInputData(Data.Builder().putString(CycleReminderWorker.KEY_REMINDER_TYPE, "UNKNOWN").build())
            .build()
        assertEquals(ListenableWorker.Result.failure(), invalidTypeWorker.doWork())

        Shadows.shadowOf(context as Application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val deniedWorker = TestListenableWorkerBuilder<CycleReminderWorker>(context)
            .setInputData(
                CycleReminderWorker.buildInputData(
                    type = ReminderType.PERIOD_UPCOMING,
                    discreet = true,
                    daysBefore = 1,
                ),
            )
            .build()
        assertEquals(ListenableWorker.Result.success(), deniedWorker.doWork())
        assertEquals(0, Shadows.shadowOf(notificationManager).allNotifications.size)
    }
}
