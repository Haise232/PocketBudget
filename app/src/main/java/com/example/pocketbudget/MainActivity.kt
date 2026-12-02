package com.example.pocketbudget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.pocketbudget.ui.navigation.PocketBudgetNav
import com.example.pocketbudget.ui.theme.PocketBudgetTheme
import com.example.pocketbudget.ui.viewmodel.BudgetViewModel
import com.example.pocketbudget.ui.viewmodel.BudgetViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // ViewModel instanciado mediante ViewModelProvider + Factory propia.
        // Sobrevive a rotaciones porque queda ligado al ViewModelStore de la Activity.
        val viewModel = ViewModelProvider(
            this,
            BudgetViewModelFactory(application)
        )[BudgetViewModel::class.java]

        setContent {
            PocketBudgetTheme {
                PocketBudgetNav(viewModel = viewModel)
            }
        }
    }
}
