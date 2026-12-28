package kz.mybudget.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kz.mybudget.R
import kz.mybudget.ui.add.AddTransactionRoute
import kz.mybudget.ui.analytics.AnalyticsRoute
import kz.mybudget.ui.home.HomeRoute
import kz.mybudget.ui.profile.ProfileRoute
import kz.mybudget.ui.rates.RatesRoute

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object Analytics : Screen("analytics")
    data object Rates : Screen("rates")
    data object Profile : Screen("profile")
    data object AddTransaction : Screen("add?id={id}") {
        fun createRoute(id: Long = 0L): String = "add?id=$id"
    }
}

private data class Tab(val screen: Screen, @StringRes val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(Screen.Home, R.string.nav_home, Icons.Filled.Home),
    Tab(Screen.Analytics, R.string.nav_analytics, Icons.Filled.PieChart),
    Tab(Screen.Rates, R.string.nav_rates, Icons.Filled.CurrencyExchange),
    Tab(Screen.Profile, R.string.nav_profile, Icons.Filled.AccountCircle)
)

@Composable
fun MyBudgetNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = tabs.any { it.screen.route == currentDestination?.route }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.screen.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.screen.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = {
                                    Text(
                                        text = stringResource(tab.label),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        ) {
            composable(Screen.Home.route) {
                HomeRoute(
                    onAddClick = { navController.navigate(Screen.AddTransaction.createRoute()) },
                    onEditClick = { id -> navController.navigate(Screen.AddTransaction.createRoute(id)) }
                )
            }
            composable(Screen.Analytics.route) { AnalyticsRoute() }
            composable(Screen.Rates.route) { RatesRoute() }
            composable(Screen.Profile.route) { ProfileRoute() }
            composable(
                route = Screen.AddTransaction.route,
                arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L })
            ) { entry ->
                val txId = entry.arguments?.getLong("id") ?: 0L
                AddTransactionRoute(
                    onBack = { navController.popBackStack() },
                    transactionId = txId
                )
            }
        }
    }
}
