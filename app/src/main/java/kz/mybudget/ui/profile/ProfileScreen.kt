package kz.mybudget.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.StateFlow
import kz.mybudget.R
import kz.mybudget.data.repository.SettingsRepository
import kz.mybudget.ui.AppViewModelProvider
import kz.mybudget.ui.components.CurrencyPicker

class ProfileViewModel(
    private val settingsRepository: SettingsRepository
) : ViewModel() {
    val userName: StateFlow<String> = settingsRepository.userName
    val mainCurrency: StateFlow<String> = settingsRepository.mainCurrency

    fun onNameChange(name: String) = settingsRepository.setUserName(name)
    fun onCurrencyChange(code: String) = settingsRepository.setMainCurrency(code)
}

@Composable
fun ProfileRoute(
    viewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val name by viewModel.userName.collectAsStateWithLifecycle()
    val currency by viewModel.mainCurrency.collectAsStateWithLifecycle()
    ProfileScreen(name, currency, viewModel::onNameChange, viewModel::onCurrencyChange)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    userName: String,
    mainCurrency: String,
    onNameChange: (String) -> Unit,
    onCurrencyChange: (String) -> Unit
) {
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.profile_title)) }) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = userName,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.profile_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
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
