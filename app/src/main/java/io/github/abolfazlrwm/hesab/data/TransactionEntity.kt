package io.github.abolfazlrwm.hesab.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.abolfazlrwm.banksms.AccountRef
import io.github.abolfazlrwm.hesab.domain.JalaliDate
import kotlinx.serialization.Serializable

/** The channels of entries typed in by the user. The parser never returns them. */
const val CASH_CHANNEL = "cash"
const val CARD_CHANNEL = "card"

/** Amounts are in rials. The original message lets us recheck parser output without reading the inbox again. */
@Serializable
@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["smsHash"], unique = true),
        Index("alternateSmsHash"),
        Index("timestamp"),
        Index("jalaliYear", "jalaliMonth"),
    ],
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
    // An empty note or the original category can also be an explicit user choice.
    @ColumnInfo(defaultValue = "0") val noteEdited: Boolean = false,
    @ColumnInfo(defaultValue = "0") val categoryEdited: Boolean = false,
    // An inbox row can link the service-centre time to the phone's receipt time.
    val alternateSmsHash: String? = null,
    // For cash: a hash of the withdrawal the money came from.
    val paidFrom: String? = null,
) {
    val isIncome: Boolean get() = direction == "in"
    val isTransaction: Boolean get() = kind == "transaction"
    val isSpending: Boolean get() = isTransaction && !isIncome && !categoryEnum.isOwnTransfer

    /** Typed in by the user, so there is no message behind it. */
    val isManual: Boolean get() = paymentMethod != null
    val paymentMethod: PaymentMethod? get() = PaymentMethod.entries.find { it.channel == channel }
    val categoryEnum: Category get() = Category.fromName(category)
    val date: JalaliDate get() = JalaliDate(jalaliYear, jalaliMonth, jalaliDay)

    /** The bank, or how the user paid. */
    val sourceFa: String? get() = paymentMethod?.fa ?: bankName
}

/** A user decision remembered for future messages, e.g. counterparty card ...1234 → RENT. */
@Serializable
@Entity(tableName = "category_rules")
data class CategoryRule(
    @PrimaryKey val key: String,
    val category: String,
)

/** The most to spend on a category in a Jalali month, in rials. The same limit applies to every month. */
@Serializable
@Entity(tableName = "budgets")
data class Budget(
    @PrimaryKey val category: String,
    val amount: Long,
)

/** The other side of a transfer, as the bank printed it. */
data class Counterparty(
    val account: AccountRef,
    /** Other entries with the same counterparty and direction. */
    val otherRows: Int,
    /** The category the user chose for all of its transfers. */
    val remembered: Category?,
)

data class TransactionDetail(
    val row: TransactionEntity,
    val counterparty: Counterparty? = null,
    /** The entry in the user's other account, for a transfer between the two. */
    val matchedWith: TransactionEntity? = null,
    /** What the user has recorded of the cash from this withdrawal. */
    val paidWithIt: List<TransactionEntity> = emptyList(),
    /** The withdrawal this cash came from. */
    val withdrawal: TransactionEntity? = null,
)

/** The sum of the cash entries that belong to one withdrawal. */
data class RecordedCash(val paidFrom: String, val amount: Long)

/** Latest known balance of one account. */
data class AccountBalance(
    val accountKey: String,
    val bankName: String,
    val last4: String?,
    val balance: Long,
    val updatedAt: Long,
)
