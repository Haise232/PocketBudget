package com.example.pocketbudget.data

import androidx.annotation.StringRes
import com.example.pocketbudget.R

/**
 * Categorías disponibles. En Room se guarda el [name] del enum; el texto visible
 * se obtiene de strings.xml mediante [labelRes].
 */
enum class ExpenseCategory(@StringRes val labelRes: Int, val emoji: String) {
    FOOD(R.string.category_food, "🍔"),
    TRANSPORT(R.string.category_transport, "🚗"),
    LEISURE(R.string.category_leisure, "🎬"),
    HEALTH(R.string.category_health, "💊"),
    EDUCATION(R.string.category_education, "📚"),
    OTHER(R.string.category_other, "📌");

    companion object {
        /** Devuelve la categoría a partir de la clave guardada en BD (OTHER si no existe). */
        fun fromKey(key: String): ExpenseCategory =
            entries.firstOrNull { it.name == key } ?: OTHER
    }
}
