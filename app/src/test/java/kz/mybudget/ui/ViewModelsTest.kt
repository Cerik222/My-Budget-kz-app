package kz.mybudget.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kz.mybudget.MainDispatcherRule
import kz.mybudget.data.repository.RatesRepository
import kz.mybudget.data.repository.SettingsRepository
import kz.mybudget.data.repository.TransactionRepository
import kz.mybudget.domain.Period
import kz.mybudget.domain.model.AppError
import kz.mybudget.domain.model.Category
import kz.mybudget.domain.model.CurrencyRate
import kz.mybudget.domain.model.RefreshResult
import kz.mybudget.domain.model.Transaction
import kz.mybudget.domain.model.TransactionType
import kz.mybudget.ui.add.AddTransactionViewModel
import kz.mybudget.ui.add.AmountError
import kz.mybudget.ui.analytics.AnalyticsUiState
import kz.mybudget.ui.analytics.AnalyticsViewModel
import kz.mybudget.ui.home.HomeUiState
import kz.mybudget.ui.home.HomeViewModel
import kz.mybudget.ui.profile.ProfileViewModel
import kz.mybudget.ui.rates.RatesFilter
import kz.mybudget.ui.rates.RatesUiState
import kz.mybudget.ui.rates.RatesViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** 15-дәріс: барлық ViewModel-ді Fake репозиторийлермен және runTest арқылы тексеру. */
@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsTest {

    @get:Rule
    val dispatcherRule = MainDispatcherRule()

    @Test
    fun homeViewModel_computesBalanceAndSupportsUndoDelete() = runTest {
        val tx = Transaction(1, 100.0, "USD", TransactionType.INCOME, Category.SALARY, dateMillis = 100L)
        val txRepo = FakeTxRepo(listOf(tx))
        val vm = HomeViewModel(txRepo, FakeRatesRepo(), FakeSettingsRepo("KZT"))
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        val state = vm.uiState.value as HomeUiState.Success
        assertEquals(50000.0, state.balance, 0.001)

        vm.deleteTransaction(tx)
        assertTrue((vm.uiState.value as HomeUiState.Success).items.isEmpty())

        vm.restoreTransaction(tx)
        assertEquals(1, (vm.uiState.value as HomeUiState.Success).items.size)
        job.cancel()
    }

    @Test
    fun addTransactionViewModel_validatesAndSaves() = runTest {
        val txRepo = FakeTxRepo()
        val vm = AddTransactionViewModel(txRepo, FakeSettingsRepo("KZT"), nowProvider = { 500L })

        vm.save()
        assertEquals(AmountError.EMPTY, vm.uiState.value.amountError)

        vm.onAmountChange("0")
        vm.save()
        assertEquals(AmountError.NOT_POSITIVE, vm.uiState.value.amountError)

        vm.onAmountChange("2 500,50")
        vm.save()
        assertEquals(1, txRepo.items.value.size)
        assertEquals(2500.5, txRepo.items.value.first().amount, 0.001)
    }

    @Test
    fun addTransactionViewModel_rejectsNegativeAndTextAndSwitchesCategory() = runTest {
        val txRepo = FakeTxRepo()
        val vm = AddTransactionViewModel(txRepo, FakeSettingsRepo("KZT"), nowProvider = { 500L })

        vm.onAmountChange("-1500")
        vm.save()
        assertEquals(AmountError.NOT_POSITIVE, vm.uiState.value.amountError)

        vm.onAmountChange("abc")
        vm.save()
        assertEquals(AmountError.NOT_POSITIVE, vm.uiState.value.amountError)
        assertTrue(txRepo.items.value.isEmpty())

        vm.onTypeChange(TransactionType.INCOME)
        assertEquals(TransactionType.INCOME, vm.uiState.value.category.type)
    }

    @Test
    fun addTransactionViewModel_editsExistingTransactionPreservingIdAndDate() = runTest {
        val original = Transaction(
            id = 42L,
            amount = 5000.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            category = Category.FOOD,
            note = "Ескі ескертпе",
            dateMillis = 123456L
        )
        val txRepo = FakeTxRepo(listOf(original))
        val vm = AddTransactionViewModel(txRepo, FakeSettingsRepo("KZT"), nowProvider = { 999999L })

        vm.loadForEdit(42L)
        assertTrue(vm.uiState.value.isEditing)
        assertEquals("5000", vm.uiState.value.amountInput)

        vm.onAmountChange("7500")
        vm.onCategoryChange(Category.TRANSPORT)
        vm.onNoteChange("  Жаңартылған  ")
        vm.save()

        assertEquals(1, txRepo.items.value.size)
        val updated = txRepo.items.value.first()
        assertEquals(42L, updated.id)
        assertEquals(7500.0, updated.amount, 0.001)
        assertEquals(Category.TRANSPORT, updated.category)
        assertEquals("Жаңартылған", updated.note)
        assertEquals(123456L, updated.dateMillis)
    }

    @Test
    fun homeViewModel_countsSkippedWhenCurrencyRateMissing() = runTest {
        val txs = listOf(
            Transaction(1, 10000.0, "KZT", TransactionType.INCOME, Category.SALARY, dateMillis = 200L),
            Transaction(2, 50.0, "UNKNOWN", TransactionType.EXPENSE, Category.FOOD, dateMillis = 100L)
        )
        val vm = HomeViewModel(FakeTxRepo(txs), FakeRatesRepo(), FakeSettingsRepo("KZT"))
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        val state = vm.uiState.value as HomeUiState.Success
        assertEquals(10000.0, state.balance, 0.001)
        assertEquals(1, state.skippedCount)
        job.cancel()
    }

    @Test
    fun analyticsViewModel_switchesPeriod() = runTest {
        val zone = ZoneOffset.UTC
        val dec = LocalDate.of(2026, 12, 25).atStartOfDay(zone).toInstant().toEpochMilli()
        val nov = LocalDate.of(2026, 11, 10).atStartOfDay(zone).toInstant().toEpochMilli()
        val txRepo = FakeTxRepo(
            listOf(Transaction(1, 10000.0, "KZT", TransactionType.EXPENSE, Category.FOOD, dateMillis = nov))
        )
        val vm = AnalyticsViewModel(txRepo, FakeRatesRepo(), FakeSettingsRepo("KZT"), { dec }, zone)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertTrue(vm.uiState.value is AnalyticsUiState.Empty)
        vm.setPeriod(Period.ALL_TIME)
        assertTrue(vm.uiState.value is AnalyticsUiState.Success)
        job.cancel()
    }

    @Test
    fun ratesViewModel_filtersWithDebounceAndHandlesOfflineError() = runTest {
        val ratesRepo = FakeRatesRepo(refreshResult = RefreshResult.Failure(AppError.NO_INTERNET))
        val vm = RatesViewModel(ratesRepo, nowProvider = { 10_000L })
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.onQueryChange("KZT")
        advanceTimeBy(400)
        val state = vm.uiState.value as RatesUiState.Success
        assertEquals(1, state.items.size)
        assertEquals("KZT", state.items.first().code)
        job.cancel()
    }

    @Test
    fun ratesViewModel_switchesMainAndAllFilterAndShowsEmptySearchResult() = runTest {
        val ratesRepo = FakeRatesRepo(
            initialRates = listOf(
                CurrencyRate("USD", 1.0, 5_000L),
                CurrencyRate("KZT", 510.0, 5_000L),
                CurrencyRate("JPY", 155.0, 5_000L)
            )
        )
        val vm = RatesViewModel(ratesRepo, nowProvider = { 10_000L })
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        advanceTimeBy(400)

        // Әдепкі «Негізгі» сүзгісі тек Currencies.supported валюталарын көрсетеді
        val mainState = vm.uiState.value as RatesUiState.Success
        assertEquals(RatesFilter.MAIN, mainState.selectedFilter)
        assertEquals(listOf("USD", "KZT"), mainState.items.map { it.code })

        // «Барлығы» сүзгісі JPY сияқты қосымша валюталарды да көрсетеді
        vm.onFilterChange(RatesFilter.ALL)
        val allState = vm.uiState.value as RatesUiState.Success
        assertEquals(3, allState.items.size)

        // Іздеу нәтижесі табылмаса items бос, бірақ allRates сақталады
        vm.onQueryChange("XYZ")
        advanceTimeBy(400)
        val emptySearch = vm.uiState.value as RatesUiState.Success
        assertTrue(emptySearch.items.isEmpty())
        assertEquals(3, emptySearch.allRates.size)
        job.cancel()
    }

    @Test
    fun ratesViewModel_marksRatesAsStaleAfter24Hours() = runTest {
        val updatedAt = 1_000_000L
        val after25Hours = updatedAt + 25L * 60 * 60 * 1000
        val vm = RatesViewModel(
            ratesRepository = FakeRatesRepo(initialRates = listOf(CurrencyRate("KZT", 510.0, updatedAt))),
            nowProvider = { after25Hours }
        )
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        advanceTimeBy(400)

        val state = vm.uiState.value as RatesUiState.Success
        assertTrue(state.isStale)
        job.cancel()
    }

    @Test
    fun profileViewModel_emitsSavedEventOnNameAndCurrencyChange() = runTest {
        val settingsRepo = FakeSettingsRepo("KZT")
        val vm = ProfileViewModel(settingsRepo)
        var savedCount = 0
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.savedEvents.collect { savedCount++ }
        }

        vm.onNameChange("  Нұрасыл  ")
        assertEquals("Нұрасыл", vm.userName.value)
        assertEquals(1, savedCount)

        vm.onCurrencyChange("USD")
        assertEquals("USD", vm.mainCurrency.value)
        assertEquals(2, savedCount)

        // Бұрынғы валютаны қайта таңдаса артық Snackbar шықпайды
        vm.onCurrencyChange("USD")
        assertEquals(2, savedCount)
        job.cancel()
    }
}

private class FakeTxRepo(initial: List<Transaction> = emptyList()) : TransactionRepository {
    val items = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0L) + 1L
    override fun observeTransactions(): Flow<List<Transaction>> = items.asStateFlow()
    override suspend fun getById(id: Long): Transaction? = items.value.firstOrNull { it.id == id }
    override suspend fun add(transaction: Transaction) {
        val id = if (transaction.id == 0L) nextId++ else transaction.id
        items.update { old -> old.filterNot { it.id == id } + transaction.copy(id = id) }
    }
    override suspend fun delete(id: Long) {
        items.update { old -> old.filterNot { it.id == id } }
    }
}

private class FakeRatesRepo(
    private val refreshResult: RefreshResult = RefreshResult.Success(2),
    initialRates: List<CurrencyRate> = listOf(
        CurrencyRate("USD", 1.0, 5000L),
        CurrencyRate("KZT", 500.0, 5000L)
    )
) : RatesRepository {
    private val flow = MutableStateFlow(initialRates)
    override fun observeRates(): Flow<List<CurrencyRate>> = flow.asStateFlow()
    override suspend fun refresh(): RefreshResult = refreshResult
}

private class FakeSettingsRepo(currency: String) : SettingsRepository {
    private val _main = MutableStateFlow(currency)
    override val mainCurrency = _main.asStateFlow()
    override fun setMainCurrency(code: String) { _main.value = code }
    private val _name = MutableStateFlow("")
    override val userName = _name.asStateFlow()
    override fun setUserName(name: String) { _name.value = name }
}
