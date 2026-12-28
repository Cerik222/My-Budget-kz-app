package kz.mybudget.ui.rates

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kz.mybudget.domain.model.Currencies
import kz.mybudget.domain.model.CurrencyRate
import kz.mybudget.domain.model.RefreshResult
import kz.mybudget.ui.AppViewModelProvider
import kz.mybudget.ui.components.CurrencyPicker
import kz.mybudget.ui.components.EmptyView
import kz.mybudget.ui.components.ErrorView
import kz.mybudget.ui.components.KazakhOyuStrip
import kz.mybudget.ui.components.LoadingView
import kz.mybudget.ui.components.message
import kz.mybudget.ui.theme.LocalMoneyColors
import kz.mybudget.ui.theme.MyBudgetTheme
import kz.mybudget.util.currencySymbol
import kz.mybudget.util.formatMoney
import kz.mybudget.util.toAmountOrNull
import kz.mybudget.util.toDateTimeText

private const val RATES_SOURCE_URL = "https://www.exchangerate-api.com"

enum class RatesFilter { MAIN, ALL }

/** 12 және 13-дәріс: debounce(300) + distinctUntilChanged + offline-first Room + SharedFlow қатесі. */
sealed class RatesUiState {
    data object Loading : RatesUiState()
    data class Error(val error: AppError) : RatesUiState()
    data class Success(
        val items: List<CurrencyRate>,
        val allRates: List<CurrencyRate>,
        val selectedFilter: RatesFilter,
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

    private val _filter = MutableStateFlow(RatesFilter.MAIN)
    val filter: StateFlow<RatesFilter> = _filter.asStateFlow()

    private val isRefreshing = MutableStateFlow(false)
    private val lastError = MutableStateFlow<AppError?>(null)

    private val _errorEvents = MutableSharedFlow<AppError>(extraBufferCapacity = 1)
    val errorEvents: SharedFlow<AppError> = _errorEvents.asSharedFlow()

    val uiState: StateFlow<RatesUiState> = combine(
        ratesRepository.observeRates(),
        _query.debounce(300).distinctUntilChanged(),
        _filter,
        isRefreshing,
        lastError
    ) { rates, q, selectedFilter, refreshing, err ->
        if (rates.isEmpty() && refreshing) return@combine RatesUiState.Loading
        if (rates.isEmpty() && err != null) return@combine RatesUiState.Error(err)

        val byFilter = when (selectedFilter) {
            RatesFilter.MAIN -> rates.filter { it.code in Currencies.supported }
            RatesFilter.ALL -> rates
        }
        val filtered = if (q.isBlank()) {
            byFilter
        } else {
            byFilter.filter { it.code.contains(q.trim(), ignoreCase = true) }
        }
        val updatedAt = rates.maxOfOrNull { it.updatedAtMillis } ?: 0L
        val stale = updatedAt > 0L && (nowProvider() - updatedAt) > DAY_MILLIS

        RatesUiState.Success(
            items = filtered,
            allRates = rates,
            selectedFilter = selectedFilter,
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

    fun onFilterChange(value: RatesFilter) {
        _filter.value = value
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
        onFilterChange = viewModel::onFilterChange,
        onRefresh = viewModel::refresh
    )
}

@Composable
fun RatesScreen(
    uiState: RatesUiState,
    query: String,
    snackbarHostState: SnackbarHostState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (RatesFilter) -> Unit,
    onRefresh: () -> Unit
) {
    var convAmount by rememberSaveable { mutableStateOf("100") }
    var fromCurrency by rememberSaveable { mutableStateOf("USD") }
    var toCurrency by rememberSaveable { mutableStateOf("KZT") }
    val moneyColors = LocalMoneyColors.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).statusBarsPadding()) {
            // Жылы тақырып + жаңарту батырмасы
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
                        text = stringResource(R.string.rates_title),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    )
                }
                Surface(
                    color = moneyColors.cardSurface,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.size(44.dp)
                ) {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.rates_refresh),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            when (uiState) {
                RatesUiState.Loading -> LoadingView()
                is RatesUiState.Error -> ErrorView(
                    message = if (uiState.error == AppError.NO_INTERNET) {
                        stringResource(R.string.err_no_internet_empty)
                    } else {
                        uiState.error.message()
                    },
                    onRetry = onRefresh
                )
                is RatesUiState.Success -> {
                    if (uiState.isRefreshing) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (uiState.isStale) {
                            item(key = "stale") {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.rates_stale),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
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

                                Card(
                                    shape = RoundedCornerShape(26.dp),
                                    colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
                                    border = BorderStroke(1.dp, moneyColors.kazakhGold.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        KazakhOyuStrip(tint = moneyColors.kazakhGold, alpha = 0.55f)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                color = moneyColors.warmPill,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Filled.CurrencyExchange,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                text = stringResource(R.string.rates_converter_title),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }

                                        OutlinedTextField(
                                            value = convAmount,
                                            onValueChange = { convAmount = it },
                                            label = { Text(stringResource(R.string.add_amount_label)) },
                                            shape = RoundedCornerShape(16.dp),
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CurrencyPicker(
                                                selected = fromCurrency,
                                                label = stringResource(R.string.rates_from),
                                                onSelect = { fromCurrency = it },
                                                modifier = Modifier.weight(1f)
                                            )
                                            Surface(
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = CircleShape,
                                                modifier = Modifier.size(42.dp)
                                            ) {
                                                IconButton(onClick = {
                                                    val tmp = fromCurrency
                                                    fromCurrency = toCurrency
                                                    toCurrency = tmp
                                                }) {
                                                    Icon(
                                                        imageVector = Icons.Filled.SwapHoriz,
                                                        contentDescription = null,
                                                        tint = Color.White
                                                    )
                                                }
                                            }
                                            CurrencyPicker(
                                                selected = toCurrency,
                                                label = stringResource(R.string.rates_to),
                                                onSelect = { toCurrency = it },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        if (converted != null) {
                                            Surface(
                                                color = moneyColors.incomeContainer,
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.rates_result, converted.formatMoney(toCurrency)),
                                                    fontSize = 18.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = moneyColors.income,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                                )
                                            }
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
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                shape = RoundedCornerShape(18.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedContainerColor = moneyColors.cardSurface,
                                    focusedContainerColor = moneyColors.cardSurface
                                ),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        item(key = "filter") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = uiState.selectedFilter == RatesFilter.MAIN,
                                        onClick = { onFilterChange(RatesFilter.MAIN) },
                                        shape = RoundedCornerShape(14.dp),
                                        label = { Text(stringResource(R.string.rates_filter_main), fontWeight = FontWeight.SemiBold) }
                                    )
                                    FilterChip(
                                        selected = uiState.selectedFilter == RatesFilter.ALL,
                                        onClick = { onFilterChange(RatesFilter.ALL) },
                                        shape = RoundedCornerShape(14.dp),
                                        label = { Text(stringResource(R.string.rates_filter_all), fontWeight = FontWeight.SemiBold) }
                                    )
                                }
                                if (uiState.updatedAtMillis > 0L) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = uiState.updatedAtMillis.toDateTimeText(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (uiState.allRates.isNotEmpty()) {
                            item(key = "source") {
                                val uriHandler = LocalUriHandler.current
                                Text(
                                    text = stringResource(R.string.rates_source),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    textDecoration = TextDecoration.Underline,
                                    modifier = Modifier.clickable { uriHandler.openUri(RATES_SOURCE_URL) }
                                )
                            }
                        }

                        if (uiState.items.isEmpty()) {
                            item(key = "empty") {
                                val isSearchEmpty = uiState.allRates.isNotEmpty()
                                Card(
                                    shape = RoundedCornerShape(24.dp),
                                    colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    EmptyView(
                                        title = stringResource(
                                            if (isSearchEmpty) R.string.rates_search_empty_title else R.string.rates_empty_title
                                        ),
                                        text = stringResource(
                                            if (isSearchEmpty) R.string.rates_search_empty_text else R.string.rates_empty_text
                                        ),
                                        modifier = Modifier.fillMaxWidth().height(210.dp)
                                    )
                                }
                            }
                        } else {
                            items(uiState.items, key = { it.code }) { rate ->
                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = moneyColors.warmPill,
                                            shape = CircleShape,
                                            modifier = Modifier.size(42.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = rate.code.currencySymbol().take(3),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = rate.code,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "1 USD → ${rate.code}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = rate.perUsd.formatMoney(rate.code),
                                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary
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

@Preview(name = "Rates Light", showBackground = true)
@Preview(name = "Rates Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RatesScreenPreview() {
    val sampleRates = listOf(
        CurrencyRate("KZT", 518.5, 1_735_084_951_000L),
        CurrencyRate("EUR", 0.96, 1_735_084_951_000L),
        CurrencyRate("RUB", 99.4, 1_735_084_951_000L),
        CurrencyRate("USD", 1.0, 1_735_084_951_000L)
    )
    MyBudgetTheme {
        RatesScreen(
            uiState = RatesUiState.Success(
                items = sampleRates,
                allRates = sampleRates,
                selectedFilter = RatesFilter.MAIN,
                isRefreshing = false,
                isStale = false,
                updatedAtMillis = 1_735_084_951_000L
            ),
            query = "",
            snackbarHostState = remember { SnackbarHostState() },
            onQueryChange = {},
            onFilterChange = {},
            onRefresh = {}
        )
    }
}
