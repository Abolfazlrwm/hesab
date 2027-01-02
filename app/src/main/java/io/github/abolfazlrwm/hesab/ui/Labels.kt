package io.github.abolfazlrwm.hesab.ui

import io.github.abolfazlrwm.banksms.AccountKind
import io.github.abolfazlrwm.banksms.AccountRef
import io.github.abolfazlrwm.hesab.domain.BudgetProgress
import io.github.abolfazlrwm.hesab.domain.Comparison
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.formatTomanShort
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

/**
 * Keeps a number or sender ID in its own order inside Persian text. With isolates instead of marks,
 * Android 8 measures a short number narrower than it draws it and breaks it into two lines.
 */
fun leftToRight(text: String): String = "\u200E$text\u200E"

fun maskedNumber(last4: String): String = leftToRight("…" + last4.toPersianDigits())

fun accountFa(account: AccountRef): String =
    (if (account.kind == AccountKind.CARD) "کارت " else "حساب ") + maskedNumber(account.last4)

fun budgetFa(budget: BudgetProgress): String {
    val limit = formatTomanShort(budget.limit)
    val left = budget.limit - budget.spent
    return when {
        left > 0 -> "${formatTomanShort(left)} از سقف $limit مانده"
        left == 0L -> "به سقف $limit رسیده"
        else -> "${formatTomanShort(-left)} بیشتر از سقف $limit"
    }
}

/** What to expect of a budget that will only hold until some day this month. */
fun budgetWarningFa(budget: BudgetProgress): String =
    "تا آخر ماه احتمالاً ${formatTomanShort(budget.expected - budget.limit)} از سقف رد می‌شود"

/** «۱٫۴ میلیون تومان کمتر از همین موقع در آبان» */
fun comparisonFa(comparison: Comparison): String {
    val difference = comparison.total - comparison.totalBefore
    val before = if (comparison.until == null) comparison.before.name else "همین موقع در ${comparison.before.name}"
    return when {
        difference > 0 -> "${formatTomanShort(difference)} بیشتر از $before"
        difference < 0 -> "${formatTomanShort(-difference)} کمتر از $before"
        else -> "به اندازهٔ $before"
    }
}

/** «تا آخر آذر حدود ۸٫۸ میلیون تومان» */
fun expectedFa(month: JalaliMonth, expected: Long): String = "تا آخر ${month.name} حدود ${formatTomanShort(expected)}"

/** What the month is compared with: «تا ۱۷ آبان ۸ میلیون تومان خرج شده بود.» */
fun comparedWithFa(comparison: Comparison, isIncome: Boolean = false): String {
    val month = comparison.before.name
    val noun = if (isIncome) "واریز" else "خرج"
    val recorded = if (comparison.totalBefore == 0L) "${noun}ی ثبت نشده" else "${formatTomanShort(comparison.totalBefore)} $noun شده"
    return if (comparison.until == null) {
        "در $month $recorded بود."
    } else {
        "تا ${comparison.until.toString().toPersianDigits()} $month $recorded بود."
    }
}
