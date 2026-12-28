package kz.mybudget.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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
import kz.mybudget.domain.model.Transaction
import kz.mybudget.domain.model.TransactionType
import kz.mybudget.ui.AppViewModelProvider
import kz.mybudget.ui.components.EmptyView
import kz.mybudget.ui.components.LoadingView
import kz.mybudget.ui.components.icon
import kz.mybudget.ui.components.label
import kz.mybudget.ui.theme.LocalMoneyColors
import kz.mybudget.ui.theme.MyBudgetTheme
import kz.mybudget.util.formatMoney
import kz.mybudget.util.formatSignedMoney
import kz.mybudget.util.toDateText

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
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_transaction))
            }
        }
    ) { padding ->
        when (uiState) {
            HomeUiState.Loading -> LoadingView(Modifier.padding(padding))
            is HomeUiState.Success -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "balance") {
                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Text(stringResource(R.string.home_balance_label), style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = uiState.balance.formatMoney(uiState.mainCurrency),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(14.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text(stringResource(R.string.home_income), style = MaterialTheme.typography.labelMedium)
                                        Text(
                                            uiState.income.formatSignedMoney(TransactionType.INCOME, uiState.mainCurrency),
                                            color = moneyColors.income,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                        Text(stringResource(R.string.home_expense), style = MaterialTheme.typography.labelMedium)
                                        Text(
                                            uiState.expense.formatSignedMoney(TransactionType.EXPENSE, uiState.mainCurrency),
                                            color = moneyColors.expense,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.skippedCount > 0) {
                        item(key = "skipped") {
                            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.home_skipped_warning, uiState.skippedCount), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    item(key = "header") {
                        Text(stringResource(R.string.home_operations), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }

                    if (uiState.items.isEmpty()) {
                        item(key = "empty") {
                            EmptyView(
                                title = stringResource(R.string.home_empty_title),
                                text = stringResource(R.string.home_empty_text),
                                modifier = Modifier.fillMaxWidth().height(220.dp)
                            )
                        }
                    } else {
                        items(uiState.items, key = { it.id }) { tx ->
                            val color = if (tx.type == TransactionType.INCOME) moneyColors.income else moneyColors.expense
                            Card(
                                onClick = { onEditClick(tx.id) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.size(40.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(tx.category.icon(), contentDescription = null, modifier = Modifier.size(22.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(tx.category.label(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val sub = if (tx.note.isNotBlank()) "${tx.note} · ${tx.dateMillis.toDateText()}" else tx.dateMillis.toDateText()
                                        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(tx.amount.formatSignedMoney(tx.type, tx.currency), color = color, fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { onDeleteClick(tx) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.home_delete_desc))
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

@Preview(showBackground = true)
@Composable
private fun HomePreview() {
    MyBudgetTheme {
        HomeScreen(HomeUiState.Success(0.0, 0.0, 0.0, "KZT", emptyList(), 0), remember { SnackbarHostState() }, {}, {}, {})
    }
}
