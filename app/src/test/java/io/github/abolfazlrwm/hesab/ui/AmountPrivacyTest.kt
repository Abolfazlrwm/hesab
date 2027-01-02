package io.github.abolfazlrwm.hesab.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import io.github.abolfazlrwm.hesab.DemoRoute
import io.github.abolfazlrwm.hesab.HesabApp
import io.github.abolfazlrwm.hesab.HesabRoot
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.ManualEntry
import io.github.abolfazlrwm.hesab.data.Settings
import io.github.abolfazlrwm.hesab.domain.HIDDEN_AMOUNT
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.sms.DemoData
import io.github.abolfazlrwm.hesab.ui.theme.HesabTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HesabApp::class, sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class AmountPrivacyTest {
    @get:Rule
    val compose = createComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<HesabApp>()
    private val amount = Regex("[۰-۹0-9][٬٫,][۰-۹0-9]|[۰-۹] (هزار |میلیون |میلیارد )?تومان")

    private fun waitForText(text: String) = compose.waitUntil(timeoutMillis = 10_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    /** Everything on the screen, including what only a screen reader gets. */
    private fun texts(): List<String> {
        val everything = SemanticsMatcher("is anything") { true }
        return compose.onAllNodes(everything, useUnmergedTree = true).fetchSemanticsNodes().flatMap { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        }
    }

    private fun assertHidden() {
        val shown = texts()
        assertEquals(emptyList<String>(), shown.filter { amount.containsMatchIn(it) })
        assertTrue(shown.any { HIDDEN_AMOUNT in it })
    }

    @Test
    fun oneTapHidesTheAmountsOnEveryScreen() {
        app.container.settings.setOnboarded(true)
        runBlocking {
            val repository = app.container.repository
            repository.ingest(DemoData.messages())
            repository.setBudget(Category.PURCHASE, 30_000_000)
            repository.saveManual(ManualEntry(900_000, isIncome = false, Category.FOOD, LocalDate.now(JalaliCalendar.TEHRAN), "نان"))
        }
        compose.setContent { HesabTheme { HesabRoot(app.container) {} } }
        waitForText("موجودی حساب‌ها")
        assertNotEquals(emptyList<String>(), texts().filter { amount.containsMatchIn(it) })
        compose.onNodeWithContentDescription("پنهان کردن مبلغ‌ها").performClick()
        assertHidden()

        compose.onNodeWithText("تراکنش‌ها").performClick()
        waitForText("سایر هزینه‌ها")
        assertHidden()
        compose.onAllNodesWithText("سایر هزینه‌ها").onFirst().performClick()
        waitForText("پیامک اصلی")
        assertHidden()
        compose.onNodeWithContentDescription("بازگشت").performClick()

        compose.onNodeWithText("گزارش").performClick()
        compose.onNodeWithContentDescription("ماه قبل").performClick()
        waitForText("خرید با کارت (")
        assertHidden()
        compose.onNodeWithText("خرید با کارت (", substring = true).performClick()
        waitForText("بانک صادرات ایران")
        assertHidden()
        compose.onNodeWithContentDescription("بازگشت").performClick()

        compose.onNodeWithText("خانه").performClick()
        waitForText("ویرایش")
        compose.onNodeWithText("ویرایش").performClick()
        waitForText("بدون سقف")
        assertHidden()
        compose.onNodeWithContentDescription("بازگشت").performClick()
        compose.onNodeWithContentDescription("ثبت خرج").performClick()
        waitForText("از پول خودپرداز")
        assertHidden()

        assertTrue("The choice is remembered", Settings(app).areAmountsHidden.value)
    }

    @Test
    fun theDemoOnlyHidesItsOwnAmounts() {
        compose.setContent { HesabTheme { DemoRoute(onExit = {}) } }
        waitForText("موجودی حساب‌ها")
        compose.onNodeWithContentDescription("پنهان کردن مبلغ‌ها").performClick()
        assertHidden()
        assertFalse(app.container.settings.areAmountsHidden.value)
        compose.onNodeWithContentDescription("نمایش مبلغ‌ها").performClick()
        assertNotEquals(emptyList<String>(), texts().filter { amount.containsMatchIn(it) })
    }
}
