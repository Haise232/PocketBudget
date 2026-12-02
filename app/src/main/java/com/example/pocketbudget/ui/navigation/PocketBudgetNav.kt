package com.example.pocketbudget.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.pocketbudget.R
import com.example.pocketbudget.ui.screens.ExpenseDetailScreen
import com.example.pocketbudget.ui.screens.ExpenseFormScreen
import com.example.pocketbudget.ui.screens.HomeScreen
import com.example.pocketbudget.ui.screens.StatsScreen
import com.example.pocketbudget.ui.viewmodel.BudgetViewModel

/**
 * Rutas tipadas de la app. Cada pantalla es un objeto de la sealed class, de modo que
 * no se escriben strings de ruta "a mano" por el código: se usa Screen.X.route o createRoute().
 */
sealed class Screen(val route: String) {

    data object Home : Screen("home")

    data object Stats : Screen("stats")

    /** Detalle de un gasto. Parámetro obligatorio: expenseId. */
    data object ExpenseDetail : Screen("expense_detail/{$ARG_EXPENSE_ID}") {
        fun createRoute(expenseId: Long) = "expense_detail/$expenseId"
    }

    /** Formulario de alta/edición. Parámetro opcional: expenseId (-1 = nuevo gasto). */
    data object ExpenseForm : Screen("expense_form?$ARG_EXPENSE_ID={$ARG_EXPENSE_ID}") {
        fun createRoute(expenseId: Long = NEW_EXPENSE_ID) = "expense_form?$ARG_EXPENSE_ID=$expenseId"
    }

    companion object {
        const val ARG_EXPENSE_ID = "expenseId"
        const val NEW_EXPENSE_ID = -1L
    }
}

/** Elementos de la BottomBar (navegación global). */
private enum class BottomNavItem(val screen: Screen, @StringRes val labelRes: Int, val icon: ImageVector) {
    HOME(Screen.Home, R.string.nav_home, Icons.Default.Home),
    STATS(Screen.Stats, R.string.nav_stats, Icons.Default.BarChart)
}

@Composable
fun PocketBudgetNav(viewModel: BudgetViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Scaffold(
        // Cada pantalla gestiona sus propios insets (TopAppBar), evitando doble margen superior
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            // La BottomBar solo se muestra en las pantallas principales
            if (BottomNavItem.entries.any { it.screen.route == currentRoute }) {
                NavigationBar {
                    BottomNavItem.entries.forEach { item ->
                        val label = stringResource(item.labelRes)
                        NavigationBarItem(
                            icon = { Icon(item.icon, contentDescription = label) },
                            label = { Text(label) },
                            selected = currentRoute == item.screen.route,
                            onClick = {
                                navController.navigate(item.screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Home.route) { backStackEntry ->
                HomeScreen(
                    viewModel = viewModel,
                    // dropUnlessResumed: ignora pulsaciones mientras la pantalla está en transición
                    // (evita navegar dos veces con un doble toque)
                    onNavigateToAdd = dropUnlessResumed { navController.navigate(Screen.ExpenseForm.createRoute()) },
                    onExpenseClick = { id ->
                        // Misma idea, comprobada a mano porque este callback recibe el id
                        if (backStackEntry.lifecycle.currentState == Lifecycle.State.RESUMED) {
                            navController.navigate(Screen.ExpenseDetail.createRoute(id))
                        }
                    }
                )
            }

            composable(
                route = Screen.ExpenseDetail.route,
                arguments = listOf(navArgument(Screen.ARG_EXPENSE_ID) { type = NavType.LongType })
            ) { backStackEntry ->
                val expenseId = backStackEntry.arguments?.getLong(Screen.ARG_EXPENSE_ID)
                    ?: Screen.NEW_EXPENSE_ID
                ExpenseDetailScreen(
                    expenseId = expenseId,
                    viewModel = viewModel,
                    onNavigateBack = dropUnlessResumed { navController.popBackStack() },
                    onEdit = { id ->
                        if (backStackEntry.lifecycle.currentState == Lifecycle.State.RESUMED) {
                            navController.navigate(Screen.ExpenseForm.createRoute(id))
                        }
                    }
                )
            }

            composable(
                route = Screen.ExpenseForm.route,
                arguments = listOf(navArgument(Screen.ARG_EXPENSE_ID) {
                    type = NavType.LongType
                    defaultValue = Screen.NEW_EXPENSE_ID
                })
            ) { backStackEntry ->
                val expenseId = backStackEntry.arguments?.getLong(Screen.ARG_EXPENSE_ID)
                    ?: Screen.NEW_EXPENSE_ID
                ExpenseFormScreen(
                    expenseId = expenseId,
                    viewModel = viewModel,
                    onNavigateBack = dropUnlessResumed { navController.popBackStack() }
                )
            }

            composable(Screen.Stats.route) {
                StatsScreen(viewModel = viewModel)
            }
        }
    }
}
