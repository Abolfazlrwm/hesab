package io.github.abolfazlrwm.hesab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.abolfazlrwm.hesab.data.Settings
import io.github.abolfazlrwm.hesab.ui.home.HomeRoute
import io.github.abolfazlrwm.hesab.ui.onboarding.OnboardingRoute
import io.github.abolfazlrwm.hesab.ui.reports.ReportsRoute
import io.github.abolfazlrwm.hesab.ui.settings.SettingsRoute
import io.github.abolfazlrwm.hesab.ui.theme.HesabTheme
import io.github.abolfazlrwm.hesab.ui.transactions.TransactionDetailRoute
import io.github.abolfazlrwm.hesab.ui.transactions.TransactionsRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val settings = (application as HesabApp).container.settings
        setContent {
            HesabTheme { HesabRoot(settings) }
        }
    }
}

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "خانه", Icons.Outlined.Home),
    TRANSACTIONS("transactions", "تراکنش‌ها", Icons.AutoMirrored.Outlined.List),
    REPORTS("reports", "گزارش", Icons.Outlined.PieChart),
}

@Composable
fun HesabRoot(settings: Settings) {
    val onboarded by settings.isOnboarded.collectAsStateWithLifecycle()
    if (!onboarded) {
        OnboardingRoute(onDone = { settings.setOnboarded(true) })
    } else {
        MainNavigation()
    }
}

@Composable
private fun MainNavigation() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBar = Tab.entries.any { it.route == currentRoute }
    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { nav.switchTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Tab.HOME.route,
            modifier = Modifier.padding(bottom = padding.calculateBottomPadding()).consumeWindowInsets(padding),
        ) {
            composable(Tab.HOME.route) {
                HomeRoute(
                    onOpenTransaction = { nav.navigate("transaction/$it") },
                    onOpenSettings = { nav.navigate("settings") },
                    onSeeAll = { nav.switchTab(Tab.TRANSACTIONS.route) },
                )
            }
            composable(Tab.TRANSACTIONS.route) { TransactionsRoute(onOpenTransaction = { nav.navigate("transaction/$it") }) }
            composable(Tab.REPORTS.route) { ReportsRoute() }
            composable("settings") { SettingsRoute(onBack = { nav.popBackStack() }) }
            composable(
                route = "transaction/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                TransactionDetailRoute(id = entry.arguments?.getLong("id") ?: 0L, onBack = { nav.popBackStack() })
            }
        }
    }
}

private fun NavHostController.switchTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
