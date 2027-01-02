package io.github.abolfazlrwm.hesab.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import io.github.abolfazlrwm.hesab.AppContainer
import io.github.abolfazlrwm.hesab.HesabApp
import io.github.abolfazlrwm.hesab.R
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.formatToman
import io.github.abolfazlrwm.hesab.domain.hideAmounts
import io.github.abolfazlrwm.hesab.entryIntent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// Three cells on most phones. In a narrower widget the button would leave too little room for the amount.
private const val WIDTH_WITH_BUTTON = 180

/** What the user has spent this Jalali month, on the home screen. */
class SpendingWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        val container = (context.applicationContext as HesabApp).container
        scope.launch {
            try {
                for (id in ids) {
                    val width = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
                    manager.updateAppWidget(id, spendingViews(context, container, withButton = width >= WIDTH_WITH_BUTTON))
                }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        onUpdate(context, manager, intArrayOf(id))

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** Whether the home screen app can put a widget in place when an app asks for it. */
        fun canBeAdded(context: Context): Boolean =
            AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true

        fun add(context: Context) {
            val widget = ComponentName(context, SpendingWidget::class.java)
            AppWidgetManager.getInstance(context).requestPinAppWidget(widget, null, null)
        }

        /** Draws the widget again wherever it is on the home screen. */
        fun update(context: Context) {
            val widget = ComponentName(context, SpendingWidget::class.java)
            // Some devices don't support widgets and have no manager.
            val ids = AppWidgetManager.getInstance(context)?.getAppWidgetIds(widget) ?: return
            if (ids.isEmpty()) return
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .setComponent(widget)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            context.sendBroadcast(intent)
        }
    }
}

internal suspend fun spendingViews(
    context: Context,
    container: AppContainer,
    withButton: Boolean,
    month: JalaliMonth = JalaliCalendar.currentMonth(),
): RemoteViews {
    val message = when {
        container.settings.isLockEnabled.value -> "قفل است"
        container.repository.count() == 0 -> "هنوز تراکنشی نیست"
        else -> null
    }
    val amount = if (message == null) formatToman(container.repository.observeSummary(month).first().expense) else ""
    val app = context.packageManager.getLaunchIntentForPackage(context.packageName)
    return RemoteViews(context.packageName, R.layout.spending_widget).apply {
        setTextViewText(R.id.month, "خرج ${month.format()}")
        setTextViewText(R.id.amount, if (container.settings.areAmountsHidden.value) hideAmounts(amount) else amount)
        setTextViewText(R.id.message, message)
        setViewVisibility(R.id.amount, if (message == null) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.message, if (message == null) View.GONE else View.VISIBLE)
        setViewVisibility(R.id.add, if (withButton) View.VISIBLE else View.GONE)
        setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(context, 0, app, PendingIntent.FLAG_IMMUTABLE))
        val addEntry = PendingIntent.getActivity(context, 0, entryIntent(context), PendingIntent.FLAG_IMMUTABLE)
        setOnClickPendingIntent(R.id.add, addEntry)
    }
}
