package io.github.abolfazlrwm.hesab.sms

import android.content.Context
import android.database.Cursor
import android.provider.Telephony

object SmsReader {
    fun readInbox(context: Context): List<RawSms> {
        val cursor = context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.DATE_SENT),
            null,
            null,
            "${Telephony.Sms.DATE} ASC",
        )
        // Without a cursor the provider didn't answer at all. An empty inbox still returns one.
        return checkNotNull(cursor) { "No answer from the SMS provider" }.use(::readMessages)
    }

    internal fun readMessages(cursor: Cursor): List<RawSms> = buildList {
        val address = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
        val body = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
        val date = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
        val sent = cursor.getColumnIndex(Telephony.Sms.DATE_SENT)
        while (cursor.moveToNext()) {
            val sender = cursor.getString(address) ?: continue
            val text = cursor.getString(body) ?: continue
            val sentAt = if (sent >= 0 && !cursor.isNull(sent)) cursor.getLong(sent).takeIf { it > 0 } else null
            add(RawSms(sender, text, cursor.getLong(date), sentAt))
        }
    }
}
