package kz.mybudget.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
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
        return when (val res = app.container.ratesRepository.refresh()) {
            is RefreshResult.Success -> Result.success()
            is RefreshResult.Failure -> when (res.error) {
                AppError.NO_INTERNET, AppError.TIMEOUT -> Result.retry()
                else -> Result.failure()
            }
        }
    }

    companion object {
        private const val WORK_NAME = "rates_periodic_sync"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<RatesSyncWorker>(12, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
