package kz.mybudget.data.repository

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import kz.mybudget.data.local.RateDao
import kz.mybudget.data.local.TransactionDao
import kz.mybudget.data.mapper.toDomain
import kz.mybudget.data.mapper.toEntities
import kz.mybudget.data.mapper.toEntity
import kz.mybudget.data.remote.RatesApi
import kz.mybudget.domain.model.AppError
import kz.mybudget.domain.model.Currencies
import kz.mybudget.domain.model.CurrencyRate
import kz.mybudget.domain.model.RefreshResult
import kz.mybudget.domain.model.Transaction
import kz.mybudget.util.retryWithBackoff
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

/** 15-дәріс: репозиторий интерфейстері (ViewModel нақты Room/Retrofit-ке тәуелді емес). */
interface TransactionRepository {
    fun observeTransactions(): Flow<List<Transaction>>
    suspend fun getById(id: Long): Transaction?
    suspend fun add(transaction: Transaction)
    suspend fun delete(id: Long)
}

interface RatesRepository {
    fun observeRates(): Flow<List<CurrencyRate>>
    suspend fun refresh(): RefreshResult
}

interface SettingsRepository {
    val mainCurrency: StateFlow<String>
    fun setMainCurrency(code: String)
    val userName: StateFlow<String>
    fun setUserName(name: String)
}

/** Room негізіндегі offline-first операциялар репозиторийі (13-дәріс). */
class OfflineTransactionRepository(
    private val dao: TransactionDao
) : TransactionRepository {
    override fun observeTransactions(): Flow<List<Transaction>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: Long): Transaction? = dao.getById(id)?.toDomain()

    override suspend fun add(transaction: Transaction) = dao.insert(transaction.toEntity())

    override suspend fun delete(id: Long) = dao.deleteById(id)
}

/**
 * 10 және 13-дәріс: Single source of truth (экран тек Room-нан оқиды).
 * refresh() желіден withTimeoutOrNull + retryWithBackoff арқылы алып, Room-ға жазады.
 */
class NetworkRatesRepository(
    private val api: RatesApi,
    private val dao: RateDao,
    private val timeoutMillis: Long = 15_000L,
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) : RatesRepository {

    override fun observeRates(): Flow<List<CurrencyRate>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun refresh(): RefreshResult = try {
        val response = withTimeoutOrNull(timeoutMillis) {
            retryWithBackoff(times = 3) { api.getLatest() }
        } ?: return RefreshResult.Failure(AppError.TIMEOUT)

        val entities = response.toEntities(fallbackNowMillis = nowProvider())
        if (entities.isEmpty()) {
            RefreshResult.Failure(AppError.EMPTY_RESPONSE)
        } else {
            dao.upsertAll(entities)
            RefreshResult.Success(entities.size)
        }
    } catch (e: CancellationException) {
        // 10-дәріс: CancellationException ешқашан жұтылмайды
        throw e
    } catch (_: SocketTimeoutException) {
        RefreshResult.Failure(AppError.TIMEOUT)
    } catch (_: IOException) {
        RefreshResult.Failure(AppError.NO_INTERNET)
    } catch (_: HttpException) {
        RefreshResult.Failure(AppError.SERVER)
    } catch (_: Exception) {
        RefreshResult.Failure(AppError.UNKNOWN)
    }
}

/** SharedPreferences + StateFlow негізіндегі баптаулар репозиторийі. */
class PrefsSettingsRepository(context: Context) : SettingsRepository {
    private val prefs = context.applicationContext.getSharedPreferences("my_budget_prefs", Context.MODE_PRIVATE)

    private val _mainCurrency = MutableStateFlow(
        prefs.getString(KEY_CURRENCY, Currencies.DEFAULT) ?: Currencies.DEFAULT
    )
    override val mainCurrency: StateFlow<String> = _mainCurrency.asStateFlow()

    private val _userName = MutableStateFlow(prefs.getString(KEY_NAME, "") ?: "")
    override val userName: StateFlow<String> = _userName.asStateFlow()

    override fun setMainCurrency(code: String) {
        prefs.edit().putString(KEY_CURRENCY, code).apply()
        _mainCurrency.value = code
    }

    override fun setUserName(name: String) {
        prefs.edit().putString(KEY_NAME, name).apply()
        _userName.value = name
    }

    private companion object {
        const val KEY_CURRENCY = "main_currency"
        const val KEY_NAME = "user_name"
    }
}
