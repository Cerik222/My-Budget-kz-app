package kz.mybudget.ui.home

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.mybudget.R
import kz.mybudget.data.repository.RatesRepository
import kz.mybudget.data.repository.SettingsRepository
import kz.mybudget.data.repository.TransactionRepository
import kz.mybudget.domain.CurrencyConverter
import kz.mybudget.domain.model.Category
import kz.mybudget.domain.model.Transaction
import kz.mybudget.domain.model.TransactionType
import kz.mybudget.ui.AppViewModelProvider
import kz.mybudget.ui.components.BarysAvatar
import kz.mybudget.ui.components.CategoryIconBadge
import kz.mybudget.ui.components.EmptyView
import kz.mybudget.ui.components.KazakhOyuStrip
import kz.mybudget.ui.components.KazakhOyuWatermark
import kz.mybudget.ui.components.LoadingView
import kz.mybudget.ui.components.accentColor
import kz.mybudget.ui.components.label
import kz.mybudget.ui.theme.LocalMoneyColors
import kz.mybudget.ui.theme.MyBudgetTheme
import kz.mybudget.util.currencySymbol
import kz.mybudget.util.formatMoney
import kz.mybudget.util.formatSignedMoney
import kz.mybudget.util.toDateText
import kotlin.math.roundToInt

/** 12-дәріс: sealed class UiState + combine + StateFlow + SharedFlow. */
sealed class HomeUiState {
    data object Loading : HomeUiState()
    data class Success(
        val balance: Double,
        val income: Double,
        val expense: Double,
        val mainCurrency: String,
        val items: List<Transaction>,
        val skippedCount: Int
    ) : HomeUiState()
}

sealed interface HomeEvent {
    data class ShowUndoDelete(val deleted: Transaction) : HomeEvent
}

private enum class HomeTxFilter { ALL, INCOME, EXPENSE }

class HomeViewModel(
    private val transactionRepository: TransactionRepository,
    ratesRepository: RatesRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val _events = MutableSharedFlow<HomeEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        transactionRepository.observeTransactions(),
        ratesRepository.observeRates(),
        settingsRepository.mainCurrency
    ) { transactions, rates, mainCurrency ->
        val map = CurrencyConverter.ratesMap(rates)
        var inc = 0.0
        var exp = 0.0
        var skipped = 0
        transactions.forEach { tx ->
            val converted = CurrencyConverter.convert(tx.amount, tx.currency, mainCurrency, map)
            if (converted == null) skipped++
            else if (tx.type == TransactionType.INCOME) inc += converted
            else exp += converted
        }
        HomeUiState.Success(inc - exp, inc, exp, mainCurrency, transactions, skipped)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState.Loading)

    fun deleteTransaction(tx: Transaction) {
        viewModelScope.launch {
            transactionRepository.delete(tx.id)
            _events.emit(HomeEvent.ShowUndoDelete(tx))
        }
    }

    fun restoreTransaction(tx: Transaction) {
        viewModelScope.launch { transactionRepository.add(tx) }
    }
}

@Composable
fun HomeRoute(
    onAddClick: () -> Unit,
    onEditClick: (Long) -> Unit = {},
    viewModel: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val deletedMsg = stringResource(R.string.home_deleted)
    val undoLabel = stringResource(R.string.home_undo)

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            if (event is HomeEvent.ShowUndoDelete) {
                val res = snackbarHostState.showSnackbar(deletedMsg, undoLabel, duration = SnackbarDuration.Long)
                if (res == SnackbarResult.ActionPerformed) viewModel.restoreTransaction(event.deleted)
            }
        }
    }

    HomeScreen(uiState, snackbarHostState, onAddClick, onEditClick, viewModel::deleteTransaction)
}

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    snackbarHostState: SnackbarHostState,
    onAddClick: () -> Unit,
    onEditClick: (Long) -> Unit,
    onDeleteClick: (Transaction) -> Unit
) {
    val moneyColors = LocalMoneyColors.current
    val activeCurrency = (uiState as? HomeUiState.Success)?.mainCurrency ?: "KZT"
    var selectedFilter by rememberSaveable { mutableStateOf(HomeTxFilter.ALL) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddClick,
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.size(60.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.add_transaction),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    ) { padding ->
        when (uiState) {
            HomeUiState.Loading -> LoadingView(Modifier.padding(padding))
            is HomeUiState.Success -> {
                val visibleItems = remember(uiState.items, selectedFilter) {
                    when (selectedFilter) {
                        HomeTxFilter.ALL -> uiState.items
                        HomeTxFilter.INCOME -> uiState.items.filter { it.type == TransactionType.INCOME }
                        HomeTxFilter.EXPENSE -> uiState.items.filter { it.type == TransactionType.EXPENSE }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding).statusBarsPadding(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Жылы сәлемдесу тақырыбы + Барыс аватары
                    item(key = "top_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "${stringResource(R.string.home_section_tag)} · $activeCurrency (${activeCurrency.currencySymbol()})",
                                    style = MaterialTheme.typography.labelSmall,
                                    letterSpacing = 1.2.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.app_name),
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.5).sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            BarysAvatar(size = 50.dp, borderColor = moneyColors.kazakhGold.copy(alpha = 0.6f))
                        }
                    }

                    // Барыс кеңесі карточкасы (мөлдір фонды Барыс + жылы крем стиль)
                    item(key = "barys_mood") {
                        BarysMoodCard(income = uiState.income, expense = uiState.expense)
                    }

                    // Қараңғы эспрессо + алтын қазақша оюлы Баланс карточкасы
                    item(key = "balance") {
                        EspressoBalanceCard(
                            balance = uiState.balance,
                            income = uiState.income,
                            expense = uiState.expense,
                            currency = uiState.mainCurrency
                        )
                    }

                    // Кіріс және Шығыс қос карточкасы (қатар)
                    item(key = "dual_stats") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CozyStatCard(
                                label = stringResource(R.string.home_income).uppercase(),
                                amount = uiState.income.formatSignedMoney(TransactionType.INCOME, uiState.mainCurrency),
                                dotColor = moneyColors.income,
                                valueColor = moneyColors.income,
                                modifier = Modifier.weight(1f)
                            )
                            CozyStatCard(
                                label = stringResource(R.string.home_expense).uppercase(),
                                amount = uiState.expense.formatSignedMoney(TransactionType.EXPENSE, uiState.mainCurrency),
                                dotColor = moneyColors.expense,
                                valueColor = moneyColors.expense,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (uiState.skippedCount > 0) {
                        item(key = "skipped") {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Info,
                                        contentDescription = null,
                                        tint = moneyColors.kazakhGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.home_skipped_warning, uiState.skippedCount),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }

                    // Операциялар тақырыбы және жылдам сүзгі
                    item(key = "header") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.home_operations).uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    letterSpacing = 1.4.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    color = moneyColors.warmPill,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "${visibleItems.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (uiState.items.isNotEmpty()) {
                                HomeFilterPills(
                                    selected = selectedFilter,
                                    onSelect = { selectedFilter = it }
                                )
                            }
                        }
                    }

                    if (visibleItems.isEmpty()) {
                        item(key = "empty") {
                            Card(
                                shape = RoundedCornerShape(26.dp),
                                colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                EmptyView(
                                    title = stringResource(R.string.home_empty_title),
                                    text = stringResource(R.string.home_empty_text),
                                    modifier = Modifier.fillMaxWidth().height(230.dp)
                                )
                            }
                        }
                    } else {
                        items(visibleItems, key = { it.id }) { tx ->
                            val amountColor = if (tx.type == TransactionType.INCOME) moneyColors.income else moneyColors.expense
                            val categoryAccent = tx.category.accentColor()
                            Card(
                                onClick = { onEditClick(tx.id) },
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(4.dp)
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(categoryAccent)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    CategoryIconBadge(category = tx.category, size = 42.dp, iconSize = 20.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = tx.category.label(),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val sub = if (tx.note.isNotBlank()) "${tx.note} · ${tx.dateMillis.toDateText()}" else tx.dateMillis.toDateText()
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = tx.amount.formatSignedMoney(tx.type, tx.currency),
                                        color = amountColor,
                                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1
                                    )
                                    IconButton(
                                        onClick = { onDeleteClick(tx) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = stringResource(R.string.home_delete_desc),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Барыс көмекшісінің көңіл-күйі мен кеңес карточкасы (фонсыз таза Барыс). */
@Composable
private fun BarysMoodCard(income: Double, expense: Double) {
    val moneyColors = LocalMoneyColors.current
    val (headline, subtitle) = when {
        income <= 0.0 -> stringResource(R.string.home_barys_headline_welcome) to stringResource(R.string.home_barys_welcome)
        else -> {
            val spentPct = ((expense / income) * 100.0).roundToInt().coerceIn(0, 100)
            val savedPct = (100 - spentPct).coerceAtLeast(0)
            if (spentPct >= 75) {
                stringResource(R.string.home_barys_headline_warn) to stringResource(R.string.home_barys_warn, spentPct)
            } else {
                stringResource(R.string.home_barys_headline_good) to stringResource(R.string.home_barys_good, savedPct)
            }
        }
    }

    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Тек Барыс (фонсыз, дөңгелек крем медальон ішінде)
            Surface(
                color = moneyColors.warmPill,
                shape = CircleShape,
                border = BorderStroke(1.5.dp, moneyColors.kazakhGold.copy(alpha = 0.45f)),
                modifier = Modifier.size(76.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.mascot_barys),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(top = 4.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = moneyColors.expense,
                        shape = CircleShape,
                        modifier = Modifier.size(20.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("KZ", fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                    }
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = stringResource(R.string.home_barys_title).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = moneyColors.expense
                    )
                }
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Эспрессо түсті ұлттық оюлы баланс карточкасы. */
@Composable
private fun EspressoBalanceCard(
    balance: Double,
    income: Double,
    expense: Double,
    currency: String
) {
    val moneyColors = LocalMoneyColors.current
    val spentRatio = if (income > 0.0) (expense / income).toFloat().coerceIn(0f, 1f) else 0f
    val animatedSpent by animateFloatAsState(
        targetValue = spentRatio,
        animationSpec = tween(durationMillis = 550),
        label = "spentBar"
    )
    val spentPct = (spentRatio * 100f).roundToInt()
    val savedPct = (100 - spentPct).coerceAtLeast(0)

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
                .clip(RoundedCornerShape(28.dp))
        ) {
            KazakhOyuWatermark(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 16.dp, y = (-10).dp)
                    .size(128.dp),
                alpha = 0.22f
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 12.dp)) {
                    Text(
                        text = stringResource(R.string.home_balance_label).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF5C542)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = balance.formatMoney(currency),
                        fontSize = 32.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (income > 0.0) {
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.home_spent_ratio, spentPct),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                            Text(
                                text = stringResource(R.string.home_saved_ratio, savedPct),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF5C542)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.16f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedSpent.coerceAtLeast(0.03f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(if (spentPct >= 85) Color(0xFFF28474) else Color(0xFFF5C542))
                            )
                        }
                    }
                }
                KazakhOyuStrip(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    alpha = 0.62f
                )
            }
        }
    }
}

/** Ақ түсті Кіріс / Шығыс қос карточкасы. */
@Composable
private fun CozyStatCard(
    label: String,
    amount: String,
    dotColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = amount,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Жылы крем-беж фонды ақ белсенді капсула сүзгісі. */
@Composable
private fun HomeFilterPills(
    selected: HomeTxFilter,
    onSelect: (HomeTxFilter) -> Unit
) {
    val moneyColors = LocalMoneyColors.current
    Surface(
        color = moneyColors.warmPill,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val items = listOf(
                HomeTxFilter.ALL to stringResource(R.string.home_filter_all),
                HomeTxFilter.INCOME to stringResource(R.string.home_income),
                HomeTxFilter.EXPENSE to stringResource(R.string.home_expense)
            )
            items.forEach { (filter, title) ->
                val isSelected = selected == filter
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) moneyColors.cardSurface else Color.Transparent,
                    label = "filterBg"
                )
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "filterText"
                )
                Surface(
                    color = bgColor,
                    shape = RoundedCornerShape(14.dp),
                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(filter) }
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = textColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Preview(name = "Home Light", showBackground = true)
@Preview(name = "Home Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomePreview() {
    val sample = listOf(
        Transaction(1, 580000.0, "KZT", TransactionType.INCOME, Category.SALARY, "Айлық жалақы", 1_798_300_000_000L),
        Transaction(2, 32000.0, "KZT", TransactionType.EXPENSE, Category.FOOD, "Magnum азық-түлік", 1_798_200_000_000L)
    )
    MyBudgetTheme {
        HomeScreen(
            uiState = HomeUiState.Success(548000.0, 580000.0, 32000.0, "KZT", sample, 0),
            snackbarHostState = remember { SnackbarHostState() },
            onAddClick = {},
            onEditClick = {},
            onDeleteClick = {}
        )
    }
}
