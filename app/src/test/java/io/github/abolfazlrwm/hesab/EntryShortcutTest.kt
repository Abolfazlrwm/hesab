package io.github.abolfazlrwm.hesab

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = HesabApp::class, sdk = [34])
class EntryShortcutTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun theFormOpensOnTopOfHome() {
        val app = ApplicationProvider.getApplicationContext<HesabApp>()
        app.container.settings.setOnboarded(true)
        ActivityScenario.launch(MainActivity::class.java).close()
        val shortcut = ShortcutManagerCompat.getDynamicShortcuts(app).single()
        ActivityScenario.launch<MainActivity>(shortcut.intent).use {
            compose.waitUntil(timeoutMillis = 10_000) {
                compose.onAllNodesWithText("ثبت").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithContentDescription("بازگشت").performClick()
            compose.onNodeWithText("آخرین تراکنش‌ها").assertIsDisplayed()
        }
    }
}
