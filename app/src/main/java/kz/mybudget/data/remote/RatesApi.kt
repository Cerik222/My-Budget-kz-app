package kz.mybudget.data.remote

import kz.mybudget.BuildConfig
import kz.mybudget.data.remote.dto.RatesResponseDto
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import java.util.concurrent.TimeUnit

/** Retrofit API интерфейсі (13-дәріс). */
interface RatesApi {
    @GET("v6/latest/USD")
    suspend fun getLatest(): RatesResponseDto
}

/** OkHttp + Retrofit баптауы: 10с таймаут, релизде лог өшірулі (13-дәріс). */
object NetworkModule {
    fun createOkHttpClient(isDebug: Boolean = BuildConfig.DEBUG): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (isDebug) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
        }
        return OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    fun createRatesApi(
        baseUrl: String = BuildConfig.RATES_BASE_URL,
        client: OkHttpClient = createOkHttpClient()
    ): RatesApi = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(RatesApi::class.java)
}
