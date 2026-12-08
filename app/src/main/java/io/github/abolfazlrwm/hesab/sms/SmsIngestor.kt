package io.github.abolfazlrwm.hesab.sms

import io.github.abolfazlrwm.banksms.BankSms
import io.github.abolfazlrwm.banksms.Kind
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.CategoryRuleDao
import io.github.abolfazlrwm.hesab.data.TransactionDao
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import io.github.abolfazlrwm.hesab.domain.Categorizer
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import java.security.MessageDigest

/** An SMS as read from the inbox or a broadcast. */
data class RawSms(val sender: String, val body: String, val timestamp: Long)

/** Turns raw SMS into ledger rows. Only messages from verified bank senders are accepted. */
class SmsIngestor(private val transactions: TransactionDao, private val rules: CategoryRuleDao) {

    /** Parses and stores [messages]; returns how many new rows were added. */
    suspend fun ingest(messages: List<RawSms>): Int {
        if (messages.isEmpty()) return 0
        val ruleMap = rules.getAll().associate { it.key to Category.fromName(it.category) }
        val rows = messages.mapNotNull { toEntity(it, ruleMap) }
        if (rows.isEmpty()) return 0
        return transactions.insertAll(rows).count { it != -1L }
    }

    companion object {
        /** Pure mapping, unit-tested without Android. */
        fun toEntity(sms: RawSms, rules: Map<String, Category> = emptyMap()): TransactionEntity? {
            val parsed = BankSms.parse(sms.body, sms.sender) ?: return null
            if (!parsed.senderVerified) return null
            val date = JalaliCalendar.fromEpochMillis(sms.timestamp)
            val bankId = parsed.bank ?: return null
            val category = if (parsed.kind == Kind.TRANSACTION) Categorizer.guess(parsed, sms.body, rules) else Category.OTHER_OUT
            return TransactionEntity(
                smsHash = hash(sms),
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

        fun hash(sms: RawSms): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("${sms.sender}\n${sms.body}\n${sms.timestamp}".toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
