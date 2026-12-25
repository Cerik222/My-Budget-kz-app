package kz.mybudget.ui.rates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.mybudget.R
import kz.mybudget.data.repository.RatesRepository
import kz.mybudget.domain.CurrencyConverter
import kz.mybudget.domain.model.AppError
import kz.mybudget.domain.model.CurrencyRate
import kz.mybudget.domain.model.RefreshResult
import kz.mybudget.ui.AppViewModelProvider
import kz.mybudget.ui.components.CurrencyPicker
import kz.mybudget.ui.components.EmptyView
import kz.mybudget.ui.components.ErrorView
import kz.mybudget.ui.components.LoadingView
import kz.mybudget.ui.components.message
import kz.mybudget.util.formatMoney
import kz.mybudget.util.toAmountOrNull
import kz.mybudget.util.toDateTimeText

/** 12 және 13-дәріс: debounce(300) + distinctUntilChanged + offline-first Room + SharedFlow қатесі. */
sealed class RatesUiState {
    data object Loading : RatesUiState()
    data class Error(val error: AppError) : RatesUiState()
    data class Success(
        val items: List<CurrencyRate>,
        val allRates: List<CurrencyRate>,
        val isRefreshing: Boolean,
        val isStale: Boolean,
        val updatedAtMillis: Long
    ) : RatesUiState()
}

@OptIn(FlowPreview::class)
class RatesViewModel(
    private val ratesRepository: RatesRepository,
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val isRefreshing = MutableStateFlow(false)
    private val lastError = MutableStateFlow<AppError?>(null)

    private val _errorEvents = MutableSharedFlow<AppError>(extraBufferCapacity = 1)
    val errorEvents: SharedFlow<AppError> = _errorEvents.asSharedFlow()

    val uiState: StateFlow<RatesUiState> = combine(
        ratesRepository.observeRates(),
        _query.debounce(300).distinctUntilChanged(),
        isRefreshing,
        lastError
    ) { rates, q, refreshing, err ->
        if (rates.isEmpty() && refreshing) return@combine RatesUiState.Loading
        if (rates.isEmpty() && err != null) return@combine RatesUiState.Error(err)

        val filtered = if (q.isBlank()) rates else rates.filter { it.code.contains(q.trim(), ignoreCase = true) }
        val updatedAt = rates.maxOfOrNull { it.updatedAtMillis } ?: 0L
        val stale = updatedAt > 0L && (nowProvider() - updatedAt) > DAY_MILLIS

        RatesUiState.Success(
            items = filtered,
            allRates = rates,
            isRefreshing = refreshing,
            isStale = stale,
            updatedAtMillis = updatedAt
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RatesUiState.Loading)

    init {
        refresh()
    }

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun refresh() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            when (val res = ratesRepository.refresh()) {
                is RefreshResult.Success -> lastError.value = null
                is RefreshResult.Failure -> {
                    lastError.value = res.error
                    _errorEvents.emit(res.error)
                }
            }
            isRefreshing.value = false
        }
    }

    private companion object {
        const val DAY_MILLIS = 24L * 60 * 60 * 1000
    }
}

@Composable
fun RatesRoute(
    viewModel: RatesViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val noInternetMsg = AppError.NO_INTERNET.message()
    val timeoutMsg = AppError.TIMEOUT.message()
    val serverMsg = AppError.SERVER.message()
    val emptyMsg = AppError.EMPTY_RESPONSE.message()
    val unknownMsg = AppError.UNKNOWN.message()

    LaunchedEffect(viewModel) {
        viewModel.errorEvents.collect { err ->
            val msg = when (err) {
                AppError.NO_INTERNET -> noInternetMsg
                AppError.TIMEOUT -> timeoutMsg
                AppError.SERVER -> serverMsg
                AppError.EMPTY_RESPONSE -> emptyMsg
                AppError.UNKNOWN -> unknownMsg
            }
            snackbarHostState.showSnackbar(msg)
        }
    }

    RatesScreen(
        uiState = uiState,
        query = query,
        snackbarHostState = snackbarHostState,
        onQueryChange = viewModel::onQueryChange,
        onRefresh = viewModel::refresh
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RatesScreen(
    uiState: RatesUiState,
    query: String,
    snackbarHostState: SnackbarHostState,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit
) {
    var convAmount by rememberSaveable { mutableStateOf("100") }
    var fromCurrency by rememberSaveable { mutableStateOf("USD") }
    var toCurrency by rememberSaveable { mutableStateOf("KZT") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.rates_title)) },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.rates_refresh))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        when (uiState) {
            RatesUiState.Loading -> LoadingView(Modifier.padding(padding))
            is RatesUiState.Error -> ErrorView(
                message = uiState.error.message(),
                onRetry = onRefresh,
                modifier = Modifier.padding(padding)
            )
            is RatesUiState.Success -> {
                Column(Modifier.fillMaxSize().padding(padding)) {
                    if (uiState.isRefreshing) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (uiState.isStale) {
                            item(key = "stale") {
                                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
                                    Text(
                                        text = stringResource(R.string.rates_stale),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.fillMaxWidth().padding(12.dp)
                                    )
                                }
                            }
                        }

                        if (uiState.allRates.isNotEmpty()) {
                            item(key = "converter") {
                                val ratesMap = remember(uiState.allRates) { CurrencyConverter.ratesMap(uiState.allRates) }
                                val parsed = convAmount.toAmountOrNull()
                                val converted = parsed?.let { CurrencyConverter.convert(it, fromCurrency, toCurrency, ratesMap) }

                                ElevatedCard(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(stringResource(R.string.rates_converter_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        OutlinedTextField(
                                            value = convAmount,
                                            onValueChange = { convAmount = it },
                                            label = { Text(stringResource(R.string.add_amount_label)) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            CurrencyPicker(fromCurrency, stringResource(R.string.rates_from), { fromCurrency = it }, Modifier.weight(1f))
                                            IconButton(onClick = {
                                                val tmp = fromCurrency
                                                fromCurrency = toCurrency
                                                toCurrency = tmp
                                            }) {
                                                Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                                            }
                                            CurrencyPicker(toCurrency, stringResource(R.string.rates_to), { toCurrency = it }, Modifier.weight(1f))
                                        }
                                        if (converted != null) {
                                            Text(
                                                text = stringResource(R.string.rates_result, converted.formatMoney(toCurrency)),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "search") {
                            OutlinedTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                label = { Text(stringResource(R.string.rates_search)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (uiState.updatedAtMillis > 0L) {
                            item(key = "updated") {
                                Text(
                                    text = stringResource(R.string.rates_updated, uiState.updatedAtMillis.toDateTimeText()),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (uiState.items.isEmpty()) {
                            item(key = "empty") {
                                EmptyView(
                                    title = stringResource(R.string.rates_empty_title),
                                    text = stringResource(R.string.rates_empty_text),
                                    modifier = Modifier.fillMaxWidth().height(200.dp)
                                )
                            }
                        } else {
                            items(uiState.items, key = { it.code }) { rate ->
                                Card(Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("1 USD", fontWeight = FontWeight.Medium)
                                        Spacer(Modifier.width(8.dp))
                                        Text(rate.perUsd.formatMoney(rate.code), fontWeight = FontWeight.Bold)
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
