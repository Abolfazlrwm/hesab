package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.banksms.Channel
import io.github.abolfazlrwm.banksms.Direction
import io.github.abolfazlrwm.banksms.ParsedSms
import io.github.abolfazlrwm.hesab.data.Category

/**
 * Guesses a category from what the bank said. A remembered user decision for the same
 * counterparty always wins (see [ruleKey]).
 */
object Categorizer {
    private val BILL_WORDS = Regex("قبض|قسط|تسهیلات|وام|اقساط")
    private val SALARY_WORDS = Regex("حقوق|دستمزد|مزایا")
    private val RENT_WORDS = Regex("اجاره|رهن")

    fun ruleKey(direction: String, counterpartyLast4: String): String = "cp:$direction:$counterpartyLast4"

    fun guess(parsed: ParsedSms, body: String, rules: Map<String, Category> = emptyMap()): Category {
        val income = parsed.direction == Direction.IN
        val counterparty = parsed.counterparty?.last4
        if (counterparty != null && parsed.direction != null) {
            rules[ruleKey(parsed.direction!!.wire, counterparty)]?.let { return it }
        }
        if (income) {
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
