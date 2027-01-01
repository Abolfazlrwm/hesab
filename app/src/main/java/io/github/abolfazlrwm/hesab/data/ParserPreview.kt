package io.github.abolfazlrwm.hesab.data

/** A rejected message or a message with several differences contributes only one to [different]. */
data class ParserPreview(
    val examined: Int = 0,
    val different: Int = 0,
    val rejected: Int = 0,
    val kindOrDirectionChanges: Int = 0,
    val amountChanges: Int = 0,
    val feeChanges: Int = 0,
    val balanceChanges: Int = 0,
    val accountChanges: Int = 0,
)

class StoredSmsForPreview(
    val id: Long,
    val sender: String,
    val body: String,
    val timestamp: Long,
    val kind: String,
    val direction: String?,
    val amount: Long?,
    val fee: Long?,
    val balance: Long?,
    val accountKey: String?,
)
