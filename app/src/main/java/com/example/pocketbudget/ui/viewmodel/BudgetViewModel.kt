package com.example.pocketbudget.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pocketbudget.data.AppDatabase
import com.example.pocketbudget.data.ExpenseEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * ViewModel que maneja la lógica de negocio, el presupuesto y los datos de gastos.
 */
class BudgetViewModel(application: Application) : AndroidViewModel(application) {
    private val expenseDao = AppDatabase.getDatabase(application).expenseDao()
    private val sharedPrefs = application.getSharedPreferences("pocket_budget_prefs", Context.MODE_PRIVATE)

    // Lista de gastos observable
    val expenses: StateFlow<List<ExpenseEntity>> = expenseDao.getAllExpenses()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _monthlyBudget = MutableStateFlow(
        sharedPrefs.getFloat("monthly_budget", 500f).toDouble()
    )
    val monthlyBudget: StateFlow<Double> = _monthlyBudget

    // Total gastado en el mes
    val totalSpent: StateFlow<Double> = expenses.map { list ->
        list.sumOf { it.amount }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0.0
    )

    // Dinero disponible restante
    val remainingBudget: StateFlow<Double> = combine(monthlyBudget, totalSpent) { budget, spent ->
        budget - spent
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 500.0
    )

    // Desglose de gastos por categoría
    val categoryBreakdown: StateFlow<Map<String, Double>> = expenses.map { list ->
        list.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyMap()
    )

    // Añadir un nuevo gasto
    fun addExpense(title: String, amount: Double, category: String) {
        viewModelScope.launch {
            if (title.isNotBlank() && amount > 0) {
                expenseDao.insertExpense(
                    ExpenseEntity(
                        title = title.trim(),
                        amount = amount,
                        category = category
                    )
                )
            }
        }
    }

    // Borrar un gasto existente
    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            expenseDao.deleteExpense(expense)
        }
    }

    // Actualizar el presupuesto mensual
    fun updateMonthlyBudget(newBudget: Double) {
        viewModelScope.launch {
            if (newBudget >= 0) {
                _monthlyBudget.value = newBudget
                sharedPrefs.edit().putFloat("monthly_budget", newBudget.toFloat()).apply()
            }
        }
    }
}
