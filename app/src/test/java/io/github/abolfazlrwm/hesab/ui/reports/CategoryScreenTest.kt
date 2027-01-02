package io.github.abolfazlrwm.hesab.ui.reports

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.abolfazlrwm.hesab.LedgerNavigation
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.HesabDatabase
import io.github.abolfazlrwm.hesab.data.ManualEntry
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.JalaliDate
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.compare
import io.github.abolfazlrwm.hesab.sms.DemoData
import io.github.abolfazlrwm.hesab.sms.RawSms
import io.github.abolfazlrwm.hesab.ui.CategoryState
import io.github.abolfazlrwm.hesab.ui.theme.HesabTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class CategoryScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val database = HesabDatabase.inMemory(ApplicationProvider.getApplicationContext())
    private val repository = TransactionRepository(database, "test")
    private val now = ZonedDateTime.parse("2026-12-08T09:00:00+03:30").toInstant().toEpochMilli()
    private val azar = JalaliMonth(1405, 9)

    @After
    fun closeDatabase() = database.close()

    private fun waitForText(text: String) = compose.waitUntil(timeoutMillis = 10_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun stateOf(category: Category) = runBlocking {
        val today = JalaliCalendar.fromEpochMillis(now)
        val totals = repository.observeTotals(azar, today, category).first()
        val rows = repository.observeMonth(azar).first().filter { it.categoryEnum == category }
        CategoryState(category, azar, rows, totals, compare(totals, azar, today), loaded = true)
    }

    @Test
    fun aCategoryShowsItsTrendAndItsEntries() {
        runBlocking { repository.ingest(DemoData.messages(now)) }
        val state = stateOf(Category.PURCHASE)
        compose.setContent { HesabTheme(darkTheme = true) { CategoryScreen(state, {}, {}, {}) } }
        compose.onNodeWithText("۲٬۳۰۵٬۰۰۰ تومان").assertIsDisplayed()
        compose.onNodeWithText("۱۷۵ هزار تومان بیشتر از همین موقع در آبان").assertIsDisplayed()
        compose.onNodeWithText("تا آخر آذر حدود ۳٫۲ میلیون تومان").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/28-category.png")
    }

    @Test
    fun notesTellItsEntriesApart() {
        val note = "نان و پنیر\nبرای صبحانه"
        val bread = ManualEntry(900_000, isIncome = false, Category.FOOD, JalaliDate(1405, 9, 10).toLocalDate(), note)
        runBlocking { repository.saveManual(bread) }
        val state = stateOf(Category.FOOD)
        compose.setContent { HesabTheme { CategoryScreen(state, {}, {}, {}) } }
        compose.onNodeWithText("نان و پنیر برای صبحانه · نقدی · ۱۰ آذر").assertIsDisplayed()
    }

    @Test
    fun anotherMonthIsPickedFromTheChart() {
        runBlocking { repository.ingest(DemoData.messages(now)) }
        compose.setContent { HesabTheme { CategoryRoute(repository, Category.PURCHASE, azar, {}, {}) } }
        waitForText("خرج آذر ۱۴۰۵")
        compose.onNodeWithContentDescription("آبان ۱۴۰۵", substring = true).performClick()
        waitForText("خرج آبان ۱۴۰۵")
        compose.onNodeWithText("۱۱ آبان", substring = true).assertIsDisplayed()
    }

    @Test
    fun itOpensFromTheReportAndLeadsToTheEntry() {
        val purchase = RawSms("98700719", "کارت:7731\nخرید شتابي:3,400,000\nمانده:40,718,902", System.currentTimeMillis())
        runBlocking { repository.ingest(listOf(purchase)) }
        compose.setContent { HesabTheme { LedgerNavigation(repository) } }
        compose.onNodeWithText("گزارش").performClick()
        waitForText("خرید با کارت (۱)")
        compose.onNodeWithText("خرید با کارت (۱)").performClick()
        waitForText("بانک صادرات ایران")
        compose.onNodeWithText("بانک صادرات ایران", substring = true).performClick()
        waitForText("پیامک اصلی")
    }

    @Test
    fun cashThatIsRecordedElsewhereIsExplained() {
        runBlocking { repository.ingest(DemoData.messages(now)) }
        val state = stateOf(Category.CASH)
        val halfRecorded = state.totals.map { it.copy(byDay = it.byDay.mapValues { (_, amount) -> amount / 2 }) }
        compose.setContent { HesabTheme { CategoryScreen(state.copy(totals = halfRecorded), {}, {}, {}) } }
        compose.onNodeWithText("۱۰۰٬۰۰۰ تومان").assertIsDisplayed()
        compose.onNodeWithText("در دستهٔ خودشان حساب شده‌اند", substring = true).assertIsDisplayed()
    }
}
