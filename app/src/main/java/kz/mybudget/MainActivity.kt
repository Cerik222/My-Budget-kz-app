package kz.mybudget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import kz.mybudget.ui.navigation.MyBudgetNavHost
import kz.mybudget.ui.theme.MyBudgetTheme

/** Жалғыз Activity: барлық экран Jetpack Compose-та (7 және 11-дәріс). */
class MainActivity : ComponentActivity() {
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
