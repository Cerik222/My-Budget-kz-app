package kz.mybudget.ui.profile

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kz.mybudget.R
import kz.mybudget.data.repository.SettingsRepository
import kz.mybudget.ui.AppViewModelProvider
import kz.mybudget.ui.components.CurrencyPicker
import kz.mybudget.ui.theme.MyBudgetTheme

/** 12-дәріс: баптаулар StateFlow-ы және сақталғанын хабарлайтын бір реттік SharedFlow оқиғасы. */
class ProfileViewModel(
    private val settingsRepository: SettingsRepository
) : ViewModel() {
    val userName: StateFlow<String> = settingsRepository.userName
    val mainCurrency: StateFlow<String> = settingsRepository.mainCurrency

    private val _savedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val savedEvents: SharedFlow<Unit> = _savedEvents.asSharedFlow()

    /** Пайдаланушы атын сақтап, экранға «Сақталды» оқиғасын жібереді. */
    fun onNameChange(name: String) {
        val cleaned = name.trim()
        settingsRepository.setUserName(cleaned)
        _savedEvents.tryEmit(Unit)
    }

    /** Негізгі валютаны сақтап, экранға «Сақталды» оқиғасын жібереді. */
    fun onCurrencyChange(code: String) {
        if (code == settingsRepository.mainCurrency.value) return
        settingsRepository.setMainCurrency(code)
        _savedEvents.tryEmit(Unit)
    }
}

@Composable
fun ProfileRoute(
    viewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val name by viewModel.userName.collectAsStateWithLifecycle()
    val currency by viewModel.mainCurrency.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val savedMessage = stringResource(R.string.profile_saved)

    LaunchedEffect(viewModel) {
        viewModel.savedEvents.collectLatest {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(savedMessage)
        }
    }

    ProfileScreen(
        userName = name,
        mainCurrency = currency,
        snackbarHostState = snackbarHostState,
        onSaveName = viewModel::onNameChange,
        onCurrencyChange = viewModel::onCurrencyChange
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    userName: String,
    mainCurrency: String,
    snackbarHostState: SnackbarHostState,
    onSaveName: (String) -> Unit,
    onCurrencyChange: (String) -> Unit
) {
    var nameInput by rememberSaveable(userName) { mutableStateOf(userName) }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.profile_title)) }) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = { Text(stringResource(R.string.profile_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSaveName(nameInput) }),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onSaveName(nameInput) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.add_save))
            }
            CurrencyPicker(
                selected = mainCurrency,
                label = stringResource(R.string.profile_main_currency),
                onSelect = onCurrencyChange
            )
            Card(Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.profile_offline_note),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

@Preview(name = "Profile Light", showBackground = true)
@Preview(name = "Profile Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ProfileScreenPreview() {
    MyBudgetTheme {
        ProfileScreen(
            userName = "Нұрасыл",
            mainCurrency = "KZT",
            snackbarHostState = remember { SnackbarHostState() },
            onSaveName = {},
            onCurrencyChange = {}
        )
    }
}
