package io.github.abolfazlrwm.hesab.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * One bank message turned into a ledger row. Amounts are in Rial, exactly as banks print them.
 * The original SMS is kept on the device only, so rows can be re-parsed by future parser versions.
 */
@Serializable
@Entity(
    tableName = "transactions",
    indices = [Index(value = ["smsHash"], unique = true), Index("timestamp"), Index("jalaliYear", "jalaliMonth")],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val smsHash: String,
    val sender: String,
    val body: String,
    val timestamp: Long,
    /** "transaction" or "balance" (balance notices update account balances but are not spending). */
    val kind: String,
    val bankId: String?,
    val bankName: String?,
    /** "in" or "out"; null for balance notices. */
    val direction: String?,
    val amount: Long?,
    val balance: Long?,
    val fee: Long?,
    val channel: String,
    /** Stable key of the account this row belongs to, e.g. "MELLAT:2917". */
    val accountKey: String?,
    val accountLast4: String?,
    val counterpartyLast4: String?,
    val category: String,
    val note: String = "",
    val jalaliYear: Int,
    val jalaliMonth: Int,
    val jalaliDay: Int,
) {
    val isIncome: Boolean get() = direction == "in"
    val isTransaction: Boolean get() = kind == "transaction"
    val categoryEnum: Category get() = Category.fromName(category)
}

/** A user decision remembered for future messages, e.g. counterparty card ...1234 → RENT. */
@Serializable
@Entity(tableName = "category_rules")
data class CategoryRule(
    @PrimaryKey val key: String,
    val category: String,
)

/** Latest known balance of one account. */
data class AccountBalance(
    val accountKey: String,
    val bankName: String,
    val last4: String?,
    val balance: Long,
    val updatedAt: Long,
)
