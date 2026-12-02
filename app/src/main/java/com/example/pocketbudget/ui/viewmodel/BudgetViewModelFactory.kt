package com.example.pocketbudget.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.pocketbudget.data.AppDatabase
import com.example.pocketbudget.data.ExpenseRepository

/**
 * Factory que construye [BudgetViewModel] inyectándole el repositorio (Room)
 * y las SharedPreferences. Así el ViewModel no depende de Application ni la UI del DAO.
 */
class BudgetViewModelFactory(private val application: Application) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BudgetViewModel::class.java)) {
            val dao = AppDatabase.getDatabase(application).expenseDao()
            val prefs = application.getSharedPreferences(
                BudgetViewModel.PREFS_NAME,
                Context.MODE_PRIVATE
            )
            return BudgetViewModel(ExpenseRepository(dao), prefs) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
