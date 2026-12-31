package io.github.abolfazlrwm.hesab.domain

import io.github.abolfazlrwm.banksms.Direction

private val INTO_BOX = Regex("""از\s+حساب(\s+شما)?\s+(در|به)\s+با[کك]س""")
private val OUT_OF_BOX = Regex("""از\s+با[کك]س[^\n]*\sبه\s+حساب""")

/**
 * Blu keeps money that is set aside in boxes. A move into one says «از حساب در باکس … نشست», which reads like a
 * deposit although the money left the account. Returns the direction seen from the account, or null if the
 * message is about something else.
 */
fun boxMove(bankId: String?, body: String): Direction? = when {
    bankId != "BLU" -> null
    INTO_BOX.containsMatchIn(body) -> Direction.OUT
    OUT_OF_BOX.containsMatchIn(body) -> Direction.IN
    else -> null
}
