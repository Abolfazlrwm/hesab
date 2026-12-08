package io.github.abolfazlrwm.hesab.sms

import android.content.Context
import android.provider.Telephony

/** Reads the existing SMS inbox (requires READ_SMS). */
object SmsReader {
    fun readInbox(context: Context, sinceMillis: Long = 0L): List<RawSms> {
        val projection = arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE)
        val messages = mutableListOf<RawSms>()
        context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            projection,
            "${Telephony.Sms.DATE} >= ?",
            arrayOf(sinceMillis.toString()),
            "${Telephony.Sms.DATE} ASC",
        )?.use { cursor ->
            val address = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val body = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val date = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
            while (cursor.moveToNext()) {
                val sender = cursor.getString(address) ?: continue
                val text = cursor.getString(body) ?: continue
                messages += RawSms(sender, text, cursor.getLong(date))
            }
        }
        return messages
    }
}
