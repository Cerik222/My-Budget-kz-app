package kz.mybudget.ui.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.mybudget.R
import kz.mybudget.data.repository.SettingsRepository
import kz.mybudget.data.repository.TransactionRepository
import kz.mybudget.domain.model.Category
import kz.mybudget.domain.model.Currencies
import kz.mybudget.domain.model.Transaction
import kz.mybudget.domain.model.TransactionType
import kz.mybudget.ui.AppViewModelProvider
import kz.mybudget.ui.components.CurrencyPicker
import kz.mybudget.ui.components.icon
import kz.mybudget.ui.components.label
import kz.mybudget.util.cleanNote
import kz.mybudget.util.isValidCurrencyCode
import kz.mybudget.util.toAmountOrNull

enum class AmountError { EMPTY, NOT_POSITIVE }

data class AddTransactionUiState(
    val editingId: Long = 0L,
    val originalDateMillis: Long? = null,
    val type: TransactionType = TransactionType.EXPENSE,
    val amountInput: String = "",
    val currency: String = Currencies.DEFAULT,
    val category: Category = Category.FOOD,
    val note: String = "",
    val amountError: AmountError? = null,
    val isSaving: Boolean = false
) {
    val isEditing: Boolean get() = editingId != 0L
}

sealed interface AddTransactionEvent {
    data object Saved : AddTransactionEvent
}

class AddTransactionViewModel(
    private val transactionRepository: TransactionRepository,
    settingsRepository: SettingsRepository,
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AddTransactionUiState(
            currency = settingsRepository.mainCurrency.value.takeIf { it.isValidCurrencyCode() } ?: Currencies.DEFAULT,
            category = Category.forType(TransactionType.EXPENSE).first()
        )
    )
    val uiState: StateFlow<AddTransactionUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AddTransactionEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<AddTransactionEvent> = _events.asSharedFlow()

    private var loadedId: Long? = null

    /** Бар операцияны өңдеу үшін дерекқордан жүктеу (13-дәріс). */
    fun loadForEdit(id: Long) {
        if (id <= 0L || loadedId == id) return
        loadedId = id
        viewModelScope.launch {
            val existing = transactionRepository.getById(id) ?: return@launch
            val formattedAmount = if (existing.amount == existing.amount.toLong().toDouble()) {
                existing.amount.toLong().toString()
            } else {
                existing.amount.toString()
            }
            _uiState.update {
                it.copy(
                    editingId = existing.id,
                    originalDateMillis = existing.dateMillis,
                    type = existing.type,
                    amountInput = formattedAmount,
                    currency = existing.currency,
                    category = existing.category,
                    note = existing.note,
                    amountError = null
                )
            }
        }
    }

    fun onTypeChange(type: TransactionType) {
        _uiState.update { state ->
            val cat = if (state.category.type == type) state.category else Category.forType(type).first()
            state.copy(type = type, category = cat)
        }
    }

    fun onAmountChange(input: String) = _uiState.update { it.copy(amountInput = input, amountError = null) }
    fun onCurrencyChange(code: String) {
        if (code.isValidCurrencyCode()) _uiState.update { it.copy(currency = code.trim().uppercase()) }
    }
    fun onCategoryChange(cat: Category) = _uiState.update { it.copy(category = cat) }
    fun onNoteChange(note: String) = _uiState.update { it.copy(note = note) }

    fun save() {
        val state = _uiState.value
        if (state.isSaving) return
        val error = when {
            state.amountInput.isBlank() -> AmountError.EMPTY
            else -> {
                val amount = state.amountInput.toAmountOrNull()
                if (amount == null || amount <= 0.0) AmountError.NOT_POSITIVE else null
            }
        }
        if (error != null) {
            _uiState.update { it.copy(amountError = error) }
            return
        }
        val amount = state.amountInput.toAmountOrNull() ?: return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                transactionRepository.add(
                    Transaction(
                        id = state.editingId,
                        amount = amount,
                        currency = state.currency,
                        type = state.type,
                        category = state.category,
                        note = state.note.cleanNote(),
                        dateMillis = state.originalDateMillis ?: nowProvider()
                    )
                )
                _events.emit(AddTransactionEvent.Saved)
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }
}

@Composable
fun AddTransactionRoute(
    onBack: () -> Unit,
    transactionId: Long = 0L,
    viewModel: AddTransactionViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(transactionId) {
        if (transactionId > 0L) viewModel.loadForEdit(transactionId)
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { if (it is AddTransactionEvent.Saved) onBack() }
    }
    AddTransactionScreen(
        uiState = uiState,
        onBack = onBack,
        onTypeChange = viewModel::onTypeChange,
        onAmountChange = viewModel::onAmountChange,
        onCurrencyChange = viewModel::onCurrencyChange,
        onCategoryChange = viewModel::onCategoryChange,
        onNoteChange = viewModel::onNoteChange,
        onSaveClick = viewModel::save
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTransactionScreen(
    uiState: AddTransactionUiState,
    onBack: () -> Unit,
    onTypeChange: (TransactionType) -> Unit,
    onAmountChange: (String) -> Unit,
    onCurrencyChange: (String) -> Unit,
    onCategoryChange: (Category) -> Unit,
    onNoteChange: (String) -> Unit,
    onSaveClick: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (uiState.isEditing) R.string.edit_transaction else R.string.add_transaction
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilterChip(
                    selected = uiState.type == TransactionType.EXPENSE,
                    onClick = { onTypeChange(TransactionType.EXPENSE) },
                    label = { Text(stringResource(R.string.home_expense)) },
                    leadingIcon = if (uiState.type == TransactionType.EXPENSE) { { Icon(Icons.Filled.Check, null, Modifier.size(18.dp)) } } else null,
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = uiState.type == TransactionType.INCOME,
                    onClick = { onTypeChange(TransactionType.INCOME) },
                    label = { Text(stringResource(R.string.home_income)) },
                    leadingIcon = if (uiState.type == TransactionType.INCOME) { { Icon(Icons.Filled.Check, null, Modifier.size(18.dp)) } } else null,
                    modifier = Modifier.weight(1f)
                )
            }

            val errText = when (uiState.amountError) {
                AmountError.EMPTY -> stringResource(R.string.add_amount_err_empty)
                AmountError.NOT_POSITIVE -> stringResource(R.string.add_amount_err_positive)
                null -> null
            }
            OutlinedTextField(
                value = uiState.amountInput,
                onValueChange = onAmountChange,
                label = { Text(stringResource(R.string.add_amount_label)) },
                placeholder = { Text(stringResource(R.string.add_amount_hint)) },
                singleLine = true,
                isError = errText != null,
                supportingText = errText?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            CurrencyPicker(
                selected = uiState.currency,
                label = stringResource(R.string.add_currency),
                onSelect = onCurrencyChange
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.add_category), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Category.forType(uiState.type).forEach { cat ->
                        FilterChip(
                            selected = uiState.category == cat,
                            onClick = { onCategoryChange(cat) },
                            label = { Text(cat.label()) },
                            leadingIcon = { Icon(cat.icon(), contentDescription = null, modifier = Modifier.size(18.dp)) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = uiState.note,
                onValueChange = onNoteChange,
                label = { Text(stringResource(R.string.add_note)) },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onSaveClick,
                enabled = !uiState.isSaving,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(stringResource(if (uiState.isEditing) R.string.add_update else R.string.add_save))
            }
        }
    }
}
