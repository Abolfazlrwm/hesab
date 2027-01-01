package io.github.abolfazlrwm.hesab.ui.cash

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.abolfazlrwm.hesab.LedgerNavigation
import io.github.abolfazlrwm.hesab.data.CashEntry
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.HesabDatabase
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.ui.theme.HesabTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class CashScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val database = HesabDatabase.inMemory(ApplicationProvider.getApplicationContext())

    // 10 Dey 1405, a Thursday.
    private val today = LocalDate.of(2026, 12, 31)
    private val saved = mutableListOf<CashEntry>()

    @After
    fun closeDatabase() = database.close()

    private fun open(darkTheme: Boolean) = compose.setContent {
        HesabTheme(darkTheme) { CashScreen(old = null, onBack = {}, onSave = { saved += it }, today = today) }
    }

    private fun waitForText(text: String) = compose.waitUntil(timeoutMillis = 10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun anAmountIsTypedAsItIsSpoken() {
        open(darkTheme = true)
        compose.onNodeWithText("ثبت").assertIsNotEnabled()
        compose.onNodeWithText("مبلغ").performTextInput("۱۸۰")
        compose.onNodeWithText("هزار").performClick()
        compose.onNodeWithText("صد و هشتاد هزار تومان").assertIsDisplayed()
        compose.onNodeWithText("خوراک و رستوران").performClick()
        compose.onNodeWithText("یادداشت").performScrollTo().performTextInput("نان و میوه")
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/23-cash.png")
        compose.onNodeWithText("ثبت").performClick()
        compose.onNodeWithText("ثبت").assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(listOf(CashEntry(1_800_000, isIncome = false, Category.FOOD, today, "نان و میوه")), saved)
        }
    }

    @Test
    fun receivedCashHasItsOwnCategories() {
        open(darkTheme = false)
        compose.onNodeWithText("خوراک و رستوران").performClick()
        compose.onNodeWithText("دریافت").performClick()
        compose.onNodeWithText("خوراک و رستوران").assertDoesNotExist()
        compose.onNodeWithText("مبلغ").performTextInput("50000")
        compose.onNodeWithText("دیروز").performClick()
        compose.onNodeWithText("ثبت").performClick()
        compose.runOnIdle {
            assertEquals(listOf(CashEntry(500_000, isIncome = true, Category.OTHER_IN, today.minusDays(1))), saved)
        }
    }

    @Test
    @OptIn(ExperimentalRoborazziApi::class)
    fun anotherDayIsPickedFromThePersianCalendar() {
        open(darkTheme = true)
        compose.onNodeWithText("مبلغ").performTextInput("30000")
        compose.onNodeWithText("روز دیگر").performClick()
        compose.onNodeWithContentDescription("۱۱ دی ۱۴۰۵").assertIsNotEnabled()
        compose.onNodeWithContentDescription("ماه بعد").assertIsNotEnabled()
        captureScreenRoboImage("build/outputs/roborazzi/24-day-picker.png")
        compose.onNodeWithContentDescription("ماه قبل").performClick()
        compose.onNodeWithContentDescription("۳۰ آذر ۱۴۰۵").performClick()
        compose.onNodeWithText("۳۰ آذر ۱۴۰۵").assertIsDisplayed()
        compose.onNodeWithText("ثبت").performClick()
        compose.runOnIdle { assertEquals(LocalDate.of(2026, 12, 21), saved.single().day) }
    }

    @Test
    fun anEntryIsAddedChangedAndDeletedInTheLedger() {
        compose.setContent { HesabTheme { LedgerNavigation(TransactionRepository(database, "test")) } }
        waitForText("هنوز تراکنشی نیست")
        compose.onNodeWithContentDescription("خرج نقدی").performClick()
        compose.onNodeWithText("مبلغ").performTextInput("180000")
        compose.onNodeWithText("ثبت").performClick()

        waitForText("آخرین تراکنش‌ها")
        waitForText("سایر هزینه‌ها")
        compose.onNodeWithText("سایر هزینه‌ها").performClick()
        waitForText("نقدی")
        compose.onNodeWithContentDescription("ویرایش").performClick()
        waitForText("ذخیره")
        compose.onNodeWithText("حمل‌ونقل").performClick()
        compose.onNodeWithText("ذخیره").performClick()

        waitForText("جزئیات تراکنش")
        waitForText("حمل‌ونقل")
        compose.onNodeWithContentDescription("حذف").performClick()
        compose.onNodeWithText("حذف").performClick()
        waitForText("هنوز تراکنشی نیست")
    }
}
