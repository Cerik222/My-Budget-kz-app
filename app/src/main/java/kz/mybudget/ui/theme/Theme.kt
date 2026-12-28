package kz.mybudget.ui.theme

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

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
    secondaryContainer = Color(0xFFFFEBC2),
    onSecondaryContainer = Color(0xFF2B1B00),
    background = Color(0xFFF7F9F8),
    surface = Color(0xFFF7F9F8),
    surfaceVariant = Color(0xFFE3EBE8),
    onSurface = Color(0xFF171D1B),
    onSurfaceVariant = Color(0xFF434E4B),
    // Карточка мен төменгі мәзір осы түстерді алады. Берілмесе, Material 3 әдепкі күлгін реңін қояды.
    surfaceTint = Teal700,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF0F5F3),
    surfaceContainer = Color(0xFFEAF1EE),
    surfaceContainerHigh = Color(0xFFE4EDE9),
    surfaceContainerHighest = Color(0xFFDEE8E4),
    outline = Color(0xFF6F7B77),
    outlineVariant = Color(0xFFBFCAC6),
    inverseSurface = Color(0xFF2B3230),
    inverseOnSurface = Color(0xFFECF2EF),
    inversePrimary = Teal200
)

private val DarkColors = darkColorScheme(
    primary = Teal200,
    onPrimary = Color(0xFF00382F),
    primaryContainer = TealContainerDark,
    onPrimaryContainer = TealContainer,
    secondary = Color(0xFFF5C26B),
    secondaryContainer = Color(0xFF423110),
    onSecondaryContainer = Color(0xFFFFEBC2),
    background = Color(0xFF101413),
    surface = Color(0xFF101413),
    surfaceVariant = Color(0xFF222B28),
    onSurface = Color(0xFFE2EAE7),
    onSurfaceVariant = Color(0xFFB5C4BF),
    surfaceTint = Teal200,
    surfaceContainerLowest = Color(0xFF0B0F0E),
    surfaceContainerLow = Color(0xFF181D1C),
    surfaceContainer = Color(0xFF1C2220),
    surfaceContainerHigh = Color(0xFF262D2A),
    surfaceContainerHighest = Color(0xFF313835),
    outline = Color(0xFF89938F),
    outlineVariant = Color(0xFF3F4946),
    inverseSurface = Color(0xFFE2EAE7),
    inverseOnSurface = Color(0xFF2B3230),
    inversePrimary = Teal700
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

/** 11-дәріс: жарық және қараңғы тақырыпты тексеруге арналған @Preview. */
@Preview(name = "Theme Light", showBackground = true)
@Preview(name = "Theme Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MyBudgetThemePreview() {
    MyBudgetTheme {
        val money = LocalMoneyColors.current
        Surface {
            Card(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "My Budget kz",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(text = "+250 000 ₸", color = money.income, fontWeight = FontWeight.SemiBold)
                        Text(text = "-90 000 ₸", color = money.expense, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
