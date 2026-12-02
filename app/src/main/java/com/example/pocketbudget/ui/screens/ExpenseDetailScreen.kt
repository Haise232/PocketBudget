package com.example.pocketbudget.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pocketbudget.R
import com.example.pocketbudget.data.ExpenseCategory
import com.example.pocketbudget.data.ExpenseEntity
import com.example.pocketbudget.ui.theme.PocketBudgetTheme
import com.example.pocketbudget.ui.util.formatCurrency
import com.example.pocketbudget.ui.util.formatDate
import com.example.pocketbudget.ui.viewmodel.BudgetViewModel
import kotlinx.coroutines.flow.map

/** Estado de la pantalla de detalle: cargando, encontrado o no existe. */
private sealed interface DetailState {
    data object Loading : DetailState
    data object NotFound : DetailState
    data class Loaded(val expense: ExpenseEntity) : DetailState
}

/**
 * Pantalla de detalle de un gasto. Recibe [expenseId] como parámetro de navegación
 * y lo consulta a Room a través del ViewModel.
 */
@Composable
fun ExpenseDetailScreen(
    expenseId: Long,
    viewModel: BudgetViewModel,
    onNavigateBack: () -> Unit,
    onEdit: (Long) -> Unit
) {
    val stateFlow = remember(expenseId) {
        viewModel.getExpense(expenseId).map { expense ->
            if (expense == null) DetailState.NotFound else DetailState.Loaded(expense)
        }
    }
    val state by stateFlow.collectAsStateWithLifecycle(initialValue = DetailState.Loading)

    ExpenseDetailContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onEdit = onEdit,
        onRecurringChange = { expense, checked -> viewModel.setRecurring(expense, checked) },
        onDelete = { expense ->
            // Primero volvemos atrás y luego borramos, para no mostrar "no existe"
            onNavigateBack()
            viewModel.deleteExpense(expense)
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseDetailContent(
    state: DetailState,
    onNavigateBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onRecurringChange: (ExpenseEntity, Boolean) -> Unit,
    onDelete: (ExpenseEntity) -> Unit
) {
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.detail_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        when (state) {
            DetailState.Loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            DetailState.NotFound -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.detail_not_found),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            is DetailState.Loaded -> {
                val expense = state.expense
                val category = ExpenseCategory.fromKey(expense.category)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        // Emoji decorativo: se oculta a lectores de pantalla
                                        Text(text = category.emoji, fontSize = 26.sp, modifier = Modifier.clearAndSetSemantics {})
                                    }
                                }
                                Text(
                                    text = expense.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
                            )

                            DetailRow(
                                label = stringResource(R.string.detail_amount),
                                value = formatCurrency(expense.amount)
                            )
                            DetailRow(
                                label = stringResource(R.string.detail_category),
                                value = stringResource(category.labelRes)
                            )
                            DetailRow(
                                label = stringResource(R.string.detail_date),
                                value = formatDate(expense.date)
                            )
                        }
                    }

                    // Checkbox que actualiza el gasto en Room al instante (UPDATE)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = expense.isRecurring,
                                    onValueChange = { onRecurringChange(expense, it) },
                                    role = Role.Checkbox
                                )
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = expense.isRecurring, onCheckedChange = null)
                            Text(
                                text = stringResource(R.string.detail_recurring_label),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null)
                            Text(
                                text = stringResource(R.string.detail_delete),
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                        Button(
                            onClick = { onEdit(expense.id) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null)
                            Text(
                                text = stringResource(R.string.detail_edit),
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }

                if (showDeleteDialog) {
                    AlertDialog(
                        onDismissRequest = { showDeleteDialog = false },
                        title = { Text(stringResource(R.string.detail_delete_confirm_title)) },
                        text = { Text(stringResource(R.string.detail_delete_confirm_text, expense.title)) },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showDeleteDialog = false
                                    onDelete(expense)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error
                                )
                            ) { Text(stringResource(R.string.detail_delete)) }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDeleteDialog = false }) {
                                Text(stringResource(R.string.action_cancel))
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ExpenseDetailPreview() {
    PocketBudgetTheme {
        ExpenseDetailContent(
            state = DetailState.Loaded(
                ExpenseEntity(id = 1, title = "Compra semanal", amount = 65.4, category = "FOOD", isRecurring = true)
            ),
            onNavigateBack = {},
            onEdit = {},
            onRecurringChange = { _, _ -> },
            onDelete = {}
        )
    }
}
