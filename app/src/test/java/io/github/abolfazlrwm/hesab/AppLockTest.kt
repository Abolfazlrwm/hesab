package io.github.abolfazlrwm.hesab

import android.app.Activity
import android.app.KeyguardManager
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abolfazlrwm.hesab.data.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** Android 9 opens the phone's own lock screen, which a test can answer. The newer prompt has to be tried on a phone. */
@RunWith(AndroidJUnit4::class)
@Config(application = HesabApp::class, sdk = [28])
class AppLockTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<HesabApp>()

    @Before
    fun setUp() {
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
        app.container.settings.setOnboarded(true)
    }

    private fun ActivityScenario<MainActivity>.answerLockScreen(result: Int) {
        compose.waitForIdle()
        onActivity { activity ->
            val request = shadowOf(activity).nextStartedActivityForResult.intent
            assertEquals("android.app.action.CONFIRM_DEVICE_CREDENTIAL", request.action)
            shadowOf(activity).receiveResult(request, result, null)
        }
    }

    @Test
    fun theLedgerClosesOnStartAndAfterAMinuteAway() {
        val settings = Settings(app)
        var now = 0L
        var secure = true
        fun start() = AppLock(settings, isPhoneSecure = { secure }, clock = { now }).apply { onReturn() }
        fun AppLock.leaveFor(millis: Long) {
            onLeave()
            now += millis
            onReturn()
        }

        assertFalse(start().isLocked.value)
        settings.setLockEnabled(true)
        val lock = start()
        assertTrue(lock.isLocked.value)
        lock.unlock()
        lock.leaveFor(59_000)
        assertFalse(lock.isLocked.value)
        lock.leaveFor(60_000)
        assertTrue(lock.isLocked.value)

        secure = false
        lock.leaveFor(1_000)
        assertFalse(lock.isLocked.value)
    }

    // One test, because the default ViewModel factory keeps the Application of the first activity it sees.
    @Test
    fun theLedgerStaysHiddenUntilThePhoneConfirmsItsOwner() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onNodeWithContentDescription("تنظیمات").performClick()
            compose.onNodeWithText("قفل برنامه").performScrollTo().performClick()
            scenario.answerLockScreen(Activity.RESULT_CANCELED)
            assertFalse(app.container.settings.isLockEnabled.value)
            compose.onNodeWithText("قفل برنامه").performClick()
            scenario.answerLockScreen(Activity.RESULT_OK)
            assertTrue(app.container.settings.isLockEnabled.value)
            scenario.onActivity { assertTrue(it.window.attributes.flags and FLAG_SECURE != 0) }

            scenario.moveToState(Lifecycle.State.CREATED)
            ShadowSystemClock.advanceBy(Duration.ofMinutes(1))
            scenario.moveToState(Lifecycle.State.RESUMED)
            compose.onNodeWithText("«حساب» قفل است").assertIsDisplayed()
            scenario.answerLockScreen(Activity.RESULT_CANCELED)
            compose.onNodeWithText("قفل برنامه").assertDoesNotExist()

            compose.onNodeWithText("باز کردن").performClick()
            scenario.answerLockScreen(Activity.RESULT_OK)
            compose.onNodeWithText("قفل برنامه").assertExists()
        }
    }
}
