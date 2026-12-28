package kz.mybudget.ui.profile

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kz.mybudget.ui.components.BarysAvatar
import kz.mybudget.ui.components.CurrencyPicker
import kz.mybudget.ui.components.KazakhOyuStrip
import kz.mybudget.ui.components.KazakhOyuWatermark
import kz.mybudget.ui.theme.LocalMoneyColors
import kz.mybudget.ui.theme.MyBudgetTheme
import kz.mybudget.util.LocaleHelper
import kz.mybudget.util.currencySymbol
import kz.mybudget.util.findActivity

/** 12-дәріс: баптаулар StateFlow-ы және сақталғанын хабарлайтын бір реттік SharedFlow оқиғасы. */
class ProfileViewModel(
    private val settingsRepository: SettingsRepository
) : ViewModel() {
    val userName: StateFlow<String> = settingsRepository.userName
    val mainCurrency: StateFlow<String> = settingsRepository.mainCurrency

    private val _savedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val savedEvents: SharedFlow<Unit> = _savedEvents.asSharedFlow()

    fun onNameChange(name: String) {
        val cleaned = name.trim()
        settingsRepository.setUserName(cleaned)
        _savedEvents.tryEmit(Unit)
    }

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
    val context = LocalContext.current
    val currentLanguage = remember { LocaleHelper.getLanguage(context) }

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
        onCurrencyChange = viewModel::onCurrencyChange,
        currentLanguage = currentLanguage,
        onLanguageChange = { lang ->
            // Тілді сақтап, Activity-ді қайта жасаймыз — барлық мәтін жаңа тілде жүктеледі
            if (lang != currentLanguage) {
                LocaleHelper.setLanguage(context, lang)
                context.findActivity()?.recreate()
            }
        }
    )
}

@Composable
fun ProfileScreen(
    userName: String,
    mainCurrency: String,
    snackbarHostState: SnackbarHostState,
    onSaveName: (String) -> Unit,
    onCurrencyChange: (String) -> Unit,
    currentLanguage: String = LocaleHelper.KAZAKH,
    onLanguageChange: (String) -> Unit = {}
) {
    var nameInput by rememberSaveable(userName) { mutableStateOf(userName) }
    val moneyColors = LocalMoneyColors.current
    val displayName = userName.ifBlank { stringResource(R.string.profile_default_user) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Жылы тақырып + Барыс аватары
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        text = stringResource(R.string.nav_profile),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    )
                }
                BarysAvatar(size = 46.dp, borderColor = moneyColors.kazakhGold.copy(alpha = 0.6f))
            }

            // Тек Барыс маскоты бар жылы алтын-крем бас карточка (фонсыз, қозысыз!)
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = moneyColors.kazakhGoldContainer),
                border = BorderStroke(1.2.dp, moneyColors.kazakhGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    KazakhOyuWatermark(
                        modifier = Modifier.align(Alignment.TopEnd).size(110.dp),
                        tint = moneyColors.kazakhGold,
                        alpha = 0.16f
                    )
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(R.drawable.mascot_barys_full),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.height(112.dp).width(78.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = "MY BUDGET KZ",
                                    style = MaterialTheme.typography.labelSmall,
                                    letterSpacing = 1.4.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = moneyColors.expense
                                )
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.profile_mascot_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    color = moneyColors.espressoCard,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "${stringResource(R.string.profile_main_currency)}: $mainCurrency (${mainCurrency.currencySymbol()})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFF5C542),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                        KazakhOyuStrip(
                            tint = moneyColors.kazakhGold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            alpha = 0.55f
                        )
                    }
                }
            }

            // Тіл ауыстыру бөлімі (Қазақша / Русский / English)
            Text(
                text = stringResource(R.string.profile_language_header),
                style = MaterialTheme.typography.labelMedium,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = moneyColors.warmPill,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                Triple(LocaleHelper.KAZAKH, "🇰🇿", stringResource(R.string.lang_kk)),
                                Triple(LocaleHelper.RUSSIAN, "🇷🇺", stringResource(R.string.lang_ru)),
                                Triple(LocaleHelper.ENGLISH, "🇬🇧", stringResource(R.string.lang_en))
                            ).forEach { (code, flag, title) ->
                                val selected = code == currentLanguage
                                Surface(
                                    color = if (selected) moneyColors.cardSurface else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp),
                                    shadowElevation = if (selected) 1.dp else 0.dp,
                                    border = if (selected) BorderStroke(1.dp, moneyColors.kazakhGold.copy(alpha = 0.6f)) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onLanguageChange(code) }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(text = flag, fontSize = 20.sp)
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.profile_language_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Баптаулар бөлімі тақырыбы
            Text(
                text = stringResource(R.string.profile_settings_header),
                style = MaterialTheme.typography.labelMedium,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Баптаулар карточкасы
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text(stringResource(R.string.profile_name)) },
                        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onSaveName(nameInput) }),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSaveName(nameInput) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.add_save),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    CurrencyPicker(
                        selected = mainCurrency,
                        label = stringResource(R.string.profile_main_currency),
                        onSelect = onCurrencyChange
                    )
                }
            }

            // Offline-first ақпарат карточкасы
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = moneyColors.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = moneyColors.incomeContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = moneyColors.income,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = stringResource(R.string.profile_offline_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.profile_offline_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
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
            userName = "Бақытбек",
            mainCurrency = "KZT",
            snackbarHostState = remember { SnackbarHostState() },
            onSaveName = {},
            onCurrencyChange = {}
        )
    }
}
