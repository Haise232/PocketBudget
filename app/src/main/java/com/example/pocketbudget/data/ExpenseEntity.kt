package com.example.pocketbudget.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entidad que representa un gasto individual guardado en la base de datos local (tabla "expenses").
 *
 * @property category clave de [ExpenseCategory] (p. ej. "FOOD"), no el texto visible.
 * @property isRecurring true si es un gasto fijo que se repite cada mes (se edita con un Checkbox).
 */
@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val amount: Double,
    val category: String,
    val isRecurring: Boolean = false,
    val date: Long = System.currentTimeMillis()
)
