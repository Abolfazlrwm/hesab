package io.github.abolfazlrwm.hesab.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import io.github.abolfazlrwm.hesab.R

val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

internal class MoneyColors(val income: Color, val expense: Color, val warning: Color)

internal val DarkMoneyColors =
    MoneyColors(income = Color(0xFF10B981), expense = Color(0xFFEF4444), warning = Color(0xFFF59E0B))
internal val LightMoneyColors =
    MoneyColors(income = Color(0xFF047857), expense = Color(0xFFDC2626), warning = Color(0xFFB45309))

private val LocalMoneyColors = staticCompositionLocalOf { DarkMoneyColors }

val IncomeGreen: Color
    @Composable @ReadOnlyComposable
    get() = LocalMoneyColors.current.income

val ExpenseRed: Color
    @Composable @ReadOnlyComposable
    get() = LocalMoneyColors.current.expense

val WarningAmber: Color
    @Composable @ReadOnlyComposable
    get() = LocalMoneyColors.current.warning

internal val DarkColors = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF115E59),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFF7DD3FC),
    secondaryContainer = Color(0xFF134E4A),
    onSecondaryContainer = Color(0xFFCCFBF1),
    background = Color(0xFF0B1120),
    onBackground = Color(0xFFE5E9F2),
    surface = Color(0xFF0B1120),
    onSurface = Color(0xFFE5E9F2),
    surfaceVariant = Color(0xFF16213A),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainer = Color(0xFF111A2E),
    surfaceContainerHigh = Color(0xFF16213A),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF24314F),
)

internal val LightColors = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF042F2E),
    secondary = Color(0xFF0369A1),
    secondaryContainer = Color(0xFF99F6E4),
    onSecondaryContainer = Color(0xFF134E4A),
    background = Color(0xFFF8FAFC),
    surface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFFE2E8F0),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF1F5F9),
)

private fun Typography.withFont(family: FontFamily): Typography {
    fun TextStyle.f() = copy(fontFamily = family)
    return copy(
        displayLarge = displayLarge.f(), displayMedium = displayMedium.f(), displaySmall = displaySmall.f(),
        headlineLarge = headlineLarge.f(), headlineMedium = headlineMedium.f(), headlineSmall = headlineSmall.f(),
        titleLarge = titleLarge.f(), titleMedium = titleMedium.f(), titleSmall = titleSmall.f(),
        bodyLarge = bodyLarge.f(), bodyMedium = bodyMedium.f(), bodySmall = bodySmall.f(),
        labelLarge = labelLarge.f(), labelMedium = labelMedium.f(), labelSmall = labelSmall.f(),
    )
}

/** Material 3 theme, Vazirmatn everywhere and right-to-left regardless of the device language. */
@Composable
fun HesabTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography().withFont(Vazirmatn),
    ) {
        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl,
            LocalMoneyColors provides if (darkTheme) DarkMoneyColors else LightMoneyColors,
            content = content,
        )
    }
}
