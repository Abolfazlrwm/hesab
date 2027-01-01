package io.github.abolfazlrwm.hesab.ui

import android.Manifest
import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.Settings
import android.provider.Telephony
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import io.github.abolfazlrwm.hesab.HesabApp
import io.github.abolfazlrwm.hesab.HesabRoot
import io.github.abolfazlrwm.hesab.sms.DemoData
import io.github.abolfazlrwm.hesab.ui.onboarding.OnboardingRoute
import io.github.abolfazlrwm.hesab.ui.settings.SettingsRoute
import io.github.abolfazlrwm.hesab.ui.theme.HesabTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HesabApp::class, sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class SmsAccessTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app get() = compose.activity.application as HesabApp

    // The default factory holds on to the Application of whichever test ran first, and to its ledger.
    @Before
    fun createViewModelForThisTest() {
        val factory = ViewModelProvider.AndroidViewModelFactory(app)
        ViewModelProvider(compose.activity, factory)[SettingsViewModel::class.java]
    }

    private fun waitForText(text: String, substring: Boolean = false) = compose.waitUntil(timeoutMillis = 10_000) {
        compose.onAllNodesWithText(text, substring).fetchSemanticsNodes().isNotEmpty()
    }

    // Robolectric only runs what the import posts to the UI thread while Compose waits for idle.
    private fun waitOnUiThread(condition: () -> Boolean) = compose.waitUntil(timeoutMillis = 10_000) {
        compose.runOnIdle(condition)
    }

    @Suppress("DEPRECATION")
    private fun refusePermission() = compose.runOnIdle {
        val request = shadowOf(compose.activity).lastRequestedPermission
        val refused = IntArray(request.requestedPermissions.size) { PackageManager.PERMISSION_DENIED }
        compose.activity.onRequestPermissionsResult(request.requestCode, request.requestedPermissions, refused)
    }

    private fun assertAppInfoOpened() {
        val intent = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals("package:${app.packageName}", intent.dataString)
    }

    private fun returnWithPermissions(vararg permissions: String) {
        shadowOf(app).grantPermissions(*permissions)
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
    }

    @Test
    fun onboardingContinuesOnceBlockedAccessIsAllowedInAppInfo() {
        Robolectric.buildContentProvider(OneBankMessage::class.java).create("sms")
        var finished = false
        compose.setContent { HesabTheme { OnboardingRoute(onDone = { finished = true }, onOpenDemo = {}) } }

        compose.onNodeWithText("ثبت خودکار از پیامک بانک").performClick()
        compose.onNodeWithText("درخواست دسترسی به پیامک‌ها").performClick()
        refusePermission()
        compose.onNodeWithText("باز کردن اطلاعات برنامه").performClick()
        assertAppInfoOpened()
        assertFalse(finished)

        returnWithPermissions(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)
        waitOnUiThread { finished }
        assertEquals(1, runBlocking { app.container.repository.count() })
    }

    @Test
    fun aFailedImportIsReportedAndCanBeRetried() {
        shadowOf(app).grantPermissions(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)
        var finished = false
        compose.setContent { HesabTheme { OnboardingRoute(onDone = { finished = true }, onOpenDemo = {}) } }

        // Nothing answers for the inbox until the provider below is registered.
        compose.onNodeWithText("ثبت خودکار از پیامک بانک").performClick()
        compose.onNodeWithText("درخواست دسترسی به پیامک‌ها").performClick()
        waitForText("خواندن پیامک‌ها انجام نشد")
        assertFalse(finished)

        Robolectric.buildContentProvider(OneBankMessage::class.java).create("sms")
        compose.onNodeWithText("تلاش دوباره").performClick()
        waitOnUiThread { finished }
        assertEquals(1, runBlocking { app.container.repository.count() })
    }

    @Test
    fun aLedgerKeptByHandNeverWarnsAboutMissingMessages() {
        compose.setContent { HesabTheme { HesabRoot(app.container, onOpenDemo = {}) } }
        compose.onNodeWithText("بدون پیامک").performClick()
        waitForText("ثبت اولین خرج")
        compose.onNodeWithText("روشن کردن ثبت خودکار").assertExists()
        compose.onNodeWithText("ثبت اولین خرج").performClick()
        waitForText("مبلغ")
        compose.onNodeWithText("مبلغ").performTextInput("30000")
        compose.onNodeWithText("ثبت").performClick()

        waitForText("نقدی · ", substring = true)
        compose.onNodeWithText("ثبت خودکار خاموش است").assertDoesNotExist()
    }

    @Test
    fun settingsExplainsBlockedAccess() {
        compose.setContent { HesabTheme { SettingsRoute(onBack = {}, onOpenDemo = {}, onOpenPrivacy = {}) } }
        compose.onNodeWithText("ثبت تراکنش‌ها از روی پیامک").performClick()
        refusePermission()
        waitForText("دسترسی به پیامک بسته است")
        compose.onNodeWithText("باز کردن اطلاعات برنامه").performClick()
        assertAppInfoOpened()
    }

    @Test
    fun homeWarnsUntilNewMessagesAreReceivedAgain() {
        app.container.settings.setOnboarded(true)
        runBlocking { app.container.repository.ingest(DemoData.messages()) }
        compose.setContent { HesabTheme { HesabRoot(app.container, onOpenDemo = {}) } }
        waitForText("ثبت خودکار خاموش است")

        returnWithPermissions(Manifest.permission.RECEIVE_SMS)
        compose.onNodeWithText("ثبت خودکار خاموش است").assertDoesNotExist()
    }

    class OneBankMessage : ContentProvider() {
        override fun onCreate() = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor {
            val sms = DemoData.messages().first()
            return MatrixCursor(arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE)).apply {
                addRow(arrayOf(sms.sender, sms.body, sms.timestamp))
            }
        }

        override fun getType(uri: Uri): String? = null

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0

        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
    }
}
