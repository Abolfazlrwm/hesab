package io.github.abolfazlrwm.hesab.ui

import android.app.Application
import android.app.KeyguardManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.abolfazlrwm.hesab.DemoFrame
import io.github.abolfazlrwm.hesab.DemoRoute
import io.github.abolfazlrwm.hesab.HesabApp
import io.github.abolfazlrwm.hesab.HesabRoot
import io.github.abolfazlrwm.hesab.LedgerNavigation
import io.github.abolfazlrwm.hesab.data.Budget
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.Counterparty
import io.github.abolfazlrwm.hesab.data.HesabDatabase
import io.github.abolfazlrwm.hesab.data.TransactionDetail
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.MonthSummary
import io.github.abolfazlrwm.hesab.domain.formatToman
import io.github.abolfazlrwm.hesab.domain.budgetProgress
import io.github.abolfazlrwm.hesab.domain.latestBalances
import io.github.abolfazlrwm.hesab.domain.summarize
import io.github.abolfazlrwm.hesab.sms.DemoData
import io.github.abolfazlrwm.hesab.sms.RawSms
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import io.github.abolfazlrwm.hesab.ui.budgets.BudgetsScreen
import io.github.abolfazlrwm.hesab.ui.home.HomeScreen
import io.github.abolfazlrwm.hesab.ui.lock.LockScreen
import io.github.abolfazlrwm.hesab.ui.onboarding.OnboardingProblem
import io.github.abolfazlrwm.hesab.ui.onboarding.OnboardingScreen
import io.github.abolfazlrwm.hesab.ui.privacy.PrivacyScreen
import io.github.abolfazlrwm.hesab.ui.reports.ReportsScreen
import io.github.abolfazlrwm.hesab.ui.settings.SettingsRoute
import io.github.abolfazlrwm.hesab.ui.theme.HesabTheme
import io.github.abolfazlrwm.hesab.ui.transactions.TransactionDetailScreen
import io.github.abolfazlrwm.hesab.ui.transactions.TransactionsScreen
import io.github.abolfazlrwm.hesab.widget.SpendingWidget
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val now = ZonedDateTime.parse("2026-12-08T09:00:00+03:30").toInstant().toEpochMilli()
    private val database = HesabDatabase.inMemory(ApplicationProvider.getApplicationContext())
    private val repository = TransactionRepository(database, "test")
    private val rows = runBlocking {
        repository.ingest(DemoData.messages(now))
        repository.observeAll().first()
    }
    private val month = JalaliCalendar.fromEpochMillis(now).let { JalaliMonth(it.year, it.month) }
    private val monthRows = rows.filter { it.jalaliYear == month.year && it.jalaliMonth == month.month }
    private val budgets = budgetProgress(
        summarize(monthRows),
        listOf(Budget("OTHER_OUT", 30_000_000), Budget("BILLS", 5_000_000), Budget("PURCHASE", 30_000_000)),
    )
    private val budgetRows = Category.forDirection(income = false).filterNot { it.isOwnTransfer }.map { category ->
        val spent = summarize(monthRows).expenseByCategory.find { it.category == category }?.total ?: 0
        BudgetRow(category, spent, budgets.find { it.category == category }?.limit)
    }

    @After
    fun closeDatabase() = database.close()

    private fun transferDetail(category: Category, remembered: Category?): TransactionDetail {
        val body = "بانک خاورمیانه\nانتقال از اینترنت بانک به\nکارت 8820\n-4,200,000\nمانده 211,500,410"
        val row = requireNotNull(SmsIngestor.toEntity(RawSms("+9820004861", body, now))).copy(category = category.name)
        val account = requireNotNull(SmsIngestor.counterpartyAccount(row))
        return TransactionDetail(row, Counterparty(account, otherRows = 3, remembered))
    }

    private fun shot(name: String, darkTheme: Boolean = true, content: @Composable () -> Unit) {
        compose.setContent { HesabTheme(darkTheme = darkTheme, content = content) }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun onboardingExplainsAccessAndOffersDemoWithoutPermission() {
        var requests = 0
        var demoStarts = 0
        shot("1-onboarding") {
            OnboardingScreen(
                busy = false,
                problem = null,
                onAsk = { requests++ },
                onOpenAppInfo = {},
                onOpenPrivacy = {},
                onDemo = { demoStarts++ },
            )
        }
        compose.onNodeWithText("همهٔ پیامک‌های صندوق ورودی", substring = true).assertIsDisplayed()
        compose.onNodeWithText("پیامک‌های دیگر ذخیره نمی‌شوند", substring = true).assertIsDisplayed()
        compose.onNodeWithText("ادامه با دادهٔ نمونه", substring = true).performClick()
        compose.runOnIdle {
            assertEquals(1, demoStarts)
            assertEquals(0, requests)
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun smsPermissionDenied() = shot("7-onboarding-denied", darkTheme = false) {
        OnboardingScreen(
            busy = false,
            problem = OnboardingProblem.DENIED,
            onAsk = {},
            onOpenAppInfo = {},
            onOpenPrivacy = {},
            onDemo = {},
        )
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun blockedAccessShowsBothActionsOnASmallPhone() {
        shot("10-onboarding-blocked", darkTheme = false) {
            OnboardingScreen(
                busy = false,
                problem = OnboardingProblem.BLOCKED,
                onAsk = {},
                onOpenAppInfo = {},
                onOpenPrivacy = {},
                onDemo = {},
                blockedHelp = smsBlockedHelp(sdk = 35),
            )
        }
        compose.onNodeWithText("Allow restricted settings", substring = true).assertIsDisplayed()
        compose.onNodeWithText("باز کردن اطلاعات برنامه").assertIsDisplayed()
        compose.onNodeWithText("ادامه با دادهٔ نمونه", substring = true).assertIsDisplayed()
    }

    @Test
    fun home() = shot("2-home") {
        HomeScreen(HomeState(month, summarize(monthRows), latestBalances(rows), rows.take(8), budgets, loaded = true), {}, {}, {}, {}, {})
    }

    @Test
    fun homeInTheLightTheme() = shot("14-home-light", darkTheme = false) {
        HomeScreen(HomeState(month, summarize(monthRows), latestBalances(rows), rows.take(8), loaded = true), {}, {}, {}, {}, {})
    }

    @Test
    fun titlesStayBelowTheStatusBar() {
        lateinit var view: View
        compose.setContent {
            view = LocalView.current
            HesabTheme { LedgerNavigation(repository) }
        }
        compose.runOnIdle {
            val statusBar = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 96, 0, 0))
                .build()
            ViewCompat.dispatchApplyWindowInsets(view, statusBar)
        }
        val title = compose.onNodeWithText("حساب").fetchSemanticsNode().boundsInRoot
        assertTrue("The title starts at ${title.top}", title.top >= 96)
    }

    @Test
    @Config(qualifiers = "fa-w320dp-h640dp-xhdpi")
    fun homeDoesNotDisplayAnUnreportedFeeAsZero() {
        var summary by mutableStateOf(MonthSummary.EMPTY.copy(income = 50_000, expense = 10_000))
        var selected: JalaliMonth? = null
        compose.setContent {
            HesabTheme { HomeScreen(HomeState(month, summary, loaded = true), {}, {}, {}, {}, {}, onOpenFees = { selected = it }) }
        }
        val stat = compose.onNodeWithText("کارمزدهای گزارش‌شده")
        stat.assertIsDisplayed()
        assertTrue(SemanticsActions.OnClick !in stat.fetchSemanticsNode().config)
        compose.onNodeWithText("گزارش نشده").assertIsDisplayed()
        compose.onNodeWithText("۰ تومان").assertDoesNotExist()

        compose.runOnIdle { summary = summary.copy(reportedFees = 0) }
        compose.onNodeWithText("گزارش نشده").assertDoesNotExist()
        compose.onNodeWithText("۰ تومان").assertIsDisplayed()
        stat.performClick()
        compose.runOnIdle { assertEquals(month, selected) }
    }

    @Test
    fun monthlyFeeOpensTheContributingTransactionAndReturnsToTheList() {
        val stamp = System.currentTimeMillis()
        val date = JalaliCalendar.fromEpochMillis(stamp)
        val sample = rows.first { it.isTransaction }.copy(
            id = 0, timestamp = stamp, jalaliYear = date.year, jalaliMonth = date.month, jalaliDay = date.day,
            bankName = "بانک نمونه", smsHash = "fee-detail", amount = 120_000L, fee = 2_001L,
            note = "یادداشت کارمزد", noteEdited = true,
        )
        runBlocking {
            database.transactionDao().insertAll(listOf(
                sample,
                sample.copy(bankName = "بانک بی‌کارمزد", smsHash = "no-separate-fee", fee = null),
                sample.copy(bankName = "بانک با کارمزد صفر", smsHash = "zero-fee", fee = 0L),
            ))
        }
        compose.setContent { HesabTheme { LedgerNavigation(repository) } }
        val label = "کارمزدهای گزارش‌شده"
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(label).fetchSemanticsNodes().any { SemanticsActions.OnClick in it.config }
        }
        compose.onNodeWithText(label).performClick()
        compose.onNodeWithText("ریز کارمزدها").assertIsDisplayed()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("بانک نمونه").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("بانک بی‌کارمزد").assertDoesNotExist()
        compose.onNodeWithText("بانک با کارمزد صفر").assertIsDisplayed()
        compose.onNodeWithText(formatToman(2_001)).assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/monthly-fees.png")
        compose.onNodeWithText("بانک نمونه").performClick()
        compose.onNodeWithText("جزئیات تراکنش").assertIsDisplayed()
        compose.onNodeWithText("یادداشت کارمزد").assertIsDisplayed()
        compose.onNodeWithContentDescription("بازگشت").performClick()
        compose.onNodeWithText("ریز کارمزدها").assertIsDisplayed()
    }

    @Test
    fun anAccountThatReportsComesIntoView() {
        val balances = latestBalances(rows)
        var state by mutableStateOf(HomeState(month, balances = balances.drop(1), loaded = true))
        compose.setContent { HesabTheme { HomeScreen(state, {}, {}, {}, {}, {}) } }
        compose.onNodeWithText("بلو بانک").assertDoesNotExist()
        compose.runOnIdle { state = state.copy(balances = balances) }
        compose.onNodeWithText("بلو بانک").assertIsDisplayed()
    }

    @Test
    fun emptyLedger() = shot("8-empty-ledger") {
        HomeScreen(HomeState(month, loaded = true), {}, {}, {}, {}, {}, smsOff = true)
    }

    @Test
    fun homeOpensSettingsWhenNewMessagesAreNotRecorded() {
        var opened = false
        shot("11-home-sms-off") {
            HomeScreen(
                HomeState(month, summarize(monthRows), latestBalances(rows), rows.take(8), loaded = true),
                onOpenTransaction = {},
                onOpenSettings = { opened = true },
                onSeeAll = {},
                onOpenBudgets = {},
                onAddCash = {},
                smsOff = true,
            )
        }
        compose.onNodeWithText("رفتن به تنظیمات").performClick()
        compose.runOnIdle { assertTrue(opened) }
    }

    @Test
    fun transactions() = shot("3-transactions") {
        TransactionsScreen(TransactionsState(rows = rows, loaded = true), {}, {}, {}, {})
    }

    @Test
    fun detail() = shot("4-detail") {
        TransactionDetailScreen(TransactionDetail(rows.first { it.accountLast4 != null }), {}, { _, _, _ -> }, {}, {}, {}, {}, {}, {})
    }

    @Test
    @OptIn(ExperimentalRoborazziApi::class)
    fun aCategoryReachesOtherTransfersOnlyWhenTheBoxIsTicked() {
        val picked = mutableListOf<Pair<Category, Boolean>>()
        compose.setContent {
            HesabTheme(darkTheme = true) {
                TransactionDetailScreen(
                    transferDetail(Category.TRANSFER_OUT, remembered = null),
                    onBack = {},
                    onCategory = { _, category, forAll -> picked += category to forAll },
                    onForgetCategory = {},
                    onNote = {},
                    onEditCash = {},
                    onDeleteCash = {},
                    onAddCash = {},
                    onOpenTransaction = {},
                )
            }
        }
        compose.onNodeWithText("انتقال به دیگران", substring = true).performClick()
        compose.onNodeWithText("اعمال برای همهٔ انتقال‌ها", substring = true).assertIsOff()
        captureScreenRoboImage("build/outputs/roborazzi/12-category-picker.png")
        compose.onNodeWithText("مسکن و اجاره", substring = true).performClick()

        compose.onNodeWithText("انتقال به دیگران", substring = true).performClick()
        compose.onNodeWithText("اعمال برای همهٔ انتقال‌ها", substring = true).assertIsOff().performClick()
        compose.onNodeWithText("مسکن و اجاره", substring = true).performClick()
        compose.runOnIdle { assertEquals(listOf(Category.HOUSING to false, Category.HOUSING to true), picked) }
    }

    @Test
    fun aRememberedCategoryCanBeForgotten() {
        val detail = transferDetail(Category.HOUSING, remembered = Category.HOUSING)
        var forgotten = 0
        shot("13-remembered-category", darkTheme = false) {
            TransactionDetailScreen(
                detail = detail,
                onBack = {},
                onCategory = { _, _, _ -> },
                onForgetCategory = { forgotten++ },
                onNote = {},
                onEditCash = {},
                onDeleteCash = {},
                onAddCash = {},
                onOpenTransaction = {},
            )
        }
        compose.onNodeWithText("فراموش کردن").performClick()
        compose.runOnIdle { assertEquals(1, forgotten) }
    }

    @Test
    fun anOwnTransferNamesTheOtherAccount() {
        val withdrawal = rows.first { it.categoryEnum == Category.OWN_TRANSFER_OUT }
        val detail = runBlocking { repository.observeDetail(withdrawal.id).first() }
        shot("19-own-transfer") { TransactionDetailScreen(detail, {}, { _, _, _ -> }, {}, {}, {}, {}, {}, {}) }
        compose.onNodeWithText("به بانک صادرات ایران", substring = true).assertIsDisplayed()
    }

    @Test
    fun reportsOpenOnlyTheSelectedMonthsFeesAndReturnToThatMonth() {
        val current = JalaliCalendar.currentMonth()
        val previous = current.previous()
        fun entry(period: JalaliMonth, bank: String, fee: Long) = rows.first { it.isTransaction }.copy(
            id = 0, smsHash = bank, bankName = bank, kind = "transaction", direction = "out",
            timestamp = period.days().first().atTime(12, 0).atZone(JalaliCalendar.TEHRAN).toInstant().toEpochMilli(),
            jalaliYear = period.year, jalaliMonth = period.month, jalaliDay = 1, amount = 120_000L, fee = fee,
        )
        runBlocking {
            val dao = database.transactionDao()
            dao.deleteAll()
            dao.insertAll(listOf(entry(current, "بانک ماه جاری", 6_000), entry(previous, "بانک ماه قبل", 2_001)))
        }
        fun waitForText(text: String) {
            compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(text).assertIsDisplayed()
        }

        val currentFees = "ریز کارمزدهای گزارش‌شده: ${formatToman(6_000)}"
        val previousFees = "ریز کارمزدهای گزارش‌شده: ${formatToman(2_001)}"
        compose.setContent { HesabTheme { LedgerNavigation(repository) } }
        compose.onNodeWithText("گزارش").performClick()
        waitForText(currentFees)
        compose.onNodeWithContentDescription("ماه قبل").performClick()
        waitForText(previousFees)
        compose.onNodeWithText(previous.format()).assertIsDisplayed()
        compose.onNodeWithText(currentFees).assertDoesNotExist()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/report-fee-link.png")

        compose.onNodeWithText(previousFees).performClick()
        waitForText("بانک ماه قبل")
        compose.onNodeWithText("ریز کارمزدها").assertIsDisplayed()
        compose.onNodeWithText(previous.format()).assertIsDisplayed()
        compose.onNodeWithText("بانک ماه جاری").assertDoesNotExist()
        compose.onNodeWithContentDescription("بازگشت").performClick()
        waitForText(previousFees)
        compose.onNodeWithText("گزارش ماهانه").assertIsDisplayed()
        compose.onNodeWithText(previous.format()).assertIsDisplayed()
    }

    @Test
    fun anUnreportedFeeIsNotAnActionButAReportedZeroOpensTheHistoricalMonth() {
        val esfand = JalaliMonth(1403, 12)
        var report by mutableStateOf(ReportsState(esfand, MonthSummary.EMPTY.copy(transactionCount = 1), loaded = true))
        var opened: JalaliMonth? = null
        compose.setContent { HesabTheme { ReportsScreen(report, {}, {}, {}, onOpenFees = { opened = it }) } }
        val missing = compose.onNodeWithText("کارمزد جداگانه‌ای گزارش نشده است.")
        missing.assertIsDisplayed()
        assertTrue(SemanticsActions.OnClick !in missing.fetchSemanticsNode().config)
        compose.onNodeWithText("ریز کارمزدهای گزارش‌شده:", substring = true).assertDoesNotExist()

        compose.runOnIdle { report = report.copy(summary = report.summary.copy(reportedFees = 0L)) }
        compose.onNodeWithText("ریز کارمزدهای گزارش‌شده: ${formatToman(0)}").performClick()
        compose.runOnIdle { assertEquals(esfand, opened) }
    }

    @Test
    fun reports() = shot("5-reports") {
        ReportsScreen(ReportsState(month, summarize(monthRows), budgets, loaded = true), {}, {}, {}, {})
    }

    @Test
    fun budgetList() = shot("17-budgets") { BudgetsScreen(budgetRows, onBack = {}, onSave = { _, _ -> }) }

    // On a screen wider than 320dp, Robolectric never settles with a text field in a dialog (robolectric#8460).
    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    @OptIn(ExperimentalRoborazziApi::class)
    fun aLimitIsTypedInTomanAndCanBeRemoved() {
        val saved = mutableListOf<Pair<Category, Long?>>()
        compose.setContent {
            HesabTheme(darkTheme = false) {
                BudgetsScreen(budgetRows, onBack = {}, onSave = { category, amount -> saved += category to amount })
            }
        }
        compose.onNodeWithText("خوراک و رستوران").performClick()
        compose.onNodeWithText("ذخیره").assertIsNotEnabled()
        compose.onNodeWithText("مبلغ به تومان").performTextInput("۲۵۰۰۰۰۰")
        compose.onNodeWithText("۲٬۵۰۰٬۰۰۰ تومان").assertIsDisplayed()
        captureScreenRoboImage("build/outputs/roborazzi/18-budget-dialog.png")
        compose.onNodeWithText("ذخیره").performClick()

        compose.onNodeWithText("خرید با کارت").performClick()
        compose.onNodeWithText("برداشتن سقف").performClick()
        compose.runOnIdle { assertEquals(listOf(Category.FOOD to 25_000_000L, Category.PURCHASE to null), saved) }
    }

    @Test
    @Config(application = HesabApp::class)
    fun settings() {
        val app = ApplicationProvider.getApplicationContext<HesabApp>()
        val widgets = AppWidgetManager.getInstance(app)
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
        shadowOf(widgets).setRequestPinAppWidgetSupported(true)
        var opened = false
        shot("6-settings") { SettingsRoute(onBack = {}, onOpenDemo = { opened = true }, onOpenPrivacy = {}) }
        compose.onNodeWithText("دیدن داده‌های نمونه").performClick()
        compose.onNodeWithText("ویجت خرج این ماه").performClick()
        compose.runOnIdle {
            assertTrue(opened)
            assertEquals(1, widgets.getAppWidgetIds(ComponentName(app, SpendingWidget::class.java)).size)
        }
    }

    @Test
    @Config(application = HesabApp::class)
    fun firstDemoLeavesBackupRestoreAccessibleWithoutSms() {
        val app = ApplicationProvider.getApplicationContext<HesabApp>()
        var opened = false
        compose.setContent { HesabTheme { HesabRoot(app.container) { opened = true } } }
        compose.onNodeWithText("ادامه با دادهٔ نمونه", substring = true).performClick()
        compose.runOnIdle { assertTrue(opened) }
        compose.onNodeWithContentDescription("تنظیمات").performClick()
        compose.onNodeWithText("بازگردانی پشتیبان").assertIsDisplayed()
    }

    @Test
    @Config(application = HesabApp::class)
    fun theWholePrivacyPolicyOpensFromTheFirstScreenAndFromSettings() {
        val app = ApplicationProvider.getApplicationContext<HesabApp>()
        compose.setContent { HesabTheme { HesabRoot(app.container) {} } }
        compose.onNodeWithText("متن کامل حریم خصوصی").performClick()
        compose.onNodeWithText("چه پیامک‌هایی خوانده می‌شوند؟").assertIsDisplayed()
        compose.onNodeWithContentDescription("بازگشت").performClick()

        compose.onNodeWithText("ادامه با دادهٔ نمونه", substring = true).performClick()
        compose.onNodeWithContentDescription("تنظیمات").performClick()
        compose.onNodeWithText("حریم خصوصی").performClick()
        compose.onNodeWithText("چه پیامک‌هایی خوانده می‌شوند؟").assertIsDisplayed()
        compose.onNodeWithContentDescription("بازگشت").performClick()
        compose.onNodeWithText("بازگردانی پشتیبان").assertIsDisplayed()
    }

    @Test
    fun lockedLedger() = shot("20-lock") { LockScreen(onUnlock = {}) }

    @Test
    fun privacyPolicy() = shot("16-privacy", darkTheme = false) { PrivacyScreen(onBack = {}) }

    @Test
    fun demoNavigationWorksWithoutTheApplicationLedger() {
        compose.setContent { HesabTheme { DemoRoute(onExit = {}) } }
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("موجودی حساب‌ها").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("تنظیمات").assertDoesNotExist()
        compose.onNodeWithText("تراکنش‌ها").performClick()
        compose.onNodeWithText("جست‌وجوی تراکنش‌ها").assertIsDisplayed()
        compose.onNodeWithText("خروج از نمونه").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/15-navigation.png")
    }

    @Test
    fun exitDemo() {
        var exited = false
        shot("9-demo") {
            DemoFrame(onExit = { exited = true }) {
                val home = HomeState(month, summarize(monthRows), latestBalances(rows), rows.take(8), loaded = true)
                HomeScreen(home, {}, onOpenSettings = null, onSeeAll = {}, onOpenBudgets = {}, onAddCash = {})
            }
        }
        compose.onNodeWithText("خروج از نمونه").performClick()
        compose.runOnIdle { assertTrue(exited) }
    }
}
