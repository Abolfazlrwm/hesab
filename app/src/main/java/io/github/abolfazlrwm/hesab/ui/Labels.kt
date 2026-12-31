package io.github.abolfazlrwm.hesab.ui

import io.github.abolfazlrwm.banksms.AccountKind
import io.github.abolfazlrwm.banksms.AccountRef
import io.github.abolfazlrwm.hesab.domain.toPersianDigits

/** Persian labels for the parser's channel ids. */
fun channelFa(channel: String): String = when (channel) {
    "fee" -> "کارمزد"
    "refund" -> "برگشت / ابطال"
    "interest" -> "سود"
    "atm" -> "خودپرداز"
    "pos" -> "خرید با کارت"
    "satna" -> "ساتنا"
    "paya" -> "پایا"
    "card_to_card" -> "کارت به کارت"
    "transfer" -> "انتقال"
    else -> "نامشخص"
}

/** Keeps a number or sender ID in its own order inside Persian text. */
fun leftToRight(text: String): String = "\u2066$text\u2069"

fun maskedNumber(last4: String): String = leftToRight("…" + last4.toPersianDigits())

fun accountFa(account: AccountRef): String =
    (if (account.kind == AccountKind.CARD) "کارت " else "حساب ") + maskedNumber(account.last4)
