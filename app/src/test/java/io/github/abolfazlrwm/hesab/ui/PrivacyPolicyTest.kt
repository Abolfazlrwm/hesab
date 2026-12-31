package io.github.abolfazlrwm.hesab.ui

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abolfazlrwm.hesab.R
import io.github.abolfazlrwm.hesab.ui.privacy.privacySections
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class PrivacyPolicyTest {
    @Test
    fun theAppShowsThePublishedPolicy() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val published = File("../PRIVACY.md").readText()
            .substringAfter("# حریم خصوصی «حساب»")
            .substringBefore("</div>")
        val shown = (listOf(R.string.privacy_intro) + privacySections.flatMap { (title, text) -> listOf(title, text) })
            .joinToString("\n") { app.getString(it) }
        assertEquals(words(published), words(shown))
    }

    // The app has bullets where the document has Markdown.
    private fun words(text: String): List<String> =
        text.replace(Regex("[#`•]"), "").split(Regex("\\s+")).filter { it.isNotEmpty() && it != "-" }
}
