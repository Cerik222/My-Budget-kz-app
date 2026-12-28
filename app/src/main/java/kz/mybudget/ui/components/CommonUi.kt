package kz.mybudget.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kz.mybudget.R
import kz.mybudget.domain.model.AppError
import kz.mybudget.domain.model.Category
import kz.mybudget.domain.model.Currencies
import kz.mybudget.ui.theme.LocalMoneyColors
import kz.mybudget.ui.theme.MyBudgetTheme
import kz.mybudget.util.currencySymbol

/** 11-дәріс: барлық экранға ортақ Loading / Error / Empty және CurrencyPicker компоненттері. */
@Composable
fun LoadingView(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            shape = CircleShape,
            modifier = Modifier.size(68.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.size(32.dp),
                    strokeWidth = 3.dp
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.state_loading),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ErrorView(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
            shape = CircleShape,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.CloudOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.state_retry), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun EmptyView(title: String, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(R.drawable.mascot_barys_full),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(116.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/** Мөлдір фонды Барыс маскотының жылы дөңгелек аватары. */
@Composable
fun BarysAvatar(
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    backgroundColor: Color = LocalMoneyColors.current.warmPill
) {
    Surface(
        color = backgroundColor,
        shape = CircleShape,
        border = BorderStroke(1.5.dp, borderColor),
        modifier = modifier.size(size)
    ) {
        Image(
            painter = painterResource(R.drawable.mascot_barys),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 3.dp, start = 2.dp, end = 2.dp)
                .clip(CircleShape)
        )
    }
}

/** Карточка фонына қойылатын қазақша «Қошқар мүйіз» ою-өрнегі. */
@Composable
fun KazakhOyuWatermark(
    modifier: Modifier = Modifier,
    tint: Color = Color(0xFFF5C542),
    alpha: Float = 0.2f
) {
    Image(
        painter = painterResource(R.drawable.ic_kazakh_oyu),
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier.alpha(alpha)
    )
}

/** Карточка жиегін әрлейтін көлденең қазақша ою жолағы. */
@Composable
fun KazakhOyuStrip(
    modifier: Modifier = Modifier,
    tint: Color = Color(0xFFF5C542),
    alpha: Float = 0.55f
) {
    Image(
        painter = painterResource(R.drawable.ic_kazakh_oyu_strip),
        contentDescription = null,
        contentScale = ContentScale.FillWidth,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier.fillMaxWidth().height(15.dp).alpha(alpha)
    )
}

/** Санатқа арналған түсті белгіше контейнері. */
@Composable
fun CategoryIconBadge(
    category: Category,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp
) {
    val accent = category.accentColor()
    Surface(
        color = accent.copy(alpha = 0.13f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = category.icon(),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencyPicker(
    selected: String,
    label: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    currencies: List<String> = Currencies.supported
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            shape = RoundedCornerShape(16.dp),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            currencies.forEach { code ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = code.currencySymbol(),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(34.dp)
                            )
                            Text(code, fontWeight = FontWeight.Medium)
                        }
                    },
                    onClick = {
                        onSelect(code)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun Category.label(): String = stringResource(
    when (this) {
        Category.FOOD -> R.string.cat_food
        Category.TRANSPORT -> R.string.cat_transport
        Category.HOUSING -> R.string.cat_housing
        Category.HEALTH -> R.string.cat_health
        Category.EDUCATION -> R.string.cat_education
        Category.ENTERTAINMENT -> R.string.cat_entertainment
        Category.SHOPPING -> R.string.cat_shopping
        Category.OTHER_EXPENSE -> R.string.cat_other_expense
        Category.SALARY -> R.string.cat_salary
        Category.SCHOLARSHIP -> R.string.cat_scholarship
        Category.GIFT -> R.string.cat_gift
        Category.OTHER_INCOME -> R.string.cat_other_income
    }
)

fun Category.icon(): ImageVector = when (this) {
    Category.FOOD -> Icons.Filled.Restaurant
    Category.TRANSPORT -> Icons.Filled.DirectionsBus
    Category.HOUSING -> Icons.Filled.Home
    Category.HEALTH -> Icons.Filled.LocalHospital
    Category.EDUCATION -> Icons.Filled.School
    Category.ENTERTAINMENT -> Icons.Filled.Movie
    Category.SHOPPING -> Icons.Filled.ShoppingBag
    Category.OTHER_EXPENSE -> Icons.Filled.MoreHoriz
    Category.SALARY -> Icons.Filled.Payments
    Category.SCHOLARSHIP -> Icons.Filled.School
    Category.GIFT -> Icons.Filled.CardGiftcard
    Category.OTHER_INCOME -> Icons.Filled.AccountBalanceWallet
}

/** Әр санаттың визуалды екпін түсі (тізім мен аналитика үшін). */
fun Category.accentColor(): Color = when (this) {
    Category.FOOD -> Color(0xFFD96B27)
    Category.TRANSPORT -> Color(0xFF247BA0)
    Category.HOUSING -> Color(0xFF6B52AE)
    Category.HEALTH -> Color(0xFFC94A38)
    Category.EDUCATION -> Color(0xFF3E5C9A)
    Category.ENTERTAINMENT -> Color(0xFFD99B16)
    Category.SHOPPING -> Color(0xFFB84A7E)
    Category.OTHER_EXPENSE -> Color(0xFF6E6A63)
    Category.SALARY -> Color(0xFF1B6B4D)
    Category.SCHOLARSHIP -> Color(0xFF1F7A7A)
    Category.GIFT -> Color(0xFFD99B16)
    Category.OTHER_INCOME -> Color(0xFF2D8A61)
}

@Composable
fun AppError.message(): String = stringResource(
    when (this) {
        AppError.NO_INTERNET -> R.string.err_no_internet
        AppError.TIMEOUT -> R.string.err_timeout
        AppError.SERVER -> R.string.err_server
        AppError.EMPTY_RESPONSE -> R.string.err_empty
        AppError.UNKNOWN -> R.string.err_unknown
    }
)

@Preview(name = "Loading Light", showBackground = true)
@Preview(name = "Loading Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LoadingViewPreview() {
    MyBudgetTheme {
        Surface { LoadingView() }
    }
}

@Preview(name = "Error Light", showBackground = true)
@Preview(name = "Error Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Error Small", showBackground = true, widthDp = 320)
@Composable
private fun ErrorViewPreview() {
    MyBudgetTheme {
        Surface { ErrorView(message = "Интернет жоқ. Сақталған деректер көрсетілуде.", onRetry = {}) }
    }
}

@Preview(name = "Empty Light", showBackground = true)
@Preview(name = "Empty Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Empty Small", showBackground = true, widthDp = 320)
@Composable
private fun EmptyViewPreview() {
    MyBudgetTheme {
        Surface {
            EmptyView(
                title = "Аналитика үшін дерек жоқ",
                text = "Басты беттен операция қосыңыз"
            )
        }
    }
}
