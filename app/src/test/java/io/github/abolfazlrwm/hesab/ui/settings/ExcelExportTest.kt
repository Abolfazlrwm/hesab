package io.github.abolfazlrwm.hesab.ui.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abolfazlrwm.hesab.HesabApp
import io.github.abolfazlrwm.hesab.sms.DemoData
import io.github.abolfazlrwm.hesab.ui.SettingsViewModel
import io.github.abolfazlrwm.hesab.ui.theme.HesabTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HesabApp::class, sdk = [34])
class ExcelExportTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app get() = compose.activity.application as HesabApp
    private val file = Uri.parse("content://documents/hesab-1405-10-12.xlsx")

    @Test
    fun theFileIsWrittenWhereTheUserWantsIt() {
        // The default factory holds on to the Application of whichever test ran first, and to its ledger.
        ViewModelProvider(compose.activity, ViewModelProvider.AndroidViewModelFactory(app))[SettingsViewModel::class.java]
        runBlocking { app.container.repository.ingest(DemoData.messages().take(3)) }
        val written = ByteArrayOutputStream()
        shadowOf(app.contentResolver).registerOutputStreamSupplier(file) { written }
        compose.setContent { HesabTheme { SettingsRoute(onBack = {}, onOpenDemo = {}, onOpenPrivacy = {}) } }

        compose.onNodeWithText("خروجی اکسل").performScrollTo().performClick()
        compose.onNodeWithText("این فایل رمز ندارد", substring = true).assertExists()
        compose.onNodeWithText("انتخاب محل ذخیره").performClick()
        compose.runOnIdle {
            val request = shadowOf(compose.activity).nextStartedActivityForResult.intent
            assertEquals(Intent.ACTION_CREATE_DOCUMENT, request.action)
            assertTrue(request.getStringExtra(Intent.EXTRA_TITLE).orEmpty().endsWith(".xlsx"))
            shadowOf(compose.activity).receiveResult(request, Activity.RESULT_OK, Intent().setData(file))
        }
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("۳ تراکنش در فایل اکسل ذخیره شد.").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("PK", written.toByteArray().decodeToString(endIndex = 2))
    }
}
