package io.github.abolfazlrwm.hesab.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.abolfazlrwm.hesab.HesabApp
import io.github.abolfazlrwm.hesab.MainActivity
import io.github.abolfazlrwm.hesab.R
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.sms.RawSms
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HesabApp::class, sdk = [34], qualifiers = "xxhdpi")
class SpendingWidgetTest {
    private val app get() = ApplicationProvider.getApplicationContext<HesabApp>()
    private val now = ZonedDateTime.parse("2026-12-08T09:00:00+03:30").toInstant().toEpochMilli()

    /** The same purchase now and in an earlier month. */
    private fun buyTwice(now: Long = this.now) = runBlocking {
        val body = "کارت:7731\nخرید شتابي:12,750,000\nمانده:27,968,902"
        val earlier = now - Duration.ofDays(40).toMillis()
        app.container.repository.ingest(listOf(now, earlier).map { RawSms("98700719", body, it) })
    }

    private fun widget(): View =
        runBlocking { spendingViews(app, app.container, JalaliMonth(1405, 9)) }.apply(app, FrameLayout(app))

    private fun View.shownText(id: Int): String? =
        findViewById<TextView>(id).takeIf { it.visibility == View.VISIBLE }?.text?.toString()

    private fun View.toBitmap(): Bitmap {
        val density = resources.displayMetrics.density
        fun exactly(dp: Int) = View.MeasureSpec.makeMeasureSpec((dp * density).toInt(), View.MeasureSpec.EXACTLY)
        measure(exactly(200), exactly(80))
        layout(0, 0, measuredWidth, measuredHeight)
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }
    }

    private fun saveBothStates(name: String) {
        buyTwice()
        val open = widget().toBitmap()
        app.container.settings.setLockEnabled(true)
        val locked = widget().toBitmap()
        val gap = 48
        val sheet = Bitmap.createBitmap(open.width + 2 * gap, 2 * open.height + 3 * gap, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(0xFF5B7C8D.toInt())
        canvas.drawBitmap(open, gap.toFloat(), gap.toFloat(), null)
        canvas.drawBitmap(locked, gap.toFloat(), (open.height + 2 * gap).toFloat(), null)
        sheet.captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun itShowsThisMonthOnlyAndNothingWhileTheLockIsOn() {
        assertEquals("هنوز تراکنشی نیست", widget().shownText(R.id.message))

        buyTwice()
        val open = widget()
        assertEquals("خرج آذر ۱۴۰۵", open.shownText(R.id.month))
        assertEquals("۱٬۲۷۵٬۰۰۰ تومان", open.shownText(R.id.amount))
        assertNull(open.shownText(R.id.message))

        app.container.settings.setLockEnabled(true)
        val locked = widget()
        assertEquals("«حساب» قفل است", locked.shownText(R.id.message))
        assertEquals("", locked.findViewById<TextView>(R.id.amount).text.toString())
    }

    @Test
    fun leavingTheAppRedrawsIt() {
        val manager = AppWidgetManager.getInstance(app)
        shadowOf(manager).setAllowedToBindAppWidgets(true)
        manager.bindAppWidgetIdIfAllowed(7, ComponentName(app, SpendingWidget::class.java))
        buyTwice(System.currentTimeMillis())

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            assertNull(shadowOf(manager).getViewFor(7))
            scenario.moveToState(Lifecycle.State.CREATED)
            val deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos()
            while (shadowOf(manager).getViewFor(7) == null && System.nanoTime() < deadline) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(20)
            }
            assertEquals("۱٬۲۷۵٬۰۰۰ تومان", shadowOf(manager).getViewFor(7).shownText(R.id.amount))
        }
    }

    @Test
    fun picture() = saveBothStates("21-widget")

    @Test
    @Config(qualifiers = "+night")
    fun pictureInTheDarkTheme() = saveBothStates("22-widget-dark")

    /** Copied to drawable-nodpi/widget_preview.png, which Android shows in its list of widgets. */
    @Test
    fun preview() {
        buyTwice()
        widget().toBitmap().captureRoboImage("build/outputs/roborazzi/widget-preview.png")
    }
}
