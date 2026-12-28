package kz.mybudget.ui.theme

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

// Негізгі финтех палитрасы (11-дәріс: Material 3 ColorScheme)
val Teal700 = Color(0xFF0A7563)
val Teal200 = Color(0xFF34D399)
val TealContainer = Color(0xFFD2F4EA)
val TealContainerDark = Color(0xFF0A473C)
val Amber600 = Color(0xFFD97706)

val IncomeGreen = Color(0xFF15803D)
val IncomeGreenDark = Color(0xFF4ADE80)
val ExpenseRed = Color(0xFFDC2626)
val ExpenseRedDark = Color(0xFFF87171)

private val LightColors = lightColorScheme(
    primary = Teal700,
    onPrimary = Color.White,
    primaryContainer = TealContainer,
    onPrimaryContainer = Color(0xFF023027),
    secondary = Amber600,
    secondaryContainer = Color(0xFFFFF3DC),
    onSecondaryContainer = Color(0xFF3E2400),
    background = Color(0xFFF3F6F5),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE7EFEC),
    onSurface = Color(0xFF101B18),
    onSurfaceVariant = Color(0xFF5A6B66),
    surfaceTint = Teal700,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF0F5F3),
    surfaceContainer = Color(0xFFEAF1EE),
    surfaceContainerHigh = Color(0xFFE4EDE9),
    surfaceContainerHighest = Color(0xFFDEE8E4),
    outline = Color(0xFFB8C7C2),
    outlineVariant = Color(0xFFDCE5E2),
    inverseSurface = Color(0xFF2B3230),
    inverseOnSurface = Color(0xFFECF2EF),
    inversePrimary = Teal200
)

private val DarkColors = darkColorScheme(
    primary = Teal200,
    onPrimary = Color(0xFF003828),
    primaryContainer = TealContainerDark,
    onPrimaryContainer = Color(0xFFB8F5E3),
    secondary = Color(0xFFFBBF24),
    secondaryContainer = Color(0xFF3F2E0E),
    onSecondaryContainer = Color(0xFFFFEBC2),
    background = Color(0xFF0B1210),
    surface = Color(0xFF131E1B),
    surfaceVariant = Color(0xFF1D2C28),
    onSurface = Color(0xFFE6F0ED),
    onSurfaceVariant = Color(0xFF9EB3AC),
    surfaceTint = Teal200,
    surfaceContainerLowest = Color(0xFF0B0F0E),
    surfaceContainerLow = Color(0xFF15201D),
    surfaceContainer = Color(0xFF192622),
    surfaceContainerHigh = Color(0xFF21302C),
    surfaceContainerHighest = Color(0xFF2A3B36),
    outline = Color(0xFF394D46),
    outlineVariant = Color(0xFF23352F),
    inverseSurface = Color(0xFFE2EAE7),
    inverseOnSurface = Color(0xFF2B3230),
    inversePrimary = Teal700
)

/** Кіріс/шығыс және қазақша финтех градиентіне арналған қосымша түстер. */
@Immutable
data class MoneyColors(
    val income: Color,
    val expense: Color,
    val incomeContainer: Color = Color(0xFFDCFCE7),
    val expenseContainer: Color = Color(0xFFFEE2E2),
    val heroStart: Color = Color(0xFF04434A),
    val heroMid: Color = Color(0xFF0B7268),
    val heroEnd: Color = Color(0xFF149E8B),
    val cardSurface: Color = Color.White,
    val kazakhGold: Color = Color(0xFFF5C542),
    val kazakhGoldContainer: Color = Color(0xFFFFF8E1)
) {
    val heroBrush: Brush
        get() = Brush.linearGradient(colors = listOf(heroStart, heroMid, heroEnd))
}

private val LightMoneyColors = MoneyColors(
    income = IncomeGreen,
    expense = ExpenseRed,
    incomeContainer = Color(0xFFDCFCE7),
    expenseContainer = Color(0xFFFEE2E2),
    heroStart = Color(0xFF04434A),
    heroMid = Color(0xFF0B7268),
    heroEnd = Color(0xFF149E8B),
    cardSurface = Color(0xFFFFFFFF),
    kazakhGold = Color(0xFFD99B16),
    kazakhGoldContainer = Color(0xFFFFF8E1)
)

private val DarkMoneyColors = MoneyColors(
    income = IncomeGreenDark,
    expense = ExpenseRedDark,
    incomeContainer = Color(0xFF0C3820),
    expenseContainer = Color(0xFF42181A),
    heroStart = Color(0xFF042D32),
    heroMid = Color(0xFF0A5750),
    heroEnd = Color(0xFF0E7C6C),
    cardSurface = Color(0xFF131E1B),
    kazakhGold = Color(0xFFF5C542),
    kazakhGoldContainer = Color(0xFF2B2410)
)

val LocalMoneyColors = staticCompositionLocalOf { LightMoneyColors }

@Composable
fun MyBudgetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val moneyColors = if (darkTheme) DarkMoneyColors else LightMoneyColors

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
        Surface(color = MaterialTheme.colorScheme.background) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(money.heroBrush)
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "My Budget kz",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(text = "+250 000 ₸", color = Color(0xFF6EE7B7), fontWeight = FontWeight.SemiBold)
                        Text(text = "-90 000 ₸", color = Color(0xFFFCA5A5), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
