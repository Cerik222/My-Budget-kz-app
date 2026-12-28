package kz.mybudget.ui.analytics

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kz.mybudget.R
import kz.mybudget.data.repository.RatesRepository
import kz.mybudget.data.repository.SettingsRepository
import kz.mybudget.data.repository.TransactionRepository
import kz.mybudget.domain.Analytics
import kz.mybudget.domain.AnalyticsInsight
import kz.mybudget.domain.AnalyticsSummary
import kz.mybudget.domain.CategoryShare
import kz.mybudget.domain.CurrencyConverter
import kz.mybudget.domain.Period
import kz.mybudget.domain.model.Category
import kz.mybudget.ui.AppViewModelProvider
import kz.mybudget.ui.components.EmptyView
import kz.mybudget.ui.components.LoadingView
import kz.mybudget.ui.components.icon
import kz.mybudget.ui.components.label
import kz.mybudget.ui.theme.LocalMoneyColors
import kz.mybudget.ui.theme.MyBudgetTheme
import kz.mybudget.util.formatMoney
import java.time.ZoneId
import kotlin.math.roundToInt

/** 4, 11, 12-дәрістер: groupingBy аналитика + Material 3 LinearProgressIndicator (Canvas-сыз). */
sealed class AnalyticsUiState {
    data object Loading : AnalyticsUiState()
    data class Empty(val period: Period) : AnalyticsUiState()
    data class Success(
        val period: Period,
        val mainCurrency: String,
        val summary: AnalyticsSummary
    ) : AnalyticsUiState()
}

class AnalyticsViewModel(
    transactionRepository: TransactionRepository,
    ratesRepository: RatesRepository,
    settingsRepository: SettingsRepository,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val zoneId: ZoneId = ZoneId.systemDefault()
) : ViewModel() {

    private val selectedPeriod = MutableStateFlow(Period.THIS_MONTH)

    val uiState: StateFlow<AnalyticsUiState> = combine(
        transactionRepository.observeTransactions(),
        ratesRepository.observeRates(),
        settingsRepository.mainCurrency,
        selectedPeriod
    ) { transactions, rates, mainCurrency, period ->
        if (transactions.isEmpty()) return@combine AnalyticsUiState.Empty(period)
        val summary = Analytics.calculate(
            transactions = transactions,
            rates = CurrencyConverter.ratesMap(rates),
            mainCurrency = mainCurrency,
            period = period,
            nowMillis = nowProvider(),
            zoneId = zoneId
        )
        if (summary.income == 0.0 && summary.expense == 0.0 && summary.skippedCount == 0) {
            AnalyticsUiState.Empty(period)
        } else {
            AnalyticsUiState.Success(period, mainCurrency, summary)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalyticsUiState.Loading)

    fun setPeriod(period: Period) {
        selectedPeriod.value = period
    }
}

@Composable
fun AnalyticsRoute(
    viewModel: AnalyticsViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AnalyticsScreen(uiState = uiState, onPeriodSelect = viewModel::setPeriod)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    uiState: AnalyticsUiState,
    onPeriodSelect: (Period) -> Unit
) {
    val period = when (uiState) {
        is AnalyticsUiState.Success -> uiState.period
        is AnalyticsUiState.Empty -> uiState.period
        AnalyticsUiState.Loading -> Period.THIS_MONTH
    }
    val moneyColors = LocalMoneyColors.current

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_analytics)) }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = period == Period.THIS_MONTH,
                    onClick = { onPeriodSelect(Period.THIS_MONTH) },
                    label = { Text(stringResource(R.string.analytics_month)) }
                )
                FilterChip(
                    selected = period == Period.ALL_TIME,
                    onClick = { onPeriodSelect(Period.ALL_TIME) },
                    label = { Text(stringResource(R.string.analytics_all)) }
                )
            }

            when (uiState) {
                AnalyticsUiState.Loading -> LoadingView()
                is AnalyticsUiState.Empty -> EmptyView(
                    title = stringResource(R.string.analytics_empty_title),
                    text = stringResource(R.string.analytics_empty_text)
                )
                is AnalyticsUiState.Success -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "summary") {
                            ElevatedCard(Modifier.fillMaxWidth()) {
                                // Әр сома өз жолында: тар экранда да толық көрінеді
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SummaryRow(stringResource(R.string.home_income), uiState.summary.income.formatMoney(uiState.mainCurrency), moneyColors.income)
                                    SummaryRow(stringResource(R.string.home_expense), uiState.summary.expense.formatMoney(uiState.mainCurrency), moneyColors.expense)
                                    SummaryRow(stringResource(R.string.analytics_balance), uiState.summary.balance.formatMoney(uiState.mainCurrency))
                                }
                            }
                        }

                        // Бағамы жоқ операциялар сомаға кірмейді, оны пайдаланушыға ашық айтамыз
                        if (uiState.summary.skippedCount > 0) {
                            item(key = "skipped") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                                ) {
                                    Text(
                                        text = stringResource(R.string.analytics_skipped_warning, uiState.summary.skippedCount),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }

                        item(key = "cat_header") {
                            Text(stringResource(R.string.analytics_by_category), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }

                        if (uiState.summary.categories.isEmpty()) {
                            item(key = "no_exp") {
                                Text(stringResource(R.string.analytics_no_expenses), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            items(uiState.summary.categories, key = { it.category.name }) { share ->
                                Card(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(12.dp)) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(share.category.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = share.category.label(),
                                                modifier = Modifier.weight(1f),
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "${share.amount.formatMoney(uiState.mainCurrency)} (${share.percent.roundToInt()}%)",
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        LinearProgressIndicator(
                                            progress = { (share.percent / 100f).coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth().height(8.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Қаржылық кеңестер (11-дәріс: Material 3 Card, Canvas-сыз)
                        if (uiState.summary.insights.isNotEmpty()) {
                            item(key = "insights_header") {
                                Text(
                                    text = stringResource(R.string.analytics_insights_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            items(
                                items = uiState.summary.insights,
                                key = { it::class.java.simpleName }
                            ) { insight ->
                                AnalyticsInsightCard(insight = insight)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, valueColor: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, color = valueColor, fontWeight = FontWeight.Bold)
    }
}

/** Қаржылық кеңес карточкасы (Material 3 Card). */
@Composable
private fun AnalyticsInsightCard(insight: AnalyticsInsight) {
    val (icon, text) = when (insight) {
        is AnalyticsInsight.TopExpenseCategory -> Icons.Filled.Lightbulb to stringResource(
            R.string.analytics_insight_top_category,
            insight.category.label(),
            insight.percent
        )

        is AnalyticsInsight.SavingsRate -> if (insight.percent >= 0) {
            Icons.Filled.Savings to stringResource(
                R.string.analytics_insight_savings_positive,
                insight.percent
            )
        } else {
            Icons.AutoMirrored.Filled.TrendingUp to stringResource(
                R.string.analytics_insight_savings_negative
            )
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

/** 11-дәріс: жарық, қараңғы және кішкентай экран (320dp) @Preview тексеруі. */
@Preview(name = "Analytics Light", showBackground = true)
@Preview(name = "Analytics Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Analytics Small 320dp", showBackground = true, widthDp = 320)
@Composable
private fun AnalyticsScreenSuccessPreview() {
    val summary = AnalyticsSummary(
        income = 250000.0,
        expense = 90000.0,
        balance = 160000.0,
        categories = listOf(
            CategoryShare(Category.FOOD, 50000.0, 55.6f),
            CategoryShare(Category.ENTERTAINMENT, 25000.0, 27.8f),
            CategoryShare(Category.OTHER_EXPENSE, 15000.0, 16.6f)
        ),
        skippedCount = 0,
        insights = listOf(
            AnalyticsInsight.TopExpenseCategory(Category.FOOD, 56),
            AnalyticsInsight.SavingsRate(64)
        )
    )
    MyBudgetTheme {
        AnalyticsScreen(
            uiState = AnalyticsUiState.Success(
                period = Period.THIS_MONTH,
                mainCurrency = "KZT",
                summary = summary
            ),
            onPeriodSelect = {}
        )
    }
}

@Preview(name = "Analytics Empty Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AnalyticsScreenEmptyPreview() {
    MyBudgetTheme {
        AnalyticsScreen(
            uiState = AnalyticsUiState.Empty(Period.THIS_MONTH),
            onPeriodSelect = {}
        )
    }
}
