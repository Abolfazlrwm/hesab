package io.github.abolfazlrwm.hesab.sms

import io.github.abolfazlrwm.banksms.AccountRef
import io.github.abolfazlrwm.banksms.BankSms
import io.github.abolfazlrwm.banksms.Channel
import io.github.abolfazlrwm.banksms.Direction
import io.github.abolfazlrwm.banksms.Kind
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import io.github.abolfazlrwm.hesab.domain.Categorizer
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.boxMove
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
        val row = TransactionEntity(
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
        return readBoxMove(row)
    }

    /** Money in a Blu box still belongs to the user. A category chosen for the wrong direction is dropped. */
    internal fun readBoxMove(row: TransactionEntity): TransactionEntity {
        val direction = boxMove(row.bankId, row.body)
        if (direction == null || !row.isTransaction) return row
        if (row.categoryEdited && row.direction == direction.wire) return row
        val category = if (direction == Direction.IN) Category.OWN_TRANSFER_IN else Category.OWN_TRANSFER_OUT
        return row.copy(
            direction = direction.wire,
            channel = Channel.TRANSFER.wire,
            category = category.name,
            categoryEdited = false,
        )
    }

    /** The row only has the last four digits. Its message may print the whole number. */
    fun counterpartyAccount(row: TransactionEntity): AccountRef? {
        if (row.counterpartyLast4 == null) return null
        return BankSms.parse(row.body, row.sender)?.counterparty
    }

    // Before bank-sms-ir 0.3.2 the balance could lose its minus sign. No other change is safe to infer.
    internal fun correctedOverdraft(row: TransactionEntity): Long? {
        val previous = row.balance ?: return null
        if (previous <= 0 || row.bankId == null) return null
        if (row.body.none { it == '\u2212' || it.category == CharCategory.DASH_PUNCTUATION }) return null

        val parsed = BankSms.parse(row.body, row.sender) ?: return null
        if (!parsed.senderVerified || parsed.bank != row.bankId || parsed.kind.wire != row.kind) return null
        if (parsed.account?.last4 != row.accountLast4 || parsed.direction?.wire != row.direction) return null
        if (parsed.amount != row.amount) return null
        return parsed.balance?.takeIf { it == -previous }
    }

    fun hash(sms: RawSms, timestamp: Long = sms.timestamp): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${sms.sender}\n${sms.body}\n$timestamp".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
