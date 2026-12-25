package kz.mybudget.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kz.mybudget.data.local.RateDao
import kz.mybudget.data.local.entity.RateEntity
import kz.mybudget.data.remote.RatesApi
import kz.mybudget.data.remote.dto.RatesResponseDto
import kz.mybudget.data.repository.NetworkRatesRepository
import kz.mybudget.domain.model.AppError
import kz.mybudget.domain.model.RefreshResult
import kz.mybudget.util.retryWithBackoff
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** 10 және 13-дәріс: retryWithBackoff және NetworkRatesRepository (offline-first + қателер) тесттері. */
@OptIn(ExperimentalCoroutinesApi::class)
class NetworkAndRetryTest {

    @Test
    fun retryWithBackoff_succeedsAfterIoFailures() = runTest {
        var attempts = 0
        val value = retryWithBackoff(times = 3, initialDelayMillis = 100) {
            attempts++
            if (attempts < 3) throw IOException("Уақытша қате")
            "OK"
        }
        assertEquals("OK", value)
        assertEquals(3, attempts)
    }

    @Test(expected = CancellationException::class)
    fun retryWithBackoff_doesNotSwallowCancellation() = runTest {
        retryWithBackoff(times = 3) { throw CancellationException("Тоқтатылды") }
    }

    @Test
    fun networkRatesRepository_savesRatesToDaoOnSuccess() = runTest {
        val dao = FakeRateDao()
        val api = object : RatesApi {
            override suspend fun getLatest() = RatesResponseDto(
                result = "success",
                baseCode = "USD",
                timeLastUpdateUnix = 1735000000L,
                rates = mapOf("USD" to 1.0, "KZT" to 510.0)
            )
        }
        val repo = NetworkRatesRepository(api, dao)

        val result = repo.refresh()
        assertEquals(RefreshResult.Success(2), result)
        assertEquals(2, repo.observeRates().first().size)
    }

    @Test
    fun networkRatesRepository_mapsIoExceptionAndEmptyResponse() = runTest {
        val dao = FakeRateDao()
        val offlineRepo = NetworkRatesRepository(
            api = object : RatesApi {
                override suspend fun getLatest(): RatesResponseDto = throw IOException("No network")
            },
            dao = dao
        )
        assertEquals(RefreshResult.Failure(AppError.NO_INTERNET), offlineRepo.refresh())

        val emptyRepo = NetworkRatesRepository(
            api = object : RatesApi {
                override suspend fun getLatest() = RatesResponseDto(rates = emptyMap())
            },
            dao = dao
        )
        val res = emptyRepo.refresh()
        assertTrue(res is RefreshResult.Failure && res.error == AppError.EMPTY_RESPONSE)
    }
}

private class FakeRateDao : RateDao {
    private val store = MutableStateFlow<List<RateEntity>>(emptyList())
    override fun observeAll(): Flow<List<RateEntity>> = store
    override suspend fun upsertAll(items: List<RateEntity>) {
        store.value = items
    }
}
