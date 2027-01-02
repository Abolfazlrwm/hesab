package io.github.abolfazlrwm.hesab.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    private fun contrast(text: Color, background: Color): Float {
        val (darker, lighter) = listOf(text.luminance(), background.luminance()).sorted()
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    @Test
    fun amountsMeetTheContrastMinimumInBothThemes() {
        for ((scheme, money) in listOf(LightColors to LightMoneyColors, DarkColors to DarkMoneyColors)) {
            for (background in listOf(scheme.background, scheme.surfaceContainer)) {
                for (amount in listOf(money.income, money.expense, money.warning)) {
                    val ratio = contrast(amount, background)
                    assertTrue("$amount on $background is $ratio", ratio >= 4.5f)
                }
            }
        }
    }
}
