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

// Жылы крем + орман жасылы + терракота + қазақша алтын палитрасы (11-дәріс)
val Teal700 = Color(0xFF1B6B4D)
val Teal200 = Color(0xFF52C99A)
val TealContainer = Color(0xFFE1F2EA)
val TealContainerDark = Color(0xFF133B2C)
val Amber600 = Color(0xFFD99B16)

val IncomeGreen = Color(0xFF1B6B4D)
val IncomeGreenDark = Color(0xFF52C99A)
val ExpenseRed = Color(0xFFC94A38)
val ExpenseRedDark = Color(0xFFF28474)

private val LightColors = lightColorScheme(
    primary = Teal700,
    onPrimary = Color.White,
    primaryContainer = TealContainer,
    onPrimaryContainer = Color(0xFF0E3E2B),
    secondary = ExpenseRed,
    secondaryContainer = Color(0xFFFAF0D7),
    onSecondaryContainer = Color(0xFF3E2908),
    background = Color(0xFFFAF6EE),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF2ECE0),
    onSurface = Color(0xFF1F1C18),
    onSurfaceVariant = Color(0xFF7B7268),
    surfaceTint = Teal700,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFDFBF6),
    surfaceContainer = Color(0xFFF6F1E7),
    surfaceContainerHigh = Color(0xFFF1EAE0),
    surfaceContainerHighest = Color(0xFFEAE1D3),
    outline = Color(0xFFD6CCBC),
    outlineVariant = Color(0xFFECE4D5),
    inverseSurface = Color(0xFF1F1C18),
    inverseOnSurface = Color(0xFFFAF6EE),
    inversePrimary = Teal200
)

private val DarkColors = darkColorScheme(
    primary = Teal200,
    onPrimary = Color(0xFF082E1F),
    primaryContainer = TealContainerDark,
    onPrimaryContainer = Color(0xFFC6F3DF),
    secondary = Color(0xFFF5C542),
    secondaryContainer = Color(0xFF312814),
    onSecondaryContainer = Color(0xFFFFEDC2),
    background = Color(0xFF14120F),
    surface = Color(0xFF1F1C17),
    surfaceVariant = Color(0xFF2B261F),
    onSurface = Color(0xFFF4EFE6),
    onSurfaceVariant = Color(0xFFAEA497),
    surfaceTint = Teal200,
    surfaceContainerLowest = Color(0xFF100E0C),
    surfaceContainerLow = Color(0xFF1A1713),
    surfaceContainer = Color(0xFF211E18),
    surfaceContainerHigh = Color(0xFF2A261F),
    surfaceContainerHighest = Color(0xFF342F27),
    outline = Color(0xFF4C443A),
    outlineVariant = Color(0xFF342E26),
    inverseSurface = Color(0xFFF4EFE6),
    inverseOnSurface = Color(0xFF1F1C17),
    inversePrimary = Teal700
)

/** Қосымша финтех және қазақша ұлттық стиль түстері. */
@Immutable
data class MoneyColors(
    val income: Color,
    val expense: Color,
    val incomeContainer: Color = Color(0xFFE1F2EA),
    val expenseContainer: Color = Color(0xFFFDEAE7),
    val heroStart: Color = Color(0xFF1E1B16),
    val heroMid: Color = Color(0xFF28231B),
    val heroEnd: Color = Color(0xFF193529),
    val cardSurface: Color = Color.White,
    val kazakhGold: Color = Color(0xFFD99B16),
    val kazakhGoldContainer: Color = Color(0xFFFAF0D7),
    val warmPill: Color = Color(0xFFF2ECE0),
    val espressoCard: Color = Color(0xFF1F1C17)
) {
    val heroBrush: Brush
        get() = Brush.linearGradient(colors = listOf(heroStart, heroMid, heroEnd))
}

private val LightMoneyColors = MoneyColors(
    income = IncomeGreen,
    expense = ExpenseRed,
    incomeContainer = Color(0xFFE1F2EA),
    expenseContainer = Color(0xFFFDEAE7),
    heroStart = Color(0xFF1F1C17),
    heroMid = Color(0xFF2A241C),
    heroEnd = Color(0xFF193A2C),
    cardSurface = Color(0xFFFFFFFF),
    kazakhGold = Color(0xFFC98B14),
    kazakhGoldContainer = Color(0xFFFAF0D7),
    warmPill = Color(0xFFF2ECE0),
    espressoCard = Color(0xFF1F1C17)
)

private val DarkMoneyColors = MoneyColors(
    income = IncomeGreenDark,
    expense = ExpenseRedDark,
    incomeContainer = Color(0xFF133626),
    expenseContainer = Color(0xFF3F1D19),
    heroStart = Color(0xFF231F19),
    heroMid = Color(0xFF2C261D),
    heroEnd = Color(0xFF193A2C),
    cardSurface = Color(0xFF1F1C17),
    kazakhGold = Color(0xFFF5C542),
    kazakhGoldContainer = Color(0xFF2E2614),
    warmPill = Color(0xFF2B261F),
    espressoCard = Color(0xFF26221B)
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
                    .clip(RoundedCornerShape(26.dp))
                    .background(money.heroBrush)
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "My Budget kz",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF5C542)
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
