package kz.mybudget.ui.add

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kz.mybudget.ui.components.accentColor
import kz.mybudget.ui.components.icon
import kz.mybudget.ui.components.label
import kz.mybudget.ui.theme.LocalMoneyColors
import kz.mybudget.ui.theme.MyBudgetTheme
import kz.mybudget.util.cleanNote
import kz.mybudget.util.currencySymbol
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
    val moneyColors = LocalMoneyColors.current
    val activeAccent = if (uiState.type == TransactionType.INCOME) moneyColors.income else moneyColors.expense

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Text(
                        text = stringResource(
                            if (uiState.isEditing) R.string.edit_transaction else R.string.add_transaction
                        ),
                        fontWeight = FontWeight.ExtraBold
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
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Шығыс / Кіріс сегментті ауыстырғышы
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TypeSegmentItem(
                        label = stringResource(R.string.home_expense),
                        icon = Icons.Filled.ArrowUpward,
                        selected = uiState.type == TransactionType.EXPENSE,
                        selectedColor = moneyColors.expense,
                        onClick = { onTypeChange(TransactionType.EXPENSE) },
                        modifier = Modifier.weight(1f)
                    )
                    TypeSegmentItem(
                        label = stringResource(R.string.home_income),
                        icon = Icons.Filled.ArrowDownward,
                        selected = uiState.type == TransactionType.INCOME,
                        selectedColor = moneyColors.income,
                        onClick = { onTypeChange(TransactionType.INCOME) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Сома және валюта карточкасы
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                        trailingIcon = {
                            Text(
                                text = uiState.currency.currencySymbol(),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = activeAccent,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                        },
                        textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        shape = RoundedCornerShape(16.dp),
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
                }
            }

            // Санат таңдау карточкасы
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.add_category),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Category.forType(uiState.type).forEach { cat ->
                            val isSelected = uiState.category == cat
                            val catColor = cat.accentColor()
                            FilterChip(
                                selected = isSelected,
                                onClick = { onCategoryChange(cat) },
                                shape = RoundedCornerShape(14.dp),
                                label = {
                                    Text(
                                        text = cat.label(),
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = cat.icon(),
                                        contentDescription = null,
                                        tint = if (isSelected) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = catColor.copy(alpha = 0.16f),
                                    selectedLabelColor = MaterialTheme.colorScheme.onSurface
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    selectedBorderColor = catColor,
                                    selectedBorderWidth = 1.5.dp
                                )
                            )
                        }
                    }
                }
            }

            // Ескертпе өрісі
            OutlinedTextField(
                value = uiState.note,
                onValueChange = onNoteChange,
                label = { Text(stringResource(R.string.add_note)) },
                leadingIcon = { Icon(Icons.Filled.EditNote, contentDescription = null) },
                shape = RoundedCornerShape(16.dp),
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = onSaveClick,
                enabled = !uiState.isSaving,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = activeAccent,
                    contentColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Text(
                    text = stringResource(if (uiState.isEditing) R.string.add_update else R.string.add_save),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TypeSegmentItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    selectedColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) selectedColor else Color.Transparent,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(name = "Add Light", showBackground = true)
@Preview(name = "Add Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AddTransactionScreenPreview() {
    MyBudgetTheme {
        AddTransactionScreen(
            uiState = AddTransactionUiState(amountInput = "15000", note = "Түскі ас"),
            onBack = {},
            onTypeChange = {},
            onAmountChange = {},
            onCurrencyChange = {},
            onCategoryChange = {},
            onNoteChange = {},
            onSaveClick = {}
        )
    }
}
