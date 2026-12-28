package kz.mybudget.ui.home

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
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
        // Жаңа өшіру болса, ескі хабарлама кезек күтпей бірден ауысады
        viewModel.events.collectLatest { event ->
            if (event is HomeEvent.ShowUndoDelete) {
                val res = snackbarHostState.showSnackbar(deletedMsg, undoLabel, duration = SnackbarDuration.Long)
                if (res == SnackbarResult.ActionPerformed) viewModel.restoreTransaction(event.deleted)
            }
        }
    }

    HomeScreen(uiState, snackbarHostState, onAddClick, onEditClick, viewModel::deleteTransaction)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    snackbarHostState: SnackbarHostState,
    onAddClick: () -> Unit,
    onEditClick: (Long) -> Unit,
    onDeleteClick: (Transaction) -> Unit
) {
    val moneyColors = LocalMoneyColors.current
    val activeCurrency = (uiState as? HomeUiState.Success)?.mainCurrency
    var selectedFilter by rememberSaveable { mutableStateOf(HomeTxFilter.ALL) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BarysAvatar(size = 40.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    if (activeCurrency != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.padding(end = 16.dp)
                        ) {
                            Text(
                                text = "$activeCurrency · ${activeCurrency.currencySymbol()}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            // Material 3 Expressive pill FAB
            ExtendedFloatingActionButton(
                onClick = onAddClick,
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_transaction)) },
                text = { Text(stringResource(R.string.home_add_short), fontWeight = FontWeight.Bold) }
            )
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
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "balance") {
                        HeroBalanceCard(
                            balance = uiState.balance,
                            income = uiState.income,
                            expense = uiState.expense,
                            currency = uiState.mainCurrency
                        )
                    }

                    // Барыс — ұлттық стильдегі қаржы кеңесшісі
                    item(key = "barys_tip") {
                        BarysTipBanner(
                            income = uiState.income,
                            expense = uiState.expense
                        )
                    }

                    if (uiState.skippedCount > 0) {
                        item(key = "skipped") {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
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

                    // Операциялар тақырыбы және Expenso/M3 Expressive жылдам сүзгісі
                    item(key = "header") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.home_operations),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "${visibleItems.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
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
                            EmptyView(
                                title = stringResource(R.string.home_empty_title),
                                text = stringResource(R.string.home_empty_text),
                                modifier = Modifier.fillMaxWidth().height(210.dp)
                            )
                        }
                    } else {
                        items(visibleItems, key = { it.id }) { tx ->
                            val amountColor = if (tx.type == TransactionType.INCOME) moneyColors.income else moneyColors.expense
                            val categoryAccent = tx.category.accentColor()
                            Card(
                                onClick = { onEditClick(tx.id) },
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Rally стиліндегі санат түстік сызықшасы
                                    Box(
                                        modifier = Modifier
                                            .width(4.dp)
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(categoryAccent)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    CategoryIconBadge(category = tx.category, size = 42.dp, iconSize = 21.dp)
                                    Spacer(Modifier.width(11.dp))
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

/** Expenso + Material 3 Expressive стиліндегі жылдам операция сүзгісі. */
@Composable
private fun HomeFilterPills(
    selected: HomeTxFilter,
    onSelect: (HomeTxFilter) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
        shape = RoundedCornerShape(50),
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
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    label = "filterBg"
                )
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "filterText"
                )
                Surface(
                    color = bgColor,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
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

/** Басты градиентті финтех баланс карточкасы (Rally бюджет индикаторымен, Canvas-сыз). */
@Composable
private fun HeroBalanceCard(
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
        border = BorderStroke(1.2.dp, Color(0xFFF5C542).copy(alpha = 0.45f)),
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(moneyColors.heroBrush)
                .clip(RoundedCornerShape(28.dp))
        ) {
            // Ұлттық «Қошқар мүйіз» ою-өрнегі фоны (алтын реңк)
            KazakhOyuWatermark(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 18.dp, y = (-12).dp)
                    .size(138.dp),
                alpha = 0.22f
            )
            KazakhOyuWatermark(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = (-24).dp, y = 26.dp)
                    .size(100.dp),
                alpha = 0.14f
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.home_balance_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = currency,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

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

                // Rally стиліндегі жинақ / шығыс қатынасының индикаторы
                if (income > 0.0) {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.home_spent_ratio, spentPct),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                        Text(
                            text = stringResource(R.string.home_saved_ratio, savedPct),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF6EE7B7)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.2f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedSpent.coerceAtLeast(0.03f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (spentPct >= 85) Color(0xFFFCA5A5) else Color(0xFF6EE7B7)
                                )
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroStatTile(
                        label = stringResource(R.string.home_income),
                        value = income.formatSignedMoney(TransactionType.INCOME, currency),
                        icon = Icons.Filled.ArrowDownward,
                        iconTint = Color(0xFF6EE7B7),
                        modifier = Modifier.weight(1f)
                    )
                    HeroStatTile(
                        label = stringResource(R.string.home_expense),
                        value = expense.formatSignedMoney(TransactionType.EXPENSE, currency),
                        icon = Icons.Filled.ArrowUpward,
                        iconTint = Color(0xFFFCA5A5),
                        modifier = Modifier.weight(1f)
                    )
                }
                }
                // Төменгі алтын ою-өрнек жиектемесі
                KazakhOyuStrip(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    alpha = 0.65f
                )
            }
        }
    }
}

/** Басты экрандағы Барыс көмекшісінің қысқаша қаржылық кеңесі. */
@Composable
private fun BarysTipBanner(
    income: Double,
    expense: Double
) {
    val moneyColors = LocalMoneyColors.current
    val tipText = when {
        income <= 0.0 -> stringResource(R.string.home_barys_welcome)
        else -> {
            val spentPct = ((expense / income) * 100.0).roundToInt().coerceIn(0, 100)
            val savedPct = (100 - spentPct).coerceAtLeast(0)
            if (spentPct >= 75) stringResource(R.string.home_barys_warn, spentPct)
            else stringResource(R.string.home_barys_good, savedPct)
        }
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = moneyColors.kazakhGoldContainer),
        border = BorderStroke(1.dp, moneyColors.kazakhGold.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BarysAvatar(size = 46.dp, borderColor = moneyColors.kazakhGold)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_barys_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = moneyColors.kazakhGold
                )
                Text(
                    text = tipText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun HeroStatTile(
    label: String,
    value: String,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.18f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = iconTint.copy(alpha = 0.22f),
                shape = CircleShape,
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
