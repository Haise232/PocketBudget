package com.example.pocketbudget.ui.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val spanishLocale: Locale = Locale.forLanguageTag("es-ES")

// Los formateadores se crean una sola vez (crearlos en cada llamada es caro, sobre todo en listas).
// NumberFormat y SimpleDateFormat NO son thread-safe: aquí solo se usan desde el hilo principal (UI).
private val currencyFormat: NumberFormat = NumberFormat.getCurrencyInstance(spanishLocale)
private val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", spanishLocale)

/** Formatea una cantidad como moneda en euros (p. ej. "12,50 €"). */
fun formatCurrency(amount: Double): String = currencyFormat.format(amount)

/** Formatea un timestamp en milisegundos como fecha legible. */
fun formatDate(millis: Long): String = dateFormat.format(Date(millis))

/** Importe para un campo de texto editable, sin símbolo (p. ej. 20.0 -> "20,00"). */
fun formatAmountForInput(amount: Double): String =
    String.format(spanishLocale, "%.2f", amount)

private const val MAX_AMOUNT = 1_000_000.0

/**
 * Convierte el texto escrito por el usuario en un importe válido, o null si no lo es.
 * - Quita espacios y acepta coma o punto decimal.
 * - Rechaza NaN/infinito (toDoubleOrNull acepta "NaN" o "Infinity").
 * - Exige 0 < importe <= 1.000.000 (o 0 <= importe si [allowZero], para el presupuesto).
 * - Redondea a 2 decimales.
 */
fun parseAmount(input: String, allowZero: Boolean = false): Double? {
    val value = input.trim().replace(',', '.').toDoubleOrNull() ?: return null
    if (!value.isFinite() || value > MAX_AMOUNT) return null
    if (value < 0 || (value == 0.0 && !allowZero)) return null
    val rounded = Math.round(value * 100) / 100.0
    // Un valor como 0.004 se redondea a 0: tampoco vale si no se permite el cero
    return if (rounded == 0.0 && !allowZero) null else rounded
}
