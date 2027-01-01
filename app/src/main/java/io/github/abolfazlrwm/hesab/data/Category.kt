package io.github.abolfazlrwm.hesab.data

/** Spending and income categories. Stored by [name]; never rename an entry. */
enum class Category(val fa: String, val isIncome: Boolean) {
    PURCHASE("خرید با کارت", false),
    FOOD("خوراک و رستوران", false),
    TRANSPORT("حمل‌ونقل", false),
    HOUSING("مسکن و اجاره", false),
    BILLS("قبض و اقساط", false),
    HEALTH("سلامت", false),
    EDUCATION("آموزش", false),
    ENTERTAINMENT("تفریح", false),
    CASH("برداشت نقدی", false),
    TRANSFER_OUT("انتقال به دیگران", false),
    OWN_TRANSFER_OUT("بین حساب‌های خودم", false),
    FEES("کارمزد", false),
    OTHER_OUT("سایر هزینه‌ها", false),
    SALARY("حقوق", true),
    INTEREST("سود سپرده", true),
    TRANSFER_IN("واریز دیگران", true),
    OWN_TRANSFER_IN("بین حساب‌های خودم", true),
    REFUND("برگشت وجه", true),
    OTHER_IN("سایر درآمدها", true),
    ;

    /** Money that only moved between the user's accounts. It is neither spending nor income. */
    val isOwnTransfer: Boolean get() = this == OWN_TRANSFER_OUT || this == OWN_TRANSFER_IN

    companion object {
        // These say what the bank did with the money.
        private val BANK_ONLY = setOf(
            PURCHASE, CASH, TRANSFER_OUT, OWN_TRANSFER_OUT, FEES, INTEREST, TRANSFER_IN, OWN_TRANSFER_IN,
        )

        fun fromName(name: String): Category = entries.firstOrNull { it.name == name } ?: OTHER_OUT
        fun forDirection(income: Boolean): List<Category> = entries.filter { it.isIncome == income }
        fun forManual(income: Boolean): List<Category> = forDirection(income) - BANK_ONLY
    }
}
