package com.example.pocketbudget.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * DAO con el CRUD completo de gastos. Las lecturas devuelven Flow para que
 * la UI se actualice automáticamente cuando cambian los datos.
 */
@Dao
interface ExpenseDao {

    // READ (lista completa)
    @Query("SELECT * FROM expenses ORDER BY date DESC")
    fun getAllExpenses(): Flow<List<ExpenseEntity>>

    // READ (un único gasto, usado por la pantalla de detalle)
    @Query("SELECT * FROM expenses WHERE id = :id")
    fun getExpenseById(id: Long): Flow<ExpenseEntity?>

    // CREATE
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    // UPDATE
    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    // DELETE
    @Delete
    suspend fun deleteExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: Long)
}
