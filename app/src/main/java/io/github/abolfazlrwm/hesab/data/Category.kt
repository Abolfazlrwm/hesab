package io.github.abolfazlrwm.hesab.data

/** Spending and income categories. Stored by [name]; never rename an entry. */
enum class Category(val fa: String, val emoji: String, val isIncome: Boolean) {
    PURCHASE("خرید با کارت", "🛒", false),
    FOOD("خوراک و رستوران", "🍽️", false),
    TRANSPORT("حمل‌ونقل", "🚕", false),
    HOUSING("مسکن و اجاره", "🏠", false),
    BILLS("قبض و اقساط", "🧾", false),
    HEALTH("سلامت", "💊", false),
    EDUCATION("آموزش", "📚", false),
    ENTERTAINMENT("تفریح", "🎬", false),
    CASH("برداشت نقدی", "🏧", false),
    TRANSFER_OUT("انتقال به دیگران", "↗️", false),
    FEES("کارمزد", "💸", false),
    OTHER_OUT("سایر هزینه‌ها", "📦", false),
    SALARY("حقوق", "💼", true),
    INTEREST("سود سپرده", "📈", true),
    TRANSFER_IN("واریز دیگران", "↙️", true),
    REFUND("برگشت وجه", "↩️", true),
    OTHER_IN("سایر درآمدها", "💰", true),
    ;

    companion object {
        fun fromName(name: String): Category = entries.firstOrNull { it.name == name } ?: OTHER_OUT
        fun forDirection(income: Boolean): List<Category> = entries.filter { it.isIncome == income }
    }
}
