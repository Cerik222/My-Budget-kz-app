package kz.mybudget.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val Teal700 = Color(0xFF0F7B6C)
val Teal200 = Color(0xFF7FD6C6)
val TealContainer = Color(0xFFCFF2EA)
val TealContainerDark = Color(0xFF0A4F46)
val Amber600 = Color(0xFFB7791F)

val IncomeGreen = Color(0xFF2E7D32)
val IncomeGreenDark = Color(0xFF81C784)
val ExpenseRed = Color(0xFFC62828)
val ExpenseRedDark = Color(0xFFEF9A9A)

private val LightColors = lightColorScheme(
    primary = Teal700,
    onPrimary = Color.White,
    primaryContainer = TealContainer,
    onPrimaryContainer = Color(0xFF00201C),
    secondary = Amber600,
    background = Color(0xFFF7F9F8),
    surface = Color(0xFFF7F9F8)
)

private val DarkColors = darkColorScheme(
    primary = Teal200,
    onPrimary = Color(0xFF00382F),
    primaryContainer = TealContainerDark,
    onPrimaryContainer = TealContainer,
    secondary = Color(0xFFF5C26B),
    background = Color(0xFF101413),
    surface = Color(0xFF101413)
)

@Immutable
data class MoneyColors(val income: Color, val expense: Color)

val LocalMoneyColors = staticCompositionLocalOf { MoneyColors(IncomeGreen, ExpenseRed) }

@Composable
fun MyBudgetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val moneyColors = if (darkTheme) MoneyColors(IncomeGreenDark, ExpenseRedDark)
    else MoneyColors(IncomeGreen, ExpenseRed)

    CompositionLocalProvider(LocalMoneyColors provides moneyColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            content = content
        )
    }
}
