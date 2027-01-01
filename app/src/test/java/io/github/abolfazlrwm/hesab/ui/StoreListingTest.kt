package io.github.abolfazlrwm.hesab.ui

import android.Manifest
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.abolfazlrwm.hesab.HesabApp
import io.github.abolfazlrwm.hesab.HesabRoot
import io.github.abolfazlrwm.hesab.R
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.sms.DemoData
import io.github.abolfazlrwm.hesab.sms.RawSms
import io.github.abolfazlrwm.hesab.ui.theme.HesabTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws the images in fastlane/metadata: the launcher icon and 1080×1920 pages with fictional messages. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HesabApp::class, sdk = [34], qualifiers = "w432dp-h768dp-400dpi")
class StoreListingTest {
    @get:Rule
    val compose = createComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<HesabApp>()

    private fun save(name: String) = compose.onRoot().captureRoboImage("build/outputs/roborazzi/store-$name.png")

    private fun waitForText(text: String) = compose.waitUntil(timeoutMillis = 10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private suspend fun TransactionRepository.sort(amount: Long, category: Category) {
        val row = observeAll().first().first { it.amount == amount }
        setCategory(row, category, rememberForCounterparty = false)
    }

    private suspend fun TransactionRepository.addAMonthOfSpending() {
        val now = System.currentTimeMillis()
        val body = "بانک خاورمیانه\nانتقال از اینترنت بانک به\nکارت 8820\n-85,000,000\nمانده 130,700,410"
        ingest(DemoData.messages(now) + RawSms("+9820004861", body, now - 1_800_000))
        val rent = observeRecent(1).first().single()
        setCategory(rent, Category.HOUSING, rememberForCounterparty = true)
        setNote(rent.id, "اجارهٔ این ماه")
        sort(450_000_000, Category.SALARY)
        sort(18_500_000, Category.FOOD)
        sort(12_750_000, Category.TRANSPORT)
        sort(2_500_000, Category.HEALTH)
        setBudget(Category.FOOD, 40_000_000)
        setBudget(Category.TRANSPORT, 15_000_000)
        setBudget(Category.HEALTH, 20_000_000)
    }

    private fun startWithAMonthOfSpending() {
        shadowOf(app).grantPermissions(Manifest.permission.RECEIVE_SMS)
        app.container.settings.setOnboarded(true)
        runBlocking { app.container.repository.addAMonthOfSpending() }
    }

    /** A headline above the running app, in the frame of a phone that stands on the bottom edge. */
    @Composable
    private fun Page(topic: String, headline: String) = HesabTheme(darkTheme = false) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary)) {
            Column(
                Modifier.height(180.dp).align(Alignment.CenterHorizontally),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                Text(
                    topic,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    headline,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.headlineLarge,
                )
            }
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density * 0.85f)) {
                Box(
                    Modifier
                        .padding(horizontal = 32.dp)
                        .clip(RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp))
                        .background(MaterialTheme.colorScheme.onPrimaryContainer)
                        .padding(start = 8.dp, top = 8.dp, end = 8.dp)
                        .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)),
                ) {
                    HesabRoot(app.container) {}
                }
            }
        }
    }

    @Test
    fun aWalkThroughTheApp() {
        startWithAMonthOfSpending()
        var topic by mutableStateOf("حساب")
        var headline by mutableStateOf("خرج این ماه\nاز روی پیامک‌های بانک")
        compose.setContent { Page(topic, headline) }
        waitForText("موجودی حساب‌ها")
        save("1-home")

        topic = "گزارش ماهانه"
        headline = "این ماه بیشتر خرج کرده‌اید\nیا ماه قبل؟"
        compose.onNodeWithText("گزارش").performClick()
        waitForText("هزینه‌ها بر اساس دسته")
        save("2-report")

        topic = "ثبت دستی"
        headline = "خرج بدون پیامک هم\nاز قلم نمی‌افتد"
        compose.onNodeWithText("خانه").performClick()
        compose.onNodeWithContentDescription("ثبت خرج").performClick()
        waitForText("مبلغ")
        compose.onNodeWithText("مبلغ").performTextInput("180")
        compose.onNodeWithText("هزار").performClick()
        compose.onNodeWithText("خوراک و رستوران").performClick()
        save("3-cash")

        topic = "بودجهٔ ماهانه"
        headline = "برای هر دسته سقف بگذارید\nو ببینید چقدر مانده"
        compose.onNodeWithContentDescription("بازگشت").performClick()
        compose.onNodeWithText("ویرایش").performClick()
        waitForText("بدون سقف")
        save("4-budgets")
    }

    @Test
    fun whatHappensToMessages() {
        compose.setContent { Page("حریم خصوصی", "پیامک‌ها روی خود گوشی\nو بدون اینترنت بررسی می‌شوند") }
        compose.onNodeWithText("ثبت خودکار از پیامک بانک").performClick()
        save("5-privacy")
    }

    /** Myket wants at least three plain screenshots. */
    @Test
    fun screenshotsInTheDarkTheme() {
        startWithAMonthOfSpending()
        compose.setContent { HesabTheme(darkTheme = true) { HesabRoot(app.container) {} } }
        waitForText("موجودی حساب‌ها")
        save("6-dark-home")
        compose.onNodeWithText("تراکنش‌ها").performClick()
        waitForText("مسکن و اجاره")
        save("7-dark-transactions")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("بین حساب‌های خودم"))
        compose.onAllNodesWithText("بین حساب‌های خودم").onFirst().performClick()
        waitForText("پیامک اصلی")
        save("8-dark-own-transfer")
    }

    @Test
    fun theIcon() {
        // A launcher masks the middle 72dp of each 108dp layer. The store wants that square as it is.
        val launcher = app.getDrawable(R.mipmap.ic_launcher) as AdaptiveIconDrawable
        val icon = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(icon)
        for (layer in listOf(launcher.background, launcher.foreground)) {
            layer.setBounds(-128, -128, 640, 640)
            layer.draw(canvas)
        }
        icon.captureRoboImage("build/outputs/roborazzi/store-icon.png")
    }
}
