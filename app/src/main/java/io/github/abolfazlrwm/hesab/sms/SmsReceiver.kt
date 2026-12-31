package io.github.abolfazlrwm.hesab.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import io.github.abolfazlrwm.hesab.HesabApp
import io.github.abolfazlrwm.hesab.widget.SpendingWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Ingests bank SMS the moment they arrive. Multipart messages are joined per sender. */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val messages = parts
            .filterNotNull()
            .groupBy { it.originatingAddress.orEmpty() }
            .filterKeys { it.isNotEmpty() }
            .map { (sender, pieces) ->
                RawSms(sender, pieces.joinToString("") { it.messageBody.orEmpty() }, pieces.first().timestampMillis)
            }
        if (messages.isEmpty()) return
        val pending = goAsync()
        val container = (context.applicationContext as HesabApp).container
        scope.launch {
            try {
                container.repository.ingest(messages)
                SpendingWidget.update(context)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
