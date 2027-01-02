package io.github.abolfazlrwm.hesab.ui

import android.app.Application
import android.app.KeyguardManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.view.View
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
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
import io.github.abolfazlrwm.hesab.data.ParserPreview
import io.github.abolfazlrwm.hesab.data.TransactionDetail
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.MonthSummary
import io.github.abolfazlrwm.hesab.domain.formatToman
import io.github.abolfazlrwm.hesab.domain.budgetProgress
import io.github.abolfazlrwm.hesab.domain.chartMonths
import io.github.abolfazlrwm.hesab.domain.compare
import io.github.abolfazlrwm.hesab.domain.latestBalances
import io.github.abolfazlrwm.hesab.domain.summarize
import io.github.abolfazlrwm.hesab.domain.toPersianDigits
import io.github.abolfazlrwm.hesab.sms.DemoData
import io.github.abolfazlrwm.hesab.sms.RawSms
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import io.github.abolfazlrwm.hesab.ui.budgets.BudgetsScreen
import io.github.abolfazlrwm.hesab.ui.home.HomeScreen
import io.github.abolfazlrwm.hesab.ui.lock.LockScreen
import io.github.abolfazlrwm.hesab.ui.onboarding.OnboardingProblem
import io.github.abolfazlrwm.hesab.ui.onboarding.SmsSetupScreen
import io.github.abolfazlrwm.hesab.ui.onboarding.WelcomeScreen
import io.github.abolfazlrwm.hesab.ui.privacy.PrivacyScreen
import io.github.abolfazlrwm.hesab.ui.reports.ReportMonthPicker
import io.github.abolfazlrwm.hesab.ui.reports.ReportsScreen
import io.github.abolfazlrwm.hesab.ui.settings.ParserPreviewDialog
import io.github.abolfazlrwm.hesab.ui.settings.ParserPreviewSetting
import io.github.abolfazlrwm.hesab.ui.settings.SettingsRoute
import io.github.abolfazlrwm.hesab.ui.theme.HesabTheme
import io.github.abolfazlrwm.hesab.ui.transactions.TransactionDetailScreen
import io.github.abolfazlrwm.hesab.ui.transactions.TransactionsScreen
import io.github.abolfazlrwm.hesab.widget.SpendingWidget
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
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
import java.util.concurrent.ConcurrentLinkedQueue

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
    private val totals = runBlocking { repository.observeTotals(chartMonths(month, month)).first() }
    private val comparison = compare(totals, month, JalaliCalendar.fromEpochMillis(now))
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
    fun theFirstScreenOffersEveryWayToStart() {
        val chosen = mutableListOf<String>()
        shot("1-onboarding") {
            WelcomeScreen(
                busy = false,
                message = null,
                onMessageShown = {},
                onSms = { chosen += "messages" },
                onWithoutSms = { chosen += "by hand" },
                onRestore = { chosen += "backup" },
                onDemo = { chosen += "demo" },
                onOpenPrivacy = { chosen += "privacy" },
            )
        }
        for (label in listOf("ثبت خودکار از پیامک بانک", "بدون پیامک", "پشتیبان دارم", "دیدن با دادهٔ نمونه", "حریم خصوصی")) {
            compose.onNodeWithText(label).performClick()
        }
        compose.runOnIdle { assertEquals(listOf("messages", "by hand", "backup", "demo", "privacy"), chosen) }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun theChoicesFitOnASmallPhone() {
        compose.setContent { HesabTheme { WelcomeScreen(busy = false, message = null, {}, {}, {}, {}, {}, {}) } }
        compose.onNodeWithText("بدون پیامک").assertIsDisplayed()
        compose.onNodeWithText("پشتیبان دارم").assertIsDisplayed()
    }

    @Test
    fun smsAccessIsExplainedBeforeItIsRequested() {
        var requests = 0
        shot("26-sms-setup") {
            SmsSetupScreen(
                busy = false,
                problem = null,
                onBack = {},
                onAsk = { requests++ },
                onOpenAppInfo = {},
                onOpenPrivacy = {},
                onWithoutSms = {},
            )
        }
        compose.onNodeWithText("همهٔ پیامک‌های صندوق ورودی", substring = true).assertIsDisplayed()
        compose.onNodeWithText("پیامک‌های دیگر ذخیره نمی‌شوند", substring = true).assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, requests) }
        compose.onNodeWithText("درخواست دسترسی به پیامک‌ها").performClick()
        compose.runOnIdle { assertEquals(1, requests) }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun smsPermissionDenied() = shot("7-onboarding-denied", darkTheme = false) {
        SmsSetupScreen(
            busy = false,
            problem = OnboardingProblem.DENIED,
            onBack = {},
            onAsk = {},
            onOpenAppInfo = {},
            onOpenPrivacy = {},
            onWithoutSms = {},
        )
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun blockedAccessShowsBothActionsOnASmallPhone() {
        shot("10-onboarding-blocked", darkTheme = false) {
            SmsSetupScreen(
                busy = false,
                problem = OnboardingProblem.BLOCKED,
                onBack = {},
                onAsk = {},
                onOpenAppInfo = {},
                onOpenPrivacy = {},
                onWithoutSms = {},
                blockedHelp = smsBlockedHelp(sdk = 35),
            )
        }
        compose.onNodeWithText("Allow restricted settings", substring = true).assertIsDisplayed()
        compose.onNodeWithText("باز کردن اطلاعات برنامه").assertIsDisplayed()
        compose.onNodeWithText("ادامه بدون پیامک").assertIsDisplayed()
    }

    private val home = HomeState(
        month = month,
        summary = summarize(monthRows),
        balances = latestBalances(rows),
        recent = rows.take(8),
        comparison = comparison,
        loaded = true,
    )

    @Test
    fun home() = shot("2-home") { HomeScreen(home.copy(budgets = budgets), {}, {}, {}, {}, {}) }

    @Test
    fun homeInTheLightTheme() = shot("14-home-light", darkTheme = false) { HomeScreen(home, {}, {}, {}, {}, {}) }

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
                home.copy(hasMessages = true),
                onOpenTransaction = {},
                onOpenSettings = { opened = true },
                onSeeAll = {},
                onOpenBudgets = {},
                onAddEntry = {},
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
                    onEdit = {},
                    onDelete = {},
                    onAddEntry = {},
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
                onEdit = {},
                onDelete = {},
                onAddEntry = {},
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
        compose.setContent {
            HesabTheme {
                ReportsScreen(
                    state = report, onPrevious = {}, onNext = {}, onPick = {},
                    observeMonths = repository::observeTransactionMonths,
                    onOpenCategory = {}, onOpenBudgets = {}, onOpenFees = { opened = it },
                )
            }
        }
        val missing = compose.onNodeWithText("کارمزد جداگانه‌ای گزارش نشده است.")
        missing.assertIsDisplayed()
        assertTrue(SemanticsActions.OnClick !in missing.fetchSemanticsNode().config)
        compose.onNodeWithText("ریز کارمزدهای گزارش‌شده:", substring = true).assertDoesNotExist()

        compose.runOnIdle { report = report.copy(summary = report.summary.copy(reportedFees = 0L)) }
        compose.onNodeWithText("ریز کارمزدهای گزارش‌شده: ${formatToman(0)}").performClick()
        compose.runOnIdle { assertEquals(esfand, opened) }
    }

    @Test
    fun reportTitleJumpsAcrossYearsAndCanReturnToThisMonth() {
        val current = JalaliCalendar.currentMonth()
        val historical = JalaliMonth(current.year - 2, 12)
        fun title(month: JalaliMonth) = compose.onNodeWithContentDescription("انتخاب ماه و سال: ${month.format()}")
        compose.setContent { HesabTheme { LedgerNavigation(repository) } }
        compose.onNodeWithText("گزارش").performClick()
        title(current).performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement(historical.year.toString().toPersianDigits())
        compose.onNodeWithText("اسفند").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText(historical.format()).fetchSemanticsNodes().isNotEmpty() }
        title(historical).assertIsDisplayed()

        title(historical).performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("1400")
        compose.onNodeWithText("انصراف").performClick()
        title(historical).assertIsDisplayed()
        title(historical).performClick()
        compose.onNodeWithText("این ماه").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText(current.format()).fetchSemanticsNodes().isNotEmpty() }
        title(current).assertIsDisplayed()
        compose.onNodeWithContentDescription("ماه بعد").assertIsNotEnabled()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    @Config(qualifiers = "fa-w320dp-h640dp-xhdpi")
    fun reportYearAcceptsLocalDigitsButNotInvalidOrFutureMonths() {
        val current = JalaliMonth(1405, 1)
        var picked: JalaliMonth? = null
        compose.setContent {
            HesabTheme {
                ReportMonthPicker(current, current, repository::observeTransactionMonths, onPick = { picked = it }, onDismiss = {})
            }
        }
        val year = compose.onNode(hasSetTextAction())
        val esfand = compose.onNodeWithText("اسفند")
        esfand.performScrollTo().assertIsNotEnabled()
        for (invalid in listOf("", "۱۴۰۶", "۰", "14X0")) {
            year.performScrollTo().performTextReplacement(invalid)
            compose.onNodeWithText("فروردین").performScrollTo().assertIsNotEnabled()
        }
        compose.runOnIdle { assertEquals(null, picked) }
        year.performScrollTo().performTextReplacement("١٤٠٤")
        esfand.performScrollTo().performClick()
        compose.runOnIdle { assertEquals(JalaliMonth(1404, 12), picked) }
        year.performScrollTo().performTextReplacement("1403")
        compose.onNodeWithText("آبان").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(JalaliMonth(1403, 8), picked) }
        captureScreenRoboImage("build/outputs/roborazzi/report-month-picker.png")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun monthMarkersChangeWithTheYearAndDoNotDisableEmptyMonths() {
        val current = JalaliMonth(1405, 2)
        val selected = JalaliMonth(1404, 12)
        val previousYear = MutableStateFlow(listOf(12))
        val thisYear = MutableSharedFlow<List<Int>>(replay = 1)
        val requested = mutableListOf<Int>()
        val observe: (Int) -> Flow<List<Int>> = { year ->
            requested += year
            when (year) {
                1404 -> previousYear
                1405 -> thisYear
                else -> error("Unexpected year: $year")
            }
        }
        var open by mutableStateOf(true)
        var picked: JalaliMonth? = null
        compose.setContent {
            HesabTheme {
                if (open) ReportMonthPicker(selected, current, observe, onPick = { picked = it; open = false }, onDismiss = { open = false })
            }
        }
        fun waitForStatus(month: String, status: String) {
            val node = hasText(month) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, status)
            compose.waitUntil(10_000) { compose.onAllNodes(node).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(node).performScrollTo().assertIsDisplayed()
        }
        waitForStatus("اسفند", "دارای تراکنش")
        compose.onNodeWithText("اسفند").assertIsSelected()
        waitForStatus("مهر", "بدون تراکنش")
        previousYear.value = listOf(7, 12)
        waitForStatus("مهر", "دارای تراکنش")
        captureScreenRoboImage("build/outputs/roborazzi/report-month-activity.png")

        val year = compose.onNode(hasSetTextAction())
        year.performScrollTo().performTextReplacement("")
        compose.waitUntil(10_000) { previousYear.subscriptionCount.value == 0 }
        year.performTextReplacement("۱۴۰۵")
        compose.waitUntil(10_000) { thisYear.subscriptionCount.value == 1 }
        compose.onNodeWithText("در حال بررسی ماه‌ها…").assertIsDisplayed()
        compose.onNodeWithText("اسفند").performScrollTo().assertIsNotEnabled()
        check(thisYear.tryEmit(emptyList()))
        waitForStatus("فروردین", "بدون تراکنش")
        compose.onNodeWithText("فروردین").performClick()
        compose.runOnIdle {
            assertEquals(JalaliMonth(1405, 1), picked)
            assertEquals(listOf(1404, 1405), requested)
        }
        compose.waitUntil(10_000) { thisYear.subscriptionCount.value == 0 }
    }

    @Test
    fun reports() {
        val picked = mutableListOf<JalaliMonth>()
        shot("5-reports") {
            ReportsScreen(
                ReportsState(month, summarize(monthRows), budgets, totals, comparison, loaded = true),
                onPrevious = {},
                onNext = {},
                onPick = { picked += it },
                observeMonths = repository::observeTransactionMonths,
                onOpenCategory = {},
                onOpenBudgets = {},
                onOpenFees = {},
            )
        }
        compose.onNodeWithText("۷٫۵ میلیون تومان کمتر از همین موقع در آبان").assertIsDisplayed()
        compose.onNodeWithContentDescription("آذر ۱۴۰۵: ۶٬۵۸۳٬۰۰۰ تومان").assertIsSelected()
        compose.onNodeWithContentDescription("آبان ۱۴۰۵: ۱۴٬۱۳۰٬۰۰۰ تومان").performClick()
        compose.runOnIdle { assertEquals(listOf(JalaliMonth(1405, 8)), picked) }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun aNarrowChartKeepsTheMonthBeforeTheOneItShows() {
        var shown by mutableStateOf(month)
        val today = JalaliCalendar.fromEpochMillis(now)
        shot("27-narrow-chart", darkTheme = false) {
            Surface { TrendCard(totals, shown, compare(totals, shown, today), onPick = {}) }
        }
        compose.onNodeWithContentDescription("آبان", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("مرداد", substring = true).assertDoesNotExist()
        compose.runOnIdle { shown = JalaliMonth(1405, 5) }
        compose.onNodeWithContentDescription("تیر", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("آذر", substring = true).assertDoesNotExist()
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
    fun settingsOpensTheEmptyLedgerPreviewOnlyWhenRequested() {
        compose.setContent { HesabTheme { SettingsRoute(onBack = {}, onOpenDemo = {}, onOpenPrivacy = {}) } }
        compose.onNodeWithText("مقایسه با تحلیل‌گر فعلی").assertDoesNotExist()
        compose.onNodeWithText("مقایسهٔ پیامک‌های ذخیره‌شده").performScrollTo().performClick()
        val empty = "هیچ پیامک بانکی ذخیره‌شده‌ای برای بررسی نیست."
        compose.waitUntil(10_000) { compose.onAllNodesWithText(empty).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(empty).assertIsDisplayed()
        compose.onNodeWithText("بستن").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("مقایسه با تحلیل‌گر فعلی").assertDoesNotExist()
    }

    @Test
    fun reopeningThePreviewReadsTheCurrentLedgerWithoutChangingIt() {
        val reports = ConcurrentLinkedQueue<ParserPreview>()
        compose.setContent {
            HesabTheme {
                ParserPreviewSetting(enabled = true) {
                    repository.previewParserChanges().also { reports.add(it) }
                }
            }
        }
        fun openAndCheck(reads: Int, messages: Int) {
            compose.onNodeWithText("مقایسهٔ پیامک‌های ذخیره‌شده").performSemanticsAction(SemanticsActions.OnClick)
            compose.onNodeWithText("مقایسه با تحلیل‌گر فعلی").assertIsDisplayed()
            compose.waitUntil(10_000) { reports.size == reads }
            compose.waitForIdle()
            assertEquals(messages, reports.last().examined)
            compose.onNodeWithText("پیامک‌های بررسی‌شده: ${messages.toString().toPersianDigits()}").assertIsDisplayed()
        }
        assertTrue(reports.isEmpty())
        openAndCheck(1, rows.size)
        compose.onNodeWithText("بستن").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("مقایسه با تحلیل‌گر فعلی").assertDoesNotExist()

        val sample = RawSms("0999 992 0000", "واریز مبلغ:120,000 ریال", now + 1)
        runBlocking { assertEquals(1, repository.ingest(listOf(sample))) }
        val before = runBlocking { repository.observeAll().first() }
        openAndCheck(2, rows.size + 1)
        compose.onNodeWithText(sample.body).assertDoesNotExist()
        compose.onNodeWithText(sample.sender).assertDoesNotExist()
        compose.onNodeWithText("بستن").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(before, runBlocking { repository.observeAll().first() })
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun previewShowsDistinctMessagesAndOverlappingReasons() {
        val report = ParserPreview(examined = 4, different = 2, rejected = 1, feeChanges = 1, balanceChanges = 1)
        compose.setContent { HesabTheme { ParserPreviewDialog(load = { report }, onDismiss = {}) } }
        val reasons = listOf(
            "پیامک‌های متفاوت: ۲", "دیگر پذیرفته نمی‌شود: ۱", "کارمزد متفاوت: ۱", "ماندهٔ متفاوت: ۱",
        )
        for (line in reasons) compose.onNodeWithText(line).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("مبلغ متفاوت:", substring = true).assertDoesNotExist()
        captureScreenRoboImage("build/outputs/roborazzi/parser-preview.png")
    }

    @Test
    fun dismissingThePreviewCancelsTheRead() {
        var open by mutableStateOf(true)
        var cancelled = false
        compose.setContent {
            HesabTheme {
                if (open) ParserPreviewDialog(
                    load = {
                        try {
                            awaitCancellation()
                        } finally {
                            cancelled = true
                        }
                    },
                    onDismiss = { open = false },
                )
            }
        }
        compose.onNodeWithText("در حال بررسی پیامک‌های ذخیره‌شده…").assertIsDisplayed()
        compose.onNodeWithText("بستن").performClick()
        compose.runOnIdle { assertTrue(cancelled) }
    }

    @Test
    fun previewFailureDoesNotExposeTheExceptionText() {
        compose.setContent { HesabTheme { ParserPreviewDialog(load = { error("private fixture") }, onDismiss = {}) } }
        compose.onNodeWithText("بررسی کامل نشد. می‌توانید دوباره امتحان کنید.").assertIsDisplayed()
        compose.onNodeWithText("private fixture", substring = true).assertDoesNotExist()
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
        compose.onNodeWithText("دیدن داده‌های نمونه").performScrollTo().performClick()
        compose.onNodeWithText("ویجت خرج این ماه").performScrollTo().performClick()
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
        compose.onNodeWithText("دیدن با دادهٔ نمونه").performClick()
        compose.runOnIdle { assertTrue(opened) }
        compose.onNodeWithContentDescription("تنظیمات").performClick()
        compose.onNodeWithText("بازگردانی پشتیبان").assertIsDisplayed()
    }

    @Test
    @Config(application = HesabApp::class)
    fun theWholePrivacyPolicyOpensFromTheFirstScreenAndFromSettings() {
        val app = ApplicationProvider.getApplicationContext<HesabApp>()
        compose.setContent { HesabTheme { HesabRoot(app.container) {} } }
        compose.onNodeWithText("حریم خصوصی").performClick()
        compose.onNodeWithText("چه پیامک‌هایی خوانده می‌شوند؟").assertIsDisplayed()
        compose.onNodeWithContentDescription("بازگشت").performClick()

        compose.onNodeWithText("دیدن با دادهٔ نمونه").performClick()
        compose.onNodeWithContentDescription("تنظیمات").performClick()
        compose.onNodeWithText("حریم خصوصی").performScrollTo().performClick()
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
                HomeScreen(home, {}, onOpenSettings = null, onSeeAll = {}, onOpenBudgets = {}, onAddEntry = {})
            }
        }
        compose.onNodeWithText("خروج از نمونه").performClick()
        compose.runOnIdle { assertTrue(exited) }
    }
}
