package com.example.pocketbudget.ui.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val spanishLocale: Locale = Locale.forLanguageTag("es-ES")

/** Formatea una cantidad como moneda en euros (p. ej. "12,50 €"). */
fun formatCurrency(amount: Double): String =
    NumberFormat.getCurrencyInstance(spanishLocale).format(amount)

/** Formatea un timestamp en milisegundos como fecha legible. */
fun formatDate(millis: Long): String =
    SimpleDateFormat("dd MMM yyyy, HH:mm", spanishLocale).format(Date(millis))

/** Importe para un campo de texto editable, sin símbolo (p. ej. 20.0 -> "20,00"). */
fun formatAmountForInput(amount: Double): String =
    String.format(spanishLocale, "%.2f", amount)
