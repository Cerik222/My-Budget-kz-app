package kz.mybudget

import android.app.Application
import android.os.StrictMode
import kz.mybudget.di.AppContainer
import kz.mybudget.worker.RatesSyncWorker

/**
 * Application класы:
 * - AppContainer (15-дәріс: қолмен DI)
 * - StrictMode тек debug сборкада (14-дәріс)
 * - WorkManager мерзімді синхрондау (8-дәріс)
 */
class MyBudgetApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .penaltyLog()
                    .build()
            )
        }
        container = AppContainer(this)
        RatesSyncWorker.schedule(this)
    }
}
