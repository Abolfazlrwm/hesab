package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.banksms.AccountRef
import io.github.abolfazlrwm.banksms.Channel
import io.github.abolfazlrwm.banksms.Direction
import io.github.abolfazlrwm.banksms.ParsedSms
import io.github.abolfazlrwm.hesab.data.Category

/**
 * Guesses a category from what the bank said. A remembered user decision for the same
 * counterparty always wins (see [ruleKeys]).
 */
object Categorizer {
    private val BILL_WORDS = Regex("قبض|قسط|تسهیلات|وام|اقساط")
    private val SALARY_WORDS = Regex("حقوق|دستمزد|مزایا")
    private val RENT_WORDS = Regex("اجاره|رهن")

    /**
     * Keys of the rules that cover a transfer, strongest first. New rules use the whole number the bank printed.
     * Rules saved up to 0.3.0 only had the last four digits and still apply until the user replaces them.
     */
    fun ruleKeys(direction: String?, counterparty: AccountRef?): List<String> {
        if (direction == null || counterparty == null) return emptyList()
        return listOf(
            "cp:$direction:${counterparty.kind.wire}:${counterparty.number}",
            "cp:$direction:${counterparty.last4}",
        )
    }

    fun guess(parsed: ParsedSms, body: String, rules: Map<String, Category> = emptyMap()): Category {
        ruleKeys(parsed.direction?.wire, parsed.counterparty).firstNotNullOfOrNull { rules[it] }?.let { return it }
        if (parsed.direction == Direction.IN) {
            return when {
                parsed.channel == Channel.INTEREST -> Category.INTEREST
                parsed.channel == Channel.REFUND -> Category.REFUND
                SALARY_WORDS.containsMatchIn(body) -> Category.SALARY
                parsed.channel in setOf(Channel.TRANSFER, Channel.PAYA, Channel.SATNA, Channel.CARD_TO_CARD) ->
                    Category.TRANSFER_IN
                else -> Category.OTHER_IN
            }
        }
        return when {
            parsed.channel == Channel.FEE -> Category.FEES
            BILL_WORDS.containsMatchIn(body) -> Category.BILLS
            RENT_WORDS.containsMatchIn(body) -> Category.HOUSING
            parsed.channel == Channel.ATM -> Category.CASH
            parsed.channel == Channel.POS -> Category.PURCHASE
            parsed.channel in setOf(Channel.TRANSFER, Channel.PAYA, Channel.SATNA, Channel.CARD_TO_CARD) ->
                Category.TRANSFER_OUT
            else -> Category.OTHER_OUT
        }
    }
}
