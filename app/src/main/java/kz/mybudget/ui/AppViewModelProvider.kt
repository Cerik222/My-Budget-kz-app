package kz.mybudget.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kz.mybudget.MyBudgetApp
import kz.mybudget.ui.add.AddTransactionViewModel
import kz.mybudget.ui.analytics.AnalyticsViewModel
import kz.mybudget.ui.home.HomeViewModel
import kz.mybudget.ui.profile.ProfileViewModel
import kz.mybudget.ui.rates.RatesViewModel

/** 15-дәріс: барлық ViewModel-ге ортақ ViewModelProvider.Factory. */
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer {
            val c = myBudgetApp().container
            HomeViewModel(c.transactionRepository, c.ratesRepository, c.settingsRepository)
        }
        initializer {
            val c = myBudgetApp().container
            AddTransactionViewModel(c.transactionRepository, c.settingsRepository)
        }
        initializer {
            val c = myBudgetApp().container
            AnalyticsViewModel(c.transactionRepository, c.ratesRepository, c.settingsRepository)
        }
        initializer {
            val c = myBudgetApp().container
            RatesViewModel(c.ratesRepository)
        }
        initializer {
            val c = myBudgetApp().container
            ProfileViewModel(c.settingsRepository)
        }
    }
}

fun CreationExtras.myBudgetApp(): MyBudgetApp = this[APPLICATION_KEY] as MyBudgetApp
