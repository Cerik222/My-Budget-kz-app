package kz.mybudget.ui.add

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
    val categories = Category.forType(uiState.type)

    fun appendDigits(token: String) {
        val current = uiState.amountInput
        if (current.length >= 11) return
        if (token == ".") {
            if (current.contains(".")) return
            onAmountChange(if (current.isEmpty()) "0." else "$current.")
            return
        }
        val next = if (current == "0") token else current + token
        onAmountChange(next)
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
        ) {
            // Жоғарғы тақырып жолағы
            Box(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.back))
                }
                Text(
                    text = stringResource(if (uiState.isEditing) R.string.edit_transaction else R.string.add_transaction),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // Жоғарғы бөлік: Шығыс/Кіріс ауыстырғышы + 3 бағанды санат торы + ескертпе
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Жылы беж сегментті Шығыс / Кіріс ауыстырғышы
                Surface(
                    color = moneyColors.warmPill,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TypeSegmentItem(
                            label = stringResource(R.string.home_expense),
                            icon = Icons.Filled.ArrowUpward,
                            selected = uiState.type == TransactionType.EXPENSE,
                            accentColor = moneyColors.expense,
                            onClick = { onTypeChange(TransactionType.EXPENSE) },
                            modifier = Modifier.weight(1f)
                        )
                        TypeSegmentItem(
                            label = stringResource(R.string.home_income),
                            icon = Icons.Filled.ArrowDownward,
                            selected = uiState.type == TransactionType.INCOME,
                            accentColor = moneyColors.income,
                            onClick = { onTypeChange(TransactionType.INCOME) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Санат тақырыбы
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.add_category).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.3.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = uiState.category.label(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = activeAccent
                    )
                }

                // 3 бағанды санаттар торы (таза Compose Row + chunked)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.chunked(3).forEach { rowCats ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowCats.forEach { cat ->
                                val isSelected = uiState.category == cat
                                val catAccent = cat.accentColor()
                                Surface(
                                    color = if (isSelected) catAccent.copy(alpha = 0.12f) else moneyColors.cardSurface,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) catAccent else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onCategoryChange(cat) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = cat.icon(),
                                            contentDescription = null,
                                            tint = if (isSelected) catAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = cat.label(),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            repeat(3 - rowCats.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                // Ескертпе өрісі
                OutlinedTextField(
                    value = uiState.note,
                    onValueChange = onNoteChange,
                    placeholder = { Text(stringResource(R.string.add_note)) },
                    leadingIcon = { Icon(Icons.Filled.EditNote, contentDescription = null) },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = moneyColors.cardSurface,
                        focusedContainerColor = moneyColors.cardSurface
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Төменгі кіріктірілген калькулятор-пернетақта панелі
            Surface(
                color = moneyColors.cardSurface,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                shadowElevation = 12.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Сома және Валюта таңдау жолағы
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.add_amount_label).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                letterSpacing = 1.2.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val shown = uiState.amountInput.ifBlank { "0" }
                            Text(
                                text = "${uiState.currency.currencySymbol()} $shown",
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = activeAccent,
                                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val errText = when (uiState.amountError) {
                                AmountError.EMPTY -> stringResource(R.string.add_amount_err_empty)
                                AmountError.NOT_POSITIVE -> stringResource(R.string.add_amount_err_positive)
                                null -> null
                            }
                            if (errText != null) {
                                Text(
                                    text = errText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        CompactCurrencyPill(
                            selected = uiState.currency,
                            onSelect = onCurrencyChange
                        )
                    }

                    // 4x4 тактильді цифрлық пернетақта
                    val padSpacing = 8.dp
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(padSpacing)) {
                        KeypadButton("1", { appendDigits("1") }, Modifier.weight(1f))
                        KeypadButton("2", { appendDigits("2") }, Modifier.weight(1f))
                        KeypadButton("3", { appendDigits("3") }, Modifier.weight(1f))
                        KeypadActionButton(
                            onClick = {
                                if (uiState.amountInput.isNotEmpty()) {
                                    onAmountChange(uiState.amountInput.dropLast(1))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(padSpacing)) {
                        KeypadButton("4", { appendDigits("4") }, Modifier.weight(1f))
                        KeypadButton("5", { appendDigits("5") }, Modifier.weight(1f))
                        KeypadButton("6", { appendDigits("6") }, Modifier.weight(1f))
                        KeypadButton("C", { onAmountChange("") }, Modifier.weight(1f), isAccent = true)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(padSpacing)) {
                        KeypadButton("7", { appendDigits("7") }, Modifier.weight(1f))
                        KeypadButton("8", { appendDigits("8") }, Modifier.weight(1f))
                        KeypadButton("9", { appendDigits("9") }, Modifier.weight(1f))
                        KeypadButton("000", { appendDigits("000") }, Modifier.weight(1f), isAccent = true)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(padSpacing)) {
                        KeypadButton(".", { appendDigits(".") }, Modifier.weight(1f))
                        KeypadButton("0", { appendDigits("0") }, Modifier.weight(1f))
                        Surface(
                            color = if (uiState.isSaving) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(2f)
                                .height(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(enabled = !uiState.isSaving, onClick = onSaveClick)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = stringResource(if (uiState.isEditing) R.string.add_update else R.string.add_save).uppercase(),
                                    style = MaterialTheme.typography.titleSmall,
                                    letterSpacing = 0.8.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactCurrencyPill(
    selected: String,
    onSelect: (String) -> Unit
) {
    val moneyColors = LocalMoneyColors.current
    var expanded by rememberSaveable { mutableStateOf(false) }

    Box {
        Surface(
            color = moneyColors.warmPill,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable { expanded = true }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$selected · ${selected.currencySymbol()}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            Currencies.supported.forEach { code ->
                DropdownMenuItem(
                    text = { Text("${code.currencySymbol()}  $code", fontWeight = FontWeight.Medium) },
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
private fun KeypadButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAccent: Boolean = false
) {
    val moneyColors = LocalMoneyColors.current
    Surface(
        color = if (isAccent) moneyColors.kazakhGoldContainer else moneyColors.warmPill,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = if (label.length > 2) 16.sp else 20.sp,
                fontWeight = FontWeight.Bold,
                color = if (isAccent) moneyColors.kazakhGold else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun KeypadActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val moneyColors = LocalMoneyColors.current
    Surface(
        color = moneyColors.warmPill,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun TypeSegmentItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    val bg by animateColorAsState(
        targetValue = if (selected) moneyColors.cardSurface else Color.Transparent,
        label = "typeBg"
    )
    Surface(
        color = bg,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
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
