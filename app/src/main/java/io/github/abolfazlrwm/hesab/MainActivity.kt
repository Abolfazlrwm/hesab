package io.github.abolfazlrwm.hesab

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.ui.budgets.BudgetsRoute
import io.github.abolfazlrwm.hesab.ui.entry.EditEntryRoute
import io.github.abolfazlrwm.hesab.ui.entry.NewEntryRoute
import io.github.abolfazlrwm.hesab.ui.home.HomeRoute
import io.github.abolfazlrwm.hesab.ui.home.ReportedFeesRoute
import io.github.abolfazlrwm.hesab.ui.lock.LockRoute
import io.github.abolfazlrwm.hesab.ui.onboarding.OnboardingRoute
import io.github.abolfazlrwm.hesab.ui.privacy.PrivacyScreen
import io.github.abolfazlrwm.hesab.ui.reports.CategoryRoute
import io.github.abolfazlrwm.hesab.ui.reports.ReportsRoute
import io.github.abolfazlrwm.hesab.ui.settings.SettingsRoute
import io.github.abolfazlrwm.hesab.ui.theme.HesabTheme
import io.github.abolfazlrwm.hesab.ui.transactions.TransactionDetailRoute
import io.github.abolfazlrwm.hesab.ui.transactions.TransactionsRoute
import io.github.abolfazlrwm.hesab.widget.SpendingWidget
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val container get() = (application as HesabApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            container.recheckOverdraftsOnce()
            container.matchOwnTransfersOnce()
        }
        lifecycleScope.launch {
            // A secure window also stays out of the recent apps preview.
            container.settings.isLockEnabled.collect { window.setFlags(if (it) FLAG_SECURE else 0, FLAG_SECURE) }
        }
        ShortcutManagerCompat.setDynamicShortcuts(this, listOf(entryShortcut(this)))
        setContent {
            HesabTheme {
                HesabRoot(container) { startActivity(Intent(this, DemoActivity::class.java)) }
            }
        }
    }

    override fun onStart() {
        container.lock.onReturn()
        super.onStart()
    }

    override fun onStop() {
        container.lock.onLeave()
        SpendingWidget.update(this)
        super.onStop()
    }
}

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "خانه", Icons.Outlined.Home),
    TRANSACTIONS("transactions", "تراکنش‌ها", Icons.AutoMirrored.Outlined.List),
    REPORTS("reports", "گزارش", Icons.Outlined.PieChart),
}

@Composable
fun HesabRoot(container: AppContainer, onOpenDemo: () -> Unit) {
    val locked by container.lock.isLocked.collectAsStateWithLifecycle()
    val onboarded by container.settings.isOnboarded.collectAsStateWithLifecycle()
    val screens = rememberSaveableStateHolder()
    if (locked) {
        // Nothing of the ledger stays composed, open dialogs included.
        LockRoute(onUnlock = container.lock::unlock)
        return
    }
    screens.SaveableStateProvider("ledger") {
        if (onboarded) {
            LedgerNavigation(container.repository) { onBack, onOpenPrivacy ->
                SettingsRoute(onBack = onBack, onOpenDemo = onOpenDemo, onOpenPrivacy = onOpenPrivacy)
            }
        } else {
            OnboardingRoute(onDone = { container.settings.setOnboarded(true) }, onOpenDemo = onOpenDemo)
        }
    }
}

@Composable
internal fun LedgerNavigation(
    repository: TransactionRepository,
    settings: (@Composable (onBack: () -> Unit, onOpenPrivacy: () -> Unit) -> Unit)? = null,
) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBar = Tab.entries.any { it.route == currentRoute }
    val openSettings: () -> Unit = { nav.navigate("settings") }
    val openBudgets: () -> Unit = { nav.navigate("budgets") }
    val openFees: (JalaliMonth) -> Unit = { month ->
        nav.navigate("fees/${month.year}/${month.month}") { launchSingleTop = true }
    }
    val addEntry: () -> Unit = { nav.navigate("entry") { launchSingleTop = true } }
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
        // The screens inside make room for the status bar themselves, so only the bottom is used up here.
        val bottom = PaddingValues(bottom = padding.calculateBottomPadding())
        NavHost(
            navController = nav,
            startDestination = Tab.HOME.route,
            modifier = Modifier.padding(bottom).consumeWindowInsets(bottom),
        ) {
            composable(Tab.HOME.route) {
                HomeRoute(
                    repository = repository,
                    onOpenTransaction = { nav.navigate("transaction/$it") },
                    onOpenSettings = if (settings == null) null else openSettings,
                    onSeeAll = { nav.switchTab(Tab.TRANSACTIONS.route) },
                    onOpenBudgets = openBudgets,
                    onAddEntry = addEntry,
                    onOpenFees = openFees,
                )
            }
            composable(
                "fees/{year}/{month}",
                arguments = listOf(navArgument("year") { type = NavType.IntType }, navArgument("month") { type = NavType.IntType }),
            ) { entry ->
                val args = requireNotNull(entry.arguments)
                ReportedFeesRoute(
                    repository, JalaliMonth(args.getInt("year"), args.getInt("month")),
                    onBack = { nav.popBackStack() }, onOpenTransaction = { nav.navigate("transaction/$it") },
                )
            }
            composable(Tab.TRANSACTIONS.route) {
                TransactionsRoute(repository, onOpenTransaction = { nav.navigate("transaction/$it") }, onAddEntry = addEntry)
            }
            composable(Tab.REPORTS.route) {
                ReportsRoute(
                    repository = repository,
                    onOpenCategory = { category, month -> nav.navigate("category/${category.name}/${month.number}") },
                    onOpenFees = openFees,
                    onOpenBudgets = openBudgets,
                )
            }
            composable(
                route = "category/{name}/{month}",
                arguments = listOf(navArgument("month") { type = NavType.IntType }),
            ) { entry ->
                val arguments = requireNotNull(entry.arguments)
                CategoryRoute(
                    repository = repository,
                    category = Category.fromName(arguments.getString("name").orEmpty()),
                    month = JalaliMonth.ofNumber(arguments.getInt("month")),
                    onBack = { nav.leave("category/{name}/{month}") },
                    onOpenTransaction = { nav.navigate("transaction/$it") },
                )
            }
            composable("budgets") { BudgetsRoute(repository, onBack = { nav.popBackStack() }) }
            if (settings != null) {
                composable("settings") { settings({ nav.popBackStack() }, { nav.navigate("privacy") }) }
                composable("privacy") { PrivacyScreen(onBack = { nav.popBackStack() }) }
            }
            composable(
                route = "entry?from={from}",
                arguments = listOf(navArgument("from") { nullable = true }),
                deepLinks = listOf(navDeepLink { uriPattern = ENTRY_LINK }),
            ) { entry ->
                val from = entry.arguments?.getString("from")?.toLong()
                NewEntryRoute(repository, from, onDone = { nav.leave("entry?from={from}") })
            }
            val idArgument = listOf(navArgument("id") { type = NavType.LongType })
            composable("entry/{id}", idArgument) { entry ->
                val id = requireNotNull(entry.arguments).getLong("id")
                EditEntryRoute(repository, id, onDone = { nav.leave("entry/{id}") })
            }
            composable("transaction/{id}", idArgument) { entry ->
                val id = requireNotNull(entry.arguments).getLong("id")
                TransactionDetailRoute(
                    repository = repository,
                    id = id,
                    onBack = { nav.leave("transaction/{id}") },
                    onEdit = { nav.navigate("entry/$id") { launchSingleTop = true } },
                    onAddEntry = { nav.navigate("entry?from=$id") { launchSingleTop = true } },
                    onOpenTransaction = { nav.navigate("transaction/$it") },
                )
            }
        }
    }
}

/** Unlike a plain pop, this does nothing if the user has already left the screen by the time a change is saved. */
private fun NavHostController.leave(route: String) {
    popBackStack(route, inclusive = true)
}

private fun NavHostController.switchTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
