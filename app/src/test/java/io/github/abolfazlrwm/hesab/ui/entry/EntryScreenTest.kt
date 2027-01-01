package io.github.abolfazlrwm.hesab.ui.entry

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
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
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.HesabDatabase
import io.github.abolfazlrwm.hesab.data.ManualEntry
import io.github.abolfazlrwm.hesab.data.PaymentMethod
import io.github.abolfazlrwm.hesab.data.TransactionDetail
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.Withdrawal
import io.github.abolfazlrwm.hesab.sms.RawSms
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import io.github.abolfazlrwm.hesab.ui.EntrySuggestions
import io.github.abolfazlrwm.hesab.ui.theme.HesabTheme
import io.github.abolfazlrwm.hesab.ui.transactions.TransactionDetailScreen
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class EntryScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val database = HesabDatabase.inMemory(ApplicationProvider.getApplicationContext())

    // 10 Dey 1405, a Thursday.
    private val today = LocalDate.of(2026, 12, 31)
    private val saved = mutableListOf<ManualEntry>()
    private var keyboardIsOpen = true
    private val keyboard = object : SoftwareKeyboardController {
        override fun show() {
            keyboardIsOpen = true
        }

        override fun hide() {
            keyboardIsOpen = false
        }
    }
    private val withdrawal = requireNotNull(
        SmsIngestor.toEntity(
            RawSms(
                sender = "+9820004861",
                body = "بانک خاورمیانه\nبرداشت وجه از خودپرداز\n-5,000,000\nمانده 215,700,410",
                timestamp = today.minusDays(2).atTime(12, 0).atZone(JalaliCalendar.TEHRAN).toInstant().toEpochMilli(),
            ),
        ),
    )
    private val suggestions = EntrySuggestions(
        usual = listOf(
            ManualEntry(300_000, isIncome = false, Category.TRANSPORT, today.minusDays(1), "تاکسی"),
            ManualEntry(1_200_000, isIncome = false, Category.FOOD, today.minusDays(3), paymentMethod = PaymentMethod.CARD),
        ).map { it.toRow() },
        withdrawals = listOf(Withdrawal(withdrawal, left = 3_200_000)),
        method = PaymentMethod.CASH,
    )

    @After
    fun closeDatabase() = database.close()

    private fun open(darkTheme: Boolean) = compose.setContent {
        HesabTheme(darkTheme) {
            CompositionLocalProvider(LocalSoftwareKeyboardController provides keyboard) {
                EntryScreen(
                    old = null,
                    suggestions = suggestions,
                    from = null,
                    receivesSms = true,
                    onBack = {},
                    onSave = { saved += it },
                    today = today,
                )
            }
        }
    }

    private fun waitForText(text: String, substring: Boolean = false) = compose.waitUntil(timeoutMillis = 10_000) {
        compose.onAllNodesWithText(text, substring).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun anAmountIsTypedAsItIsSpoken() {
        open(darkTheme = true)
        compose.onNodeWithText("ثبت").assertIsNotEnabled()
        compose.onNodeWithText("مبلغ").assertIsFocused().performTextInput("۱۸۰")
        compose.onNodeWithText("هزار").performClick()
        compose.runOnIdle { assertFalse(keyboardIsOpen) }
        compose.onNodeWithText("صد و هشتاد هزار تومان").assertIsDisplayed()
        compose.onNodeWithText("خوراک و رستوران").performClick()
        compose.onNodeWithText("یادداشت").performScrollTo().performTextInput("نان و میوه")
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/23-cash.png")
        compose.onNodeWithText("ثبت").performClick()
        compose.onNodeWithText("ثبت").assertIsNotEnabled()
        compose.runOnIdle {
            val bread = ManualEntry(1_800_000, isIncome = false, Category.FOOD, today, "نان و میوه", withdrawal)
            assertEquals(listOf(bread), saved)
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
            assertEquals(listOf(ManualEntry(500_000, isIncome = true, Category.OTHER_IN, today.minusDays(1))), saved)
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
    fun anEarlierEntryIsRepeatedToday() {
        open(darkTheme = false)
        compose.onNodeWithText("خوراک و رستوران · ۱۲۰٬۰۰۰ تومان").performScrollTo().performClick()
        compose.onNodeWithText("کارت").assertIsSelected()
        compose.onNodeWithText("تاکسی · ۳۰٬۰۰۰ تومان").performScrollTo().performClick()
        compose.onNodeWithText("سی هزار تومان").assertIsDisplayed()
        compose.onNodeWithText("ثبت").performClick()
        compose.runOnIdle {
            assertEquals(ManualEntry(300_000, isIncome = false, Category.TRANSPORT, today, "تاکسی", withdrawal), saved.single())
        }
    }

    @Test
    fun cashFromSomewhereElseLeavesTheWithdrawalAlone() {
        open(darkTheme = false)
        compose.onNodeWithText("مبلغ").performTextInput("50000")
        compose.onNodeWithText("۳۲۰٬۰۰۰ تومان از برداشت ۸ دی مانده", substring = true).performScrollTo()
        compose.onNodeWithText("از پول خودپرداز").assertIsOn().performClick()
        compose.onNodeWithText("ثبت").performClick()
        compose.runOnIdle { assertNull(saved.single().withdrawal) }
    }

    @Test
    fun aCardPaymentIsNeverTakenFromAWithdrawal() {
        open(darkTheme = false)
        compose.onNodeWithText("مبلغ").performTextInput("50000")
        compose.onNodeWithText("از پول خودپرداز").assertExists()
        compose.onNodeWithText("کارت").performScrollTo().performClick()
        compose.onNodeWithText("از پول خودپرداز").assertDoesNotExist()
        compose.onNodeWithText("هرچه پیامک بانک دارد خودکار ثبت می‌شود", substring = true).assertExists()
        compose.onNodeWithText("ثبت").performClick()
        compose.runOnIdle {
            val payment = ManualEntry(500_000, isIncome = false, Category.OTHER_OUT, today, paymentMethod = PaymentMethod.CARD)
            assertEquals(payment, saved.single())
        }
    }

    @Test
    fun aWithdrawalShowsWhatItWasSpentOn() {
        val repository = TransactionRepository(database, "test")
        runBlocking { repository.ingest(listOf(RawSms(withdrawal.sender, withdrawal.body, System.currentTimeMillis()))) }
        compose.setContent { HesabTheme(darkTheme = true) { LedgerNavigation(repository) } }
        waitForText("برداشت نقدی")
        compose.onNodeWithText("برداشت نقدی").performClick()
        waitForText("ثبت خرج از این پول")
        compose.onNodeWithText("ثبت خرج از این پول").performClick()
        waitForText("از پول خودپرداز")
        compose.onNodeWithText("مبلغ").performTextInput("180000")
        compose.onNodeWithText("خوراک و رستوران").performClick()
        compose.onNodeWithText("ثبت").performClick()

        waitForText("خرج ۱۸۰٬۰۰۰ تومان از این پول ثبت شده", substring = true)
        compose.onNodeWithText("خوراک و رستوران").performClick()
        waitForText("از پول")
    }

    @Test
    fun theRestOfAWithdrawalStillCounts() {
        val bread = ManualEntry(1_800_000, isIncome = false, Category.FOOD, today, withdrawal = withdrawal).toRow()
        val detail = TransactionDetail(withdrawal, paidWithIt = listOf(bread))
        compose.setContent {
            HesabTheme(darkTheme = true) {
                TransactionDetailScreen(detail, {}, { _, _, _ -> }, {}, {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("۳۲۰٬۰۰۰ تومان بقیه هنوز «برداشت نقدی» حساب می‌شود", substring = true).assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/25-withdrawal.png")
    }

    @Test
    fun anEntryIsAddedChangedAndDeletedInTheLedger() {
        compose.setContent { HesabTheme { LedgerNavigation(TransactionRepository(database, "test")) } }
        waitForText("ثبت اولین خرج")
        compose.onNodeWithText("ثبت اولین خرج").performClick()
        waitForText("مبلغ")
        compose.onNodeWithText("مبلغ").performTextInput("180000")
        compose.onNodeWithText("ثبت").performClick()

        waitForText("کارت · ", substring = true)
        compose.onNodeWithText("سایر هزینه‌ها").performClick()
        waitForText("نوع")
        compose.onNodeWithContentDescription("ویرایش").performClick()
        waitForText("ذخیره")
        compose.onNodeWithText("حمل‌ونقل").performClick()
        compose.onNodeWithText("ذخیره").performClick()

        waitForText("نوع")
        compose.onNodeWithText("حمل‌ونقل").assertIsDisplayed()
        compose.onNodeWithContentDescription("حذف").performClick()
        compose.onNodeWithText("حذف").performClick()
        waitForText("هنوز تراکنشی نیست")
    }
}
