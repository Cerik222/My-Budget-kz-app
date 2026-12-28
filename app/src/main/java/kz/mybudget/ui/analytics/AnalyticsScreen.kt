package kz.mybudget.ui.analytics

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kz.mybudget.ui.components.BarysAvatar
import kz.mybudget.ui.components.CategoryIconBadge
import kz.mybudget.ui.components.EmptyView
import kz.mybudget.ui.components.KazakhOyuStrip
import kz.mybudget.ui.components.KazakhOyuWatermark
import kz.mybudget.ui.components.LoadingView
import kz.mybudget.ui.components.accentColor
import kz.mybudget.ui.components.icon
import kz.mybudget.ui.components.label
import kz.mybudget.ui.theme.LocalMoneyColors
import kz.mybudget.ui.theme.MyBudgetTheme
import kz.mybudget.util.formatMoney
import java.time.ZoneId
import kotlin.math.roundToInt

/** 4, 11, 12-дәрістер: groupingBy аналитика + интерактивті баған графигі (Canvas-сыз). */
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

@OptIn(ExperimentalLayoutApi::class)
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

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).statusBarsPadding()) {
            // Жылы тақырып + Барыс аватары
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.home_section_tag),
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.nav_analytics),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    )
                }
                BarysAvatar(size = 46.dp, borderColor = moneyColors.kazakhGold.copy(alpha = 0.6f))
            }

            PeriodSegmentedBar(
                selected = period,
                onSelect = onPeriodSelect,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )

            when (uiState) {
                AnalyticsUiState.Loading -> LoadingView()
                is AnalyticsUiState.Empty -> Box(Modifier.fillMaxSize().padding(16.dp)) {
                    Card(
                        shape = RoundedCornerShape(26.dp),
                        colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        EmptyView(
                            title = stringResource(R.string.analytics_empty_title),
                            text = stringResource(R.string.analytics_empty_text),
                            modifier = Modifier.fillMaxWidth().height(260.dp)
                        )
                    }
                }
                is AnalyticsUiState.Success -> {
                    val savedPct = if (uiState.summary.income > 0.0) {
                        (((uiState.summary.income - uiState.summary.expense) / uiState.summary.income) * 100.0).roundToInt()
                    } else 0
                    val barysQuote = when {
                        uiState.summary.income <= 0.0 -> stringResource(R.string.home_barys_welcome)
                        savedPct >= 0 -> stringResource(R.string.analytics_insight_savings_positive, savedPct)
                        else -> stringResource(R.string.analytics_insight_savings_negative)
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Қараңғы эспрессо Барыс + қазақша ою қорытынды карточкасы
                        item(key = "summary") {
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                border = BorderStroke(1.dp, Color(0xFFF5C542).copy(alpha = 0.35f)),
                                shadowElevation = 6.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(moneyColors.heroBrush)
                                ) {
                                    KazakhOyuWatermark(
                                        modifier = Modifier.align(Alignment.BottomStart).size(110.dp),
                                        alpha = 0.14f
                                    )
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    text = stringResource(R.string.analytics_balance).uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    letterSpacing = 1.4.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFF5C542)
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = uiState.summary.balance.formatMoney(uiState.mainCurrency),
                                                    fontSize = 27.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(Modifier.height(12.dp))
                                                Row(verticalAlignment = Alignment.Top) {
                                                    Box(
                                                        modifier = Modifier
                                                            .width(3.dp)
                                                            .height(42.dp)
                                                            .clip(RoundedCornerShape(3.dp))
                                                            .background(Color(0xFFC94A38))
                                                    )
                                                    Spacer(Modifier.width(10.dp))
                                                    Column {
                                                        Text(
                                                            text = "«$barysQuote»",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontStyle = FontStyle.Italic,
                                                            color = Color.White.copy(alpha = 0.9f)
                                                        )
                                                        Spacer(Modifier.height(2.dp))
                                                        Text(
                                                            text = stringResource(R.string.analytics_quote_author),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color(0xFFF5C542).copy(alpha = 0.85f)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            // Тек Барыс (фонсыз мөлдір стикер)
                                            Image(
                                                painter = painterResource(R.drawable.mascot_barys),
                                                contentDescription = null,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.size(96.dp)
                                            )
                                        }
                                        KazakhOyuStrip(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                            alpha = 0.6f
                                        )
                                    }
                                }
                            }
                        }

                        // Кіріс және Шығыс қос ақ карточкасы
                        item(key = "inc_exp_row") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Card(
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text(
                                            text = stringResource(R.string.home_income).uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            letterSpacing = 1.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = uiState.summary.income.formatMoney(uiState.mainCurrency),
                                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = moneyColors.income,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Card(
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text(
                                            text = stringResource(R.string.home_expense).uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            letterSpacing = 1.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = uiState.summary.expense.formatMoney(uiState.mainCurrency),
                                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = moneyColors.expense,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        if (uiState.summary.skippedCount > 0) {
                            item(key = "skipped") {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(R.string.analytics_skipped_warning, uiState.summary.skippedCount),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }

                        if (uiState.summary.categories.isNotEmpty()) {
                            item(key = "column_chart") {
                                CategoryColumnChartCard(
                                    shares = uiState.summary.categories.take(6),
                                    mainCurrency = uiState.mainCurrency
                                )
                            }

                            item(key = "distribution") {
                                Card(
                                    shape = RoundedCornerShape(24.dp),
                                    colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text(
                                            text = stringResource(R.string.analytics_distribution),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(14.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            uiState.summary.categories.forEach { share ->
                                                Box(
                                                    modifier = Modifier
                                                        .weight(share.percent.coerceAtLeast(1f))
                                                        .fillMaxHeight()
                                                        .background(share.category.accentColor())
                                                )
                                            }
                                        }
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            uiState.summary.categories.forEach { share ->
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(9.dp)
                                                            .clip(CircleShape)
                                                            .background(share.category.accentColor())
                                                    )
                                                    Spacer(Modifier.width(5.dp))
                                                    Text(
                                                        text = "${share.category.label()} ${share.percent.roundToInt()}%",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "cat_header") {
                            Text(
                                text = stringResource(R.string.analytics_by_category).uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                letterSpacing = 1.4.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (uiState.summary.categories.isEmpty()) {
                            item(key = "no_exp") {
                                Text(
                                    text = stringResource(R.string.analytics_no_expenses),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(uiState.summary.categories, key = { it.category.name }) { share ->
                                val accent = share.category.accentColor()
                                Card(
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(4.dp)
                                                    .height(34.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(accent)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            CategoryIconBadge(
                                                category = share.category,
                                                size = 40.dp,
                                                iconSize = 20.dp
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    text = share.category.label(),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = share.amount.formatMoney(uiState.mainCurrency),
                                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Surface(
                                                color = accent.copy(alpha = 0.13f),
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    text = "${share.percent.roundToInt()}%",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = accent,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        LinearProgressIndicator(
                                            progress = { (share.percent / 100f).coerceIn(0f, 1f) },
                                            color = accent,
                                            trackColor = accent.copy(alpha = 0.14f),
                                            strokeCap = StrokeCap.Round,
                                            modifier = Modifier.fillMaxWidth().height(8.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (uiState.summary.insights.isNotEmpty()) {
                            item(key = "insights_header") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    BarysAvatar(size = 34.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.analytics_insights_title).uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        letterSpacing = 1.2.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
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

/** Vico стиліндегі интерактивті баған графигі (таза Compose, Canvas-сыз). */
@Composable
private fun CategoryColumnChartCard(
    shares: List<CategoryShare>,
    mainCurrency: String
) {
    val moneyColors = LocalMoneyColors.current
    var selectedCategoryName by rememberSaveable { mutableStateOf(shares.firstOrNull()?.category?.name) }
    val selectedShare = shares.firstOrNull { it.category.name == selectedCategoryName } ?: shares.first()
    val maxAmount = shares.maxOf { it.amount }.coerceAtLeast(1.0)

    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = moneyColors.warmPill,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.BarChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.analytics_chart_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                val selAccent = selectedShare.category.accentColor()
                Surface(
                    color = selAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "${selectedShare.category.label()} · ${selectedShare.amount.formatMoney(mainCurrency)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = selAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(bottom = 36.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    repeat(4) {
                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    shares.forEach { share ->
                        val isSelected = share.category == selectedShare.category
                        val accent = share.category.accentColor()
                        val targetFraction = (share.amount / maxAmount).toFloat().coerceIn(0.12f, 1f)
                        val animatedFraction by animateFloatAsState(
                            targetValue = targetFraction,
                            animationSpec = tween(durationMillis = 500),
                            label = "bar_${share.category.name}"
                        )
                        val barColor by animateColorAsState(
                            targetValue = if (isSelected) accent else accent.copy(alpha = 0.42f),
                            label = "barColor_${share.category.name}"
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedCategoryName = share.category.name },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Text(
                                text = "${share.percent.roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.68f)
                                        .fillMaxHeight(animatedFraction)
                                        .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                        .background(barColor)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                color = if (isSelected) accent.copy(alpha = 0.16f) else moneyColors.warmPill,
                                shape = CircleShape,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = share.category.icon(),
                                        contentDescription = share.category.label(),
                                        tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.analytics_chart_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PeriodSegmentedBar(
    selected: Period,
    onSelect: (Period) -> Unit,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    Surface(
        color = moneyColors.warmPill,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PeriodTabButton(
                label = stringResource(R.string.analytics_month),
                selected = selected == Period.THIS_MONTH,
                onClick = { onSelect(Period.THIS_MONTH) },
                modifier = Modifier.weight(1f)
            )
            PeriodTabButton(
                label = stringResource(R.string.analytics_all),
                selected = selected == Period.ALL_TIME,
                onClick = { onSelect(Period.ALL_TIME) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PeriodTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) moneyColors.cardSurface else Color.Transparent,
        label = "periodBg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "periodText"
    )
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(14.dp),
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 8.dp)
        )
    }
}

/** Қаржылық кеңес карточкасы (Material 3 Card). */
@Composable
private fun AnalyticsInsightCard(insight: AnalyticsInsight) {
    val moneyColors = LocalMoneyColors.current
    val (icon, accent, containerColor, text) = when (insight) {
        is AnalyticsInsight.TopExpenseCategory -> Quad(
            Icons.Filled.Lightbulb,
            moneyColors.kazakhGold,
            moneyColors.kazakhGoldContainer,
            stringResource(
                R.string.analytics_insight_top_category,
                insight.category.label(),
                insight.percent
            )
        )

        is AnalyticsInsight.SavingsRate -> if (insight.percent >= 0) {
            Quad(
                Icons.Filled.Savings,
                moneyColors.income,
                moneyColors.incomeContainer,
                stringResource(R.string.analytics_insight_savings_positive, insight.percent)
            )
        } else {
            Quad(
                Icons.AutoMirrored.Filled.TrendingUp,
                moneyColors.expense,
                moneyColors.expenseContainer,
                stringResource(R.string.analytics_insight_savings_negative)
            )
        }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = CircleShape,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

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
