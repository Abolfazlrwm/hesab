package io.github.abolfazlrwm.hesab.sms

import io.github.abolfazlrwm.banksms.BankSms
import io.github.abolfazlrwm.banksms.Kind
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import io.github.abolfazlrwm.hesab.domain.Categorizer
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import java.security.MessageDigest

// Broadcasts use the service-centre time. Inbox entries use receipt time and may also supply sentAt.
data class RawSms(val sender: String, val body: String, val timestamp: Long, val sentAt: Long? = null)

object SmsIngestor {
    fun toEntity(sms: RawSms, rules: Map<String, Category> = emptyMap()): TransactionEntity? {
        val parsed = BankSms.parse(sms.body, sms.sender) ?: return null
        if (!parsed.senderVerified) return null
        val date = JalaliCalendar.fromEpochMillis(sms.timestamp)
        val bankId = parsed.bank ?: return null
        val category = if (parsed.kind == Kind.TRANSACTION) Categorizer.guess(parsed, sms.body, rules) else Category.OTHER_OUT
        return TransactionEntity(
            smsHash = hash(sms),
            alternateSmsHash = sms.sentAt?.let { hash(sms, it) },
            sender = sms.sender,
            body = sms.body,
            timestamp = sms.timestamp,
            kind = parsed.kind.wire,
            bankId = bankId,
            bankName = parsed.bankName,
            direction = parsed.direction?.wire,
            amount = parsed.amount,
            balance = parsed.balance,
            fee = parsed.fee,
            channel = parsed.channel.wire,
            accountKey = "$bankId:${parsed.account?.last4 ?: "main"}",
            accountLast4 = parsed.account?.last4,
            counterpartyLast4 = parsed.counterparty?.last4,
            category = category.name,
            jalaliYear = date.year,
            jalaliMonth = date.month,
            jalaliDay = date.day,
        )
    }

    fun hash(sms: RawSms, timestamp: Long = sms.timestamp): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${sms.sender}\n${sms.body}\n$timestamp".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
