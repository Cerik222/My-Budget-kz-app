package kz.mybudget.data

import androidx.work.ListenableWorker
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kz.mybudget.data.local.RateDao
import kz.mybudget.data.local.entity.RateEntity
import kz.mybudget.data.remote.NetworkModule
import kz.mybudget.data.remote.RatesApi
import kz.mybudget.data.remote.dto.RatesResponseDto
import kz.mybudget.data.repository.NetworkRatesRepository
import kz.mybudget.domain.model.AppError
import kz.mybudget.domain.model.RefreshResult
import kz.mybudget.util.retryWithBackoff
import kz.mybudget.worker.RatesSyncWorker
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

/** 10 және 13-дәріс: retryWithBackoff, NetworkRatesRepository, NetworkModule және DTO парсинг тесттері. */
@OptIn(ExperimentalCoroutinesApi::class)
class NetworkAndRetryTest {

    private val gson = Gson()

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

    @Test
    fun networkRatesRepository_mapsHttp404And500ToServerErrorWithoutRetry() = runTest {
        val dao = FakeRateDao()

        for (code in listOf(404, 500)) {
            var attempts = 0
            val repo = NetworkRatesRepository(
                api = object : RatesApi {
                    override suspend fun getLatest(): RatesResponseDto {
                        attempts++
                        throw httpException(code)
                    }
                },
                dao = dao
            )

            // HttpException сервер қатесі ретінде қайтады және қайталанбайды
            assertEquals(RefreshResult.Failure(AppError.SERVER), repo.refresh())
            assertEquals(1, attempts)
        }
    }

    @Test
    fun networkRatesRepository_mapsSocketTimeoutExceptionToTimeout() = runTest {
        val dao = FakeRateDao()
        var attempts = 0
        val repo = NetworkRatesRepository(
            api = object : RatesApi {
                override suspend fun getLatest(): RatesResponseDto {
                    attempts++
                    throw SocketTimeoutException("Күту уақыты бітті")
                }
            },
            dao = dao
        )

        // SocketTimeoutException IOException-нан тарайды, 3 әрекеттен кейін TIMEOUT қайтарады
        assertEquals(RefreshResult.Failure(AppError.TIMEOUT), repo.refresh())
        assertEquals(3, attempts)
    }

    @Test
    fun networkRatesRepository_mapsCoroutineTimeoutToTimeout() = runTest {
        val dao = FakeRateDao()
        val repo = NetworkRatesRepository(
            api = object : RatesApi {
                override suspend fun getLatest(): RatesResponseDto {
                    delay(20_000L)
                    return RatesResponseDto(rates = mapOf("USD" to 1.0))
                }
            },
            dao = dao,
            timeoutMillis = 1_000L
        )

        assertEquals(RefreshResult.Failure(AppError.TIMEOUT), repo.refresh())
    }

    @Test
    fun networkRatesRepository_keepsCachedRatesWhenOffline() = runTest {
        val dao = FakeRateDao()
        dao.upsertAll(listOf(RateEntity(code = "KZT", perUsd = 515.0, updatedAtMillis = 1_735_000_000_000L)))

        val repo = NetworkRatesRepository(
            api = object : RatesApi {
                override suspend fun getLatest(): RatesResponseDto = throw IOException("Интернет жоқ")
            },
            dao = dao
        )

        // Офлайн кезде кэштегі деректер жоғалмайды (single source of truth)
        assertEquals(RefreshResult.Failure(AppError.NO_INTERNET), repo.refresh())
        val cached = repo.observeRates().first()
        assertEquals(1, cached.size)
        assertEquals("KZT", cached.first().code)
        assertEquals(515.0, cached.first().perUsd, 0.001)
    }

    @Test
    fun networkModule_configures10sTimeoutsAndDebugLoggingLevel() {
        val debugClient = NetworkModule.createOkHttpClient(isDebug = true)
        val releaseClient = NetworkModule.createOkHttpClient(isDebug = false)

        assertEquals(10_000, debugClient.connectTimeoutMillis)
        assertEquals(10_000, debugClient.readTimeoutMillis)
        assertEquals(10_000, releaseClient.connectTimeoutMillis)
        assertEquals(10_000, releaseClient.readTimeoutMillis)

        val debugLogger = debugClient.interceptors.filterIsInstance<HttpLoggingInterceptor>().single()
        val releaseLogger = releaseClient.interceptors.filterIsInstance<HttpLoggingInterceptor>().single()

        assertEquals(HttpLoggingInterceptor.Level.BODY, debugLogger.level)
        assertEquals(HttpLoggingInterceptor.Level.NONE, releaseLogger.level)
        assertNotNull(NetworkModule.createRatesApi(baseUrl = "https://open.er-api.com/"))
    }

    @Test
    fun ratesResponseDto_parsesOpenErApiJson() {
        val json = """
            {
              "result": "success",
              "base_code": "USD",
              "time_last_update_unix": 1735084951,
              "rates": {
                "USD": 1.0,
                "KZT": 520.5,
                "EUR": 0.96
              }
            }
        """.trimIndent()

        val dto = gson.fromJson(json, RatesResponseDto::class.java)

        assertEquals("success", dto.result)
        assertEquals("USD", dto.baseCode)
        assertEquals(1735084951L, dto.timeLastUpdateUnix)
        assertEquals(3, dto.rates?.size)
        assertEquals(520.5, dto.rates?.get("KZT") ?: 0.0, 0.001)
    }

    @Test
    fun ratesResponseDto_handlesEmptyJsonSafely() {
        val dto = gson.fromJson("{}", RatesResponseDto::class.java)

        assertNull(dto.result)
        assertNull(dto.baseCode)
        assertNull(dto.timeLastUpdateUnix)
        assertNull(dto.rates)
    }

    @Test
    fun ratesSyncWorker_mapsRefreshResultToWorkManagerResult() {
        assertEquals(
            ListenableWorker.Result.success(),
            RatesSyncWorker.mapRefreshResult(RefreshResult.Success(10))
        )
        assertEquals(
            ListenableWorker.Result.retry(),
            RatesSyncWorker.mapRefreshResult(RefreshResult.Failure(AppError.NO_INTERNET))
        )
        assertEquals(
            ListenableWorker.Result.retry(),
            RatesSyncWorker.mapRefreshResult(RefreshResult.Failure(AppError.TIMEOUT))
        )
        assertEquals(
            ListenableWorker.Result.failure(),
            RatesSyncWorker.mapRefreshResult(RefreshResult.Failure(AppError.SERVER))
        )
        assertEquals(
            ListenableWorker.Result.failure(),
            RatesSyncWorker.mapRefreshResult(RefreshResult.Failure(AppError.EMPTY_RESPONSE))
        )
    }

    @Test
    fun ratesSyncWorker_buildsPeriodicRequestEvery12Hours() {
        val request = RatesSyncWorker.buildPeriodicRequest()
        assertNotNull(request.id)
        assertEquals(12L, RatesSyncWorker.REPEAT_INTERVAL_HOURS)
        assertEquals(30L, RatesSyncWorker.BACKOFF_DELAY_SECONDS)
    }

    private fun httpException(code: Int): HttpException {
        val body = """{"result":"error"}""".toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<RatesResponseDto>(code, body))
    }
}

private class FakeRateDao : RateDao {
    private val store = MutableStateFlow<List<RateEntity>>(emptyList())
    override fun observeAll(): Flow<List<RateEntity>> = store
    override suspend fun upsertAll(items: List<RateEntity>) {
        store.value = items
    }
}
