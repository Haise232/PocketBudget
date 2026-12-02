package com.example.pocketbudget.ui.viewmodel

import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pocketbudget.data.ExpenseCategory
import com.example.pocketbudget.data.ExpenseEntity
import com.example.pocketbudget.data.ExpenseRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/**
 * ViewModel que maneja la lógica de negocio: lista de gastos, presupuesto y estadísticas.
 * Recibe sus dependencias por constructor; se crea con [BudgetViewModelFactory].
 */
class BudgetViewModel(
    private val repository: ExpenseRepository,
    private val prefs: SharedPreferences
) : ViewModel() {

    // Lista de gastos observable (Room -> Flow -> StateFlow -> UI)
    val expenses: StateFlow<List<ExpenseEntity>> = repository.allExpenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Presupuesto: se guarda como Long (bits del Double) para no perder precisión como con Float.
    // Si no existe la clave nueva, se lee la antigua (Float) para conservar el valor ya guardado.
    private val _monthlyBudget = MutableStateFlow(readBudget())
    val monthlyBudget: StateFlow<Double> = _monthlyBudget.asStateFlow()

    // Solo los gastos del mes natural actual: el presupuesto es MENSUAL.
    // La lista de Home sigue mostrando todos los gastos.
    private val currentMonthExpenses: Flow<List<ExpenseEntity>> = expenses.map { list ->
        val start = startOfCurrentMonthMillis()
        list.filter { it.date >= start }
    }

    // Total gastado (este mes)
    val totalSpent: StateFlow<Double> = currentMonthExpenses
        .map { list -> list.sumOf { it.amount } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Dinero disponible restante
    val remainingBudget: StateFlow<Double> = combine(monthlyBudget, totalSpent) { budget, spent ->
        budget - spent
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), _monthlyBudget.value)

    // Desglose de gastos por categoría (ordenado de mayor a menor)
    val categoryBreakdown: StateFlow<Map<ExpenseCategory, Double>> = currentMonthExpenses
        .map { list ->
            list.groupBy { ExpenseCategory.fromKey(it.category) }
                .mapValues { entry -> entry.value.sumOf { it.amount } }
                .toList()
                .sortedByDescending { it.second }
                .toMap()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** Gasto concreto por id (pantallas de detalle y edición). */
    fun getExpense(id: Long): Flow<ExpenseEntity?> = repository.getExpense(id)

    /**
     * Crea un gasto nuevo (si [existing] es null) o actualiza uno existente
     * conservando su id y su fecha.
     */
    fun saveExpense(
        existing: ExpenseEntity?,
        title: String,
        amount: Double,
        category: ExpenseCategory,
        isRecurring: Boolean
    ) {
        if (title.isBlank() || amount <= 0) return
        viewModelScope.launch {
            if (existing == null) {
                repository.insert(
                    ExpenseEntity(
                        title = title.trim(),
                        amount = amount,
                        category = category.name,
                        isRecurring = isRecurring
                    )
                )
            } else {
                repository.update(
                    existing.copy(
                        title = title.trim(),
                        amount = amount,
                        category = category.name,
                        isRecurring = isRecurring
                    )
                )
            }
        }
    }

    /** Marca/desmarca un gasto como fijo mensual (Checkbox de la pantalla de detalle). */
    fun setRecurring(expense: ExpenseEntity, isRecurring: Boolean) {
        viewModelScope.launch {
            repository.update(expense.copy(isRecurring = isRecurring))
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.delete(expense)
        }
    }

    /** Vuelve a insertar un gasto borrado (Deshacer). Conserva su id; insert usa REPLACE. */
    fun restoreExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.insert(expense)
        }
    }

    fun updateMonthlyBudget(newBudget: Double) {
        if (newBudget < 0) return
        _monthlyBudget.value = newBudget
        prefs.edit { putLong(KEY_BUDGET_BITS, newBudget.toRawBits()) }
    }

    private fun readBudget(): Double =
        if (prefs.contains(KEY_BUDGET_BITS)) {
            Double.fromBits(prefs.getLong(KEY_BUDGET_BITS, 0L))
        } else {
            prefs.getFloat(KEY_BUDGET, DEFAULT_BUDGET).toDouble()
        }

    /** Milisegundos del primer instante del mes actual (día 1 a las 00:00, zona del dispositivo). */
    private fun startOfCurrentMonthMillis(): Long =
        LocalDate.now().withDayOfMonth(1)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant().toEpochMilli()

    companion object {
        const val PREFS_NAME = "pocket_budget_prefs"
        private const val KEY_BUDGET = "monthly_budget" // antigua (Float)
        private const val KEY_BUDGET_BITS = "monthly_budget_bits" // nueva (Long)
        private const val DEFAULT_BUDGET = 500f
    }
}
