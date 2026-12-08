package io.github.abolfazlrwm.hesab.ui

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.latestBalances
import io.github.abolfazlrwm.hesab.domain.summarize
import io.github.abolfazlrwm.hesab.sms.DemoData
import io.github.abolfazlrwm.hesab.sms.SmsIngestor
import io.github.abolfazlrwm.hesab.ui.home.HomeScreen
import io.github.abolfazlrwm.hesab.ui.onboarding.OnboardingScreen
import io.github.abolfazlrwm.hesab.ui.reports.ReportsScreen
import io.github.abolfazlrwm.hesab.ui.theme.HesabTheme
import io.github.abolfazlrwm.hesab.ui.transactions.TransactionDetailScreen
import io.github.abolfazlrwm.hesab.ui.transactions.TransactionsScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZonedDateTime

/**
 * Renders every screen with demo data. `./gradlew recordRoborazziDebug` writes the PNGs to
 * app/build/outputs/roborazzi; CI uploads them and the README uses them.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val now = ZonedDateTime.parse("2026-12-08T09:00:00+03:30").toInstant().toEpochMilli()
    private val rows = DemoData.messages(now)
        .mapNotNull { SmsIngestor.toEntity(it) }
        .sortedByDescending { it.timestamp }
        .mapIndexed { index, row -> row.copy(id = index + 1L) }
    private val month = JalaliCalendar.fromEpochMillis(now).let { JalaliMonth(it.year, it.month) }
    private val monthRows = rows.filter { it.jalaliYear == month.year && it.jalaliMonth == month.month }

    private fun shot(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent { HesabTheme(darkTheme = true, content = content) }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun onboarding() = shot("1-onboarding") { OnboardingScreen(busy = false, denied = false, onGrant = {}, onDemo = {}) }

    @Test
    fun home() = shot("2-home") {
        HomeScreen(HomeState(month, summarize(monthRows), latestBalances(rows), rows.take(8), loaded = true), {}, {}, {})
    }

    @Test
    fun transactions() = shot("3-transactions") {
        TransactionsScreen(TransactionsState(rows = rows, loaded = true), {}, {}, {})
    }

    @Test
    fun detail() = shot("4-detail") {
        TransactionDetailScreen(rows.first { it.counterpartyLast4 != null || it.accountLast4 != null }, {}, { _, _, _ -> }, {})
    }

    @Test
    fun reports() = shot("5-reports") { ReportsScreen(ReportsState(month, summarize(monthRows), loaded = true), {}, {}) }
}
