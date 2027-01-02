package io.github.abolfazlrwm.hesab.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import io.github.abolfazlrwm.hesab.domain.hideAmounts

/** Whether the amounts are hidden from whoever else can see the screen. */
class AmountPrivacy(val isOn: Boolean, val toggle: () -> Unit)

val LocalAmountPrivacy = compositionLocalOf { AmountPrivacy(isOn = false, toggle = {}) }

/** A text that is shown without its amounts while they are hidden. */
@Composable
@ReadOnlyComposable
fun hideable(text: String): String = if (LocalAmountPrivacy.current.isOn) hideAmounts(text) else text

@Composable
fun HideAmountsButton() {
    val privacy = LocalAmountPrivacy.current
    IconButton(onClick = privacy.toggle) {
        if (privacy.isOn) {
            Icon(Icons.Outlined.VisibilityOff, contentDescription = "نمایش مبلغ‌ها")
        } else {
            Icon(Icons.Outlined.Visibility, contentDescription = "پنهان کردن مبلغ‌ها")
        }
    }
}
