package kz.mybudget.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kz.mybudget.MyBudgetApp
import kz.mybudget.domain.model.AppError
import kz.mybudget.domain.model.RefreshResult
import java.util.concurrent.TimeUnit

/**
 * 8-дәріс: WorkManager арқылы валюта бағамдарын фонда (12 сағат сайын) жаңарту.
 * Тек интернет қосылғанда (NetworkType.CONNECTED) іске қосылады.
 */
class RatesSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? MyBudgetApp ?: return Result.failure()
        return mapRefreshResult(app.container.ratesRepository.refresh())
    }

    companion object {
        internal const val WORK_NAME = "rates_periodic_sync"
        internal const val REPEAT_INTERVAL_HOURS = 12L
        internal const val BACKOFF_DELAY_SECONDS = 30L

        /** Желі нәтижесін WorkManager Result күйіне аударады (желі/таймаут қатесінде retry). */
        internal fun mapRefreshResult(result: RefreshResult): Result = when (result) {
            is RefreshResult.Success -> Result.success()
            is RefreshResult.Failure -> when (result.error) {
                AppError.NO_INTERNET, AppError.TIMEOUT -> Result.retry()
                else -> Result.failure()
            }
        }

        /** 12 сағаттық мерзімді WorkManager сұранысын (CONNECTED + EXPONENTIAL) құрады. */
        internal fun buildPeriodicRequest(): PeriodicWorkRequest {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            return PeriodicWorkRequestBuilder<RatesSyncWorker>(REPEAT_INTERVAL_HOURS, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_DELAY_SECONDS, TimeUnit.SECONDS)
                .build()
        }

        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                buildPeriodicRequest()
            )
        }
    }
}
