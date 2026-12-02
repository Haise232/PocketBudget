package com.example.pocketbudget.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.pocketbudget.ui.theme.PocketBudgetTheme
import com.example.pocketbudget.ui.viewmodel.BudgetViewModel
import java.text.NumberFormat
import java.util.*

/**
 * Pantalla que muestra las estadísticas y gráficos de gastos por categoría.
 */
@Composable
fun StatsScreen(viewModel: BudgetViewModel) {
    val totalSpent by viewModel.totalSpent.collectAsState()
    val monthlyBudget by viewModel.monthlyBudget.collectAsState()
    val categoryBreakdown by viewModel.categoryBreakdown.collectAsState()

    StatsContent(
        totalSpent = totalSpent,
        monthlyBudget = monthlyBudget,
        categoryBreakdown = categoryBreakdown
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsContent(
    totalSpent: Double,
    monthlyBudget: Double,
    categoryBreakdown: Map<String, Double>
) {
    val currencyFormat = NumberFormat.getCurrencyInstance(Locale("es", "ES"))

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PocketBudget - Estadísticas") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Tarjeta de resumen general de gastos
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(text = "Resumen Global", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Total gastado: ${currencyFormat.format(totalSpent)}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    val percentage = if (monthlyBudget > 0) (totalSpent / monthlyBudget * 100).toInt() else 0
                    Text(
                        text = "Has consumido el $percentage% de tu presupuesto total.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Text(
                text = "Desglose por Categorías",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            if (categoryBreakdown.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No hay datos disponibles para estadísticas.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categoryBreakdown.entries.toList()) { (category, amount) ->
                        val fraction = if (totalSpent > 0) (amount / totalSpent).toFloat().coerceIn(0f, 1f) else 0f
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = category,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = currencyFormat.format(amount),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                )
                                Text(
                                    text = "${(fraction * 100).toInt()}% del total gastado",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun StatsPreview() {
    val sampleBreakdown = mapOf(
        "Comida" to 120.0,
        "Transporte" to 45.0,
        "Ocio" to 30.0
    )
    PocketBudgetTheme {
        StatsContent(
            totalSpent = 195.0,
            monthlyBudget = 600.0,
            categoryBreakdown = sampleBreakdown
        )
    }
}
