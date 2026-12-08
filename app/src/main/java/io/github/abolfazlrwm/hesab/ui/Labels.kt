package io.github.abolfazlrwm.hesab.ui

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
