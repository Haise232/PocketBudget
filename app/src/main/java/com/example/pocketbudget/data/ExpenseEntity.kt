package com.example.pocketbudget.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entidad que representa un gasto individual guardado en la base de datos local.
 */
@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val amount: Double,
    val category: String,
    val date: Long = System.currentTimeMillis()
)
