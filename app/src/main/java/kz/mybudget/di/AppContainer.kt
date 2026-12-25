package kz.mybudget.di

import android.content.Context
import kz.mybudget.data.local.MyBudgetDatabase
import kz.mybudget.data.remote.NetworkModule
import kz.mybudget.data.repository.NetworkRatesRepository
import kz.mybudget.data.repository.OfflineTransactionRepository
import kz.mybudget.data.repository.PrefsSettingsRepository
import kz.mybudget.data.repository.RatesRepository
import kz.mybudget.data.repository.SettingsRepository
import kz.mybudget.data.repository.TransactionRepository

/** 15-дәріс: қолмен DI (AppContainer). Барлық тәуелділік бір рет құрылады. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: MyBudgetDatabase by lazy { MyBudgetDatabase.getInstance(appContext) }

    val transactionRepository: TransactionRepository by lazy {
        OfflineTransactionRepository(database.transactionDao())
    }

    val ratesRepository: RatesRepository by lazy {
        NetworkRatesRepository(
            api = NetworkModule.createRatesApi(),
            dao = database.rateDao()
        )
    }

    val settingsRepository: SettingsRepository by lazy {
        PrefsSettingsRepository(appContext)
    }
}
