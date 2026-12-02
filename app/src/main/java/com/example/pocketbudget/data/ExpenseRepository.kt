package com.example.pocketbudget.data

import kotlinx.coroutines.flow.Flow

/**
 * Repositorio: única puerta de acceso a los datos para el ViewModel.
 * La UI nunca toca el DAO directamente.
 */
class ExpenseRepository(private val expenseDao: ExpenseDao) {

    val allExpenses: Flow<List<ExpenseEntity>> = expenseDao.getAllExpenses()

    fun getExpense(id: Long): Flow<ExpenseEntity?> = expenseDao.getExpenseById(id)

    suspend fun insert(expense: ExpenseEntity): Long = expenseDao.insertExpense(expense)

    suspend fun update(expense: ExpenseEntity) = expenseDao.updateExpense(expense)

    suspend fun delete(expense: ExpenseEntity) = expenseDao.deleteExpense(expense)
}
