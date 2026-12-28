package kz.mybudget

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import kz.mybudget.ui.navigation.MyBudgetNavHost
import kz.mybudget.ui.theme.MyBudgetTheme
import kz.mybudget.util.LocaleHelper

/** Жалғыз Activity: барлық экран Jetpack Compose-та (7 және 11-дәріс). */
class MainActivity : ComponentActivity() {

    // Таңдалған тілді (kk / ru / en) Activity-ге қолдану
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyBudgetTheme {
                MyBudgetNavHost()
            }
        }
    }
}
