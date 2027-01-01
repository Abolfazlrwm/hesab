package io.github.abolfazlrwm.hesab.ui.onboarding

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abolfazlrwm.hesab.HesabApp
import io.github.abolfazlrwm.hesab.HesabRoot
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.HesabDatabase
import io.github.abolfazlrwm.hesab.data.ManualEntry
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.ui.SettingsViewModel
import io.github.abolfazlrwm.hesab.ui.theme.HesabTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

// Narrow, because Robolectric never settles with a text field in a wider dialog (robolectric#8460).
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HesabApp::class, sdk = [34], qualifiers = "w320dp-h640dp-xhdpi")
class RestoreOnFirstScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app get() = compose.activity.application as HesabApp
    private val file = Uri.parse("content://documents/hesab-1405-10-11.hesab")

    private fun backupOfOneEntry(password: String): ByteArray = runBlocking {
        val database = HesabDatabase.inMemory(app)
        val otherPhone = TransactionRepository(database, "test")
        otherPhone.saveManual(ManualEntry(1_800_000, isIncome = false, Category.FOOD, LocalDate.now(JalaliCalendar.TEHRAN)))
        otherPhone.exportBackup(password.toCharArray()).also { database.close() }
    }

    private fun waitForText(text: String) = compose.waitUntil(timeoutMillis = 20_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun restoreWith(password: String) {
        compose.onNodeWithText("پشتیبان دارم").performClick()
        compose.runOnIdle {
            val picker = shadowOf(compose.activity).nextStartedActivityForResult.intent
            shadowOf(compose.activity).receiveResult(picker, Activity.RESULT_OK, Intent().setData(file))
        }
        compose.onNodeWithText("رمز (حداقل ۸ نویسه)").performTextInput(password)
        compose.onNodeWithText("ادامه").performClick()
    }

    @Test
    fun theLedgerOpensOnceThePasswordIsRight() {
        // The default factory holds on to the Application of whichever test ran first, and to its ledger.
        ViewModelProvider(compose.activity, ViewModelProvider.AndroidViewModelFactory(app))[SettingsViewModel::class.java]
        val backup = backupOfOneEntry("the right password")
        shadowOf(app.contentResolver).registerInputStreamSupplier(file) { backup.inputStream() }
        compose.setContent { HesabTheme { HesabRoot(app.container, onOpenDemo = {}) } }

        restoreWith("another password")
        waitForText("رمز اشتباه است یا فایل آسیب دیده")
        assertFalse(app.container.settings.isOnboarded.value)

        restoreWith("the right password")
        waitForText("نقدی · ")
        assertTrue(app.container.settings.isOnboarded.value)
    }
}
